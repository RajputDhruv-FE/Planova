package com.planova.backend.auth;

import com.planova.backend.auth.entity.IdentityProvider;
import com.planova.backend.auth.repository.UserIdentityRepository;
import com.planova.backend.auth.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class IdentityTest {
    private final TransactionTemplate transaction;
    private final JdbcClient jdbc;
    private final UserIdentityRepository identities;
    private final UserRepository users;
    private final String email = UUID.randomUUID() + "@example.invalid";

    @Autowired
    IdentityTest(PlatformTransactionManager manager, JdbcClient jdbc, UserIdentityRepository identities,
                 UserRepository users) {
        this.transaction = new TransactionTemplate(manager);
        this.jdbc = jdbc;
        this.identities = identities;
        this.users = users;
    }

    private long create(String address) {
        return jdbc.sql("INSERT INTO users(name,email) VALUES ('Ada',?) RETURNING id")
                .param(address).query(Long.class).single();
    }

    @Test
    void rejectsOrphanAtCommitAndRollsBack() {
        RuntimeException failure = assertThrows(RuntimeException.class,
                () -> transaction.executeWithoutResult(status -> create(email)));
        assertConstraint(failure);
        assertEquals(0, jdbc.sql("SELECT count(*) FROM users WHERE email=?").param(email).query(Integer.class).single());
    }

    private void assertConstraint(Throwable failure) {
        while (failure.getCause() != null) {
            failure = failure.getCause();
        }
        assertTrue(failure instanceof SQLException);
        assertEquals("23514", ((SQLException) failure).getSQLState());
    }

    @Test
    void bothUniqueKeysAndLastMethodAreProtected() {
        long id = transaction.execute(status -> {
            long user = create(email);
            assertEquals(1, identities.insertIfAbsent(user, "GOOGLE", email));
            return user;
        });
        try {
            transaction.executeWithoutResult(status -> {
                assertEquals(id, identities.findByProviderAndProviderSubject(IdentityProvider.GOOGLE, email)
                        .orElseThrow().getUserId());
                assertEquals(0, identities.insertIfAbsent(id, "GOOGLE", "other-" + email));
                assertEquals(0, identities.insertIfAbsent(create("other-" + email), "GOOGLE", email));
                assertEquals(0, users.replacePassword(id, "invalid"));
                status.setRollbackOnly();
            });
            assertConstraint(assertThrows(RuntimeException.class, () -> transaction.executeWithoutResult(status ->
                    jdbc.sql("DELETE FROM user_identities WHERE user_id=?").param(id).update())));
            assertEquals(1, identities.findByUserId(id).size());
        } finally {
            transaction.executeWithoutResult(status -> {
                jdbc.sql("DELETE FROM user_identities WHERE user_id=?").param(id).update();
                jdbc.sql("DELETE FROM users WHERE id=?").param(id).update();
            });
        }
    }

    @Test
    void upgradePreservesExistingPasswordAndSession(@Autowired DataSource source,
                                                     @Autowired PasswordEncoder encoder) throws Exception {
        try (Connection connection = source.getConnection(); Statement sql = connection.createStatement()) {
            connection.setAutoCommit(false);
            try {
                String schema = "upgrade_" + UUID.randomUUID().toString().replace("-", "");
                sql.execute("CREATE SCHEMA " + schema);
                sql.execute("SET LOCAL search_path TO " + schema);
                migrate(sql, "V2__create_users.sql");
                migrate(sql, "V3__create_refresh_sessions.sql");
                String hash = encoder.encode(UUID.randomUUID().toString());
                try (java.sql.PreparedStatement insert = connection.prepareStatement(
                        "INSERT INTO users(name,email,password_hash) VALUES ('Ada',?,?)")) {
                    insert.setString(1, email);
                    insert.setString(2, hash);
                    insert.executeUpdate();
                }
                sql.execute("INSERT INTO refresh_sessions(user_id,token_hash,expires_at) VALUES(1,repeat('a',64),now())");
                sql.execute("SET CONSTRAINTS ALL IMMEDIATE");
                migrate(sql, "V4__add_external_auth_identities.sql");
                try (ResultSet rows = sql.executeQuery(
                        "SELECT password_hash FROM users u JOIN refresh_sessions s ON u.id=s.user_id")) {
                    assertTrue(rows.next());
                    assertTrue(hash.equals(rows.getString(1)));
                }
            } finally {
                connection.rollback();
            }
        }
    }

    private void migrate(Statement sql, String name) throws Exception {
        sql.execute(new ClassPathResource("db/migration/" + name).getContentAsString(StandardCharsets.UTF_8));
    }
}
