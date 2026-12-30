package com.planova.backend.invitation;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class WorkspaceInviteMigrationTest {
    private Connection connection;
    private Statement sql;

    @BeforeEach
    void upgrade(@Autowired DataSource source) throws Exception {
        connection = source.getConnection();
        connection.setAutoCommit(false);
        sql = connection.createStatement();
        String schema = "invite_upgrade_" + UUID.randomUUID().toString().replace("-", "");
        sql.execute("CREATE SCHEMA " + schema);
        sql.execute("SET LOCAL search_path TO " + schema);
        migrate("V2__create_users.sql");
        migrate("V3__create_refresh_sessions.sql");
        migrate("V4__add_external_auth_identities.sql");
        migrate("V5__create_workspaces.sql");
        sql.execute("""
                INSERT INTO users(name,email,password_hash)
                VALUES ('Admin','admin@example.invalid','$2a$10$' || repeat('x',53)),
                       ('Guest','guest@example.invalid','$2a$10$' || repeat('y',53))
                """);
        sql.execute("INSERT INTO workspaces(name,created_by) VALUES ('East',1),('West',1)");
        sql.execute("INSERT INTO workspace_members VALUES (1,1,'ADMIN'),(2,1,'ADMIN')");
        sql.execute("SET CONSTRAINTS ALL IMMEDIATE");
        migrate("V6__create_workspace_invites.sql");
    }

    @AfterEach
    void rollback() throws SQLException {
        if (connection != null) {
            try (Connection current = connection) {
                current.rollback();
            }
        }
    }

    private void migrate(String file) throws Exception {
        sql.execute(new ClassPathResource("db/migration/" + file).getContentAsString(StandardCharsets.UTF_8));
    }

    private void invite(int workspace, String digestCharacter) throws SQLException {
        try (java.sql.PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO workspace_invites(workspace_id,email,role,token_hash,invited_by,expires_at)
                VALUES (?, 'guest@example.invalid', 'MEMBER', repeat(?,64), 1, now() + interval '168 hours')
                """)) {
            insert.setInt(1, workspace);
            insert.setString(2, digestCharacter);
            insert.executeUpdate();
        }
    }

    private void rejects(String state, org.junit.jupiter.api.function.Executable action) throws SQLException {
        Savepoint before = connection.setSavepoint();
        SQLException error = assertThrows(SQLException.class, action);
        connection.rollback(before);
        assertEquals(state, error.getSQLState());
    }

    private int count(String query) throws SQLException {
        try (ResultSet rows = sql.executeQuery(query)) {
            assertTrue(rows.next());
            return rows.getInt(1);
        }
    }

    @Test
    void upgradePreservesMembershipAndPendingInvitesGrantNoAccess() throws SQLException {
        invite(1, "a");
        invite(2, "b");
        assertEquals(2, count("SELECT count(*) FROM workspace_members WHERE role='ADMIN' AND user_id=1"));
        assertEquals(0, count("SELECT count(*) FROM workspace_members WHERE user_id=2"));
        assertEquals(2, count("""
                SELECT count(*) FROM workspace_invites WHERE status='PENDING' AND delivery_status='PENDING'
                AND attempt_count=0 AND version=0 AND expires_at-created_at=interval '168 hours'
                """));
        assertEquals(0, count("""
                SELECT count(*) FROM information_schema.columns WHERE table_schema=current_schema()
                AND table_name='workspace_invites' AND column_name LIKE '%token%' AND column_name <> 'token_hash'
                """));
    }

    @Test
    void pendingUniquenessIsScopedAndHashesAreGloballyUnique() throws SQLException {
        invite(1, "a");
        rejects("23505", () -> invite(1, "b"));
        rejects("23505", () -> invite(2, "a"));
        sql.executeUpdate("UPDATE workspace_invites SET status='REVOKED', revoked_at=now()");
        invite(1, "b");
        sql.executeUpdate("""
                UPDATE workspace_invites SET status='EXPIRED',created_at=now()-interval '8 days',
                expires_at=now()-interval '1 day' WHERE status='PENDING'
                """);
        invite(1, "c");
        assertEquals(3, count("SELECT count(*) FROM workspace_invites"));
    }

    @Test
    void rejectsMalformedOrInconsistentRows() throws SQLException {
        invite(1, "a");
        rejects("23503", () -> invite(99, "b"));
        for (String change : new String[]{"email='Ada@example.invalid'", "role='OWNER'", "token_hash='raw'",
                "status='ACCEPTED'", "accepted_by=2", "revoked_at=now()", "status='REVOKED'",
                "expires_at=created_at", "version=-1", "delivery_status='SENT'", "attempt_count=-1",
                "status='ACCEPTED', accepted_at=expires_at, accepted_by=2"}) {
            rejects("23514", () -> sql.executeUpdate("UPDATE workspace_invites SET " + change));
        }
    }

    @Test
    void deliveryAndAcceptanceAreIndependent() throws SQLException {
        invite(1, "a");
        sql.executeUpdate("""
                UPDATE workspace_invites SET last_attempt_at=now(), attempt_count=1, delivery_status='FAILED'
                """);
        rejects("23505", () -> invite(1, "b"));
        sql.executeUpdate("""
                UPDATE workspace_invites SET token_hash=repeat('b',64), delivery_status='SENT',
                attempt_count=2, last_attempt_at=now(), version=version+1
                """);
        assertEquals(0, count("SELECT count(*) FROM workspace_invites WHERE token_hash=repeat('a',64)"));
        sql.executeUpdate("UPDATE workspace_invites SET status='ACCEPTED', accepted_by=2, accepted_at=now()");
        rejects("23514", () -> sql.executeUpdate("UPDATE workspace_invites SET revoked_at=now()"));
    }

    @Test
    void projectUpgradePreservesPopulatedV7AndEnforcesProjectScope() throws Exception {
        migrate("V7__workspace_invite_events.sql");
        invite(1, "a");
        sql.execute("INSERT INTO workspace_invite_events(invitation_id,actor_id,action) VALUES (1,1,'CREATE')");
        migrate("V8__create_projects.sql");
        migrate("V9__project_invitations.sql");
        assertEquals(1, count("SELECT count(*) FROM workspace_invite_events"));
        assertEquals(1, count("SELECT count(*) FROM workspace_invites WHERE status='PENDING'"));
        sql.execute("""
                INSERT INTO projects(workspace_id,name,start_date,target_deadline,created_by)
                VALUES (1,'Studio',current_date,current_date,1),(2,'Studio',current_date,current_date,1)
                """);
        sql.execute("UPDATE projects SET archived_at=now() WHERE id=1");
        rejects("23505", () -> sql.executeUpdate("UPDATE projects SET workspace_id=1,name='STUDIO' WHERE id=2"));
        rejects("23514", () -> sql.executeUpdate("UPDATE projects SET target_deadline=start_date-1"));
        sql.execute("INSERT INTO project_members(project_id,user_id,role) VALUES (1,1,'MANAGER')");
        rejects("23505", () -> sql.executeUpdate(
                "INSERT INTO project_members(project_id,user_id,role) VALUES (1,1,'MEMBER')"));
        rejects("23514", () -> sql.executeUpdate("UPDATE project_members SET role='ADMIN'"));
        sql.execute("""
                INSERT INTO project_invites(project_id,email,role,token_hash,invited_by,expires_at)
                VALUES (1,'guest@example.invalid','MANAGER',repeat('b',64),1,now()+interval '7 days'),
                       (2,'guest@example.invalid','MEMBER',repeat('c',64),1,now()+interval '7 days')
                """);
        rejects("23505", () -> sql.executeUpdate("UPDATE project_invites SET project_id=1 WHERE id=2"));
    }
}
