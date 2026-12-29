package com.planova.backend.workspace;

import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.service.RegistrationService;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "server.address=127.0.0.1")
@ActiveProfiles("test")
class WorkspaceTest {
    private static final String ROOT = "/api/v1/workspaces";
    private final JdbcClient jdbc;
    private final RegistrationService registrations;
    private final AccessTokens tokens;
    private final ObjectMapper mapper;
    private MockMvc mvc;
    private long owner;
    private long other;

    @Autowired
    WorkspaceTest(JdbcClient jdbc, RegistrationService registrations, AccessTokens tokens, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.registrations = registrations;
        this.tokens = tokens;
        this.mapper = mapper;
    }

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        owner = user();
        other = user();
    }

    private long user() {
        return Long.parseLong(registrations.register("Ada", UUID.randomUUID() + "@example.invalid",
                "test-password").getId());
    }

    @AfterEach
    void cleanup() {
        jdbc.sql("delete from workspace_invite_events where actor_id in (?,?)").params(owner, other).update();
        jdbc.sql("delete from workspace_invites where invited_by in (?,?)").params(owner, other).update();
        jdbc.sql("delete from workspace_members where workspace_id in (select id from workspaces where created_by in (?,?))")
                .params(owner, other).update();
        jdbc.sql("delete from workspaces where created_by in (?,?)").params(owner, other).update();
        jdbc.sql("delete from users where id in (?,?)").params(owner, other).update();
    }

    private ResultActions send(long actor, MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + tokens.issue(actor))
                .contentType("application/json").content(body));
    }

    private ResultActions create(long actor, String name) throws Exception {
        return send(actor, post(ROOT), "{\"name\":\"" + name + "\"}");
    }

    private long workspace() throws Exception {
        String json = create(owner, " Studio ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Studio")).andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.id").isString()).andExpect(jsonPath("$.version").value(0))
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(mapper.readTree(json).get("id").stringValue());
    }

    private void seedMember(long workspace, String role) {
        jdbc.sql("insert into workspace_members(workspace_id,user_id,role) values(?,?,?)")
                .params(workspace, other, role).update();
    }

    @Test
    void lifecycle() throws Exception {
        long id = workspace();
        String path = ROOT + "/" + id;
        create(other, "STUDIO").andExpect(status().isCreated());
        send(owner, get(ROOT + "?size=1"), "").andExpect(jsonPath("$.total").value(1));
        send(owner, patch(path), "{\"name\":\"studio\",\"version\":0}").andExpect(jsonPath("$.version").value(1));
        send(owner, post(path + "/archive"), "{\"version\":0}").andExpect(status().isConflict());
        send(owner, post(path + "/archive"), "{\"version\":1}").andExpect(jsonPath("$.archived").value(true));
        create(owner, "STUDIO").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("WORKSPACE_NAME_EXISTS"));
        send(owner, get(ROOT), "").andExpect(jsonPath("$.total").value(0));
        send(owner, get(ROOT + "?archived=true"), "").andExpect(jsonPath("$.total").value(1));
        send(owner, patch(path), "{\"name\":\"No\",\"version\":2}").andExpect(status().isConflict());
        send(owner, post(path + "/restore"), "{\"version\":2}").andExpect(jsonPath("$.archived").value(false));
    }

    @Test
    void authorizationAndRevocation() throws Exception {
        long id = workspace();
        String path = ROOT + "/" + id;
        String roster = path + "/members";
        String change = "{\"role\":\"ADMIN\",\"version\":0}";
        send(other, get(path), "").andExpect(status().isNotFound());
        send(other, get(roster), "").andExpect(status().isNotFound());
        send(owner, patch(roster + "/" + other), change).andExpect(status().isNotFound());
        send(owner, delete(roster + "/" + owner + "?version=0"), "").andExpect(status().isConflict());
        seedMember(id, "MEMBER");
        send(other, get(roster), "").andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].email").doesNotExist());
        send(other, patch(roster + "/" + other), change).andExpect(status().isForbidden());
        send(owner, patch(roster + "/" + other), change).andExpect(status().isNoContent());
        create(owner, "Taken").andExpect(status().isCreated());
        send(other, patch(path), "{\"name\":\"taken\",\"version\":1}").andExpect(status().isConflict());
        String bearer = "Bearer " + tokens.issue(other);
        mvc.perform(get(path).header("Authorization", bearer)).andExpect(jsonPath("$.version").value(1));
        send(owner, delete(roster + "/" + other + "?version=1"), "").andExpect(status().isNoContent());
        mvc.perform(get(path).header("Authorization", bearer)).andExpect(status().isNotFound());
    }

    @Test
    void inputAndAuthentication() throws Exception {
        mvc.perform(post(ROOT).contentType("application/json").content("{")).andExpect(status().isUnauthorized());
        send(owner, post(ROOT), "{").andExpect(status().isBadRequest());
        send(owner, post(ROOT), "{\"name\":123}").andExpect(status().isUnprocessableEntity());
        create(owner, " a ").andExpect(status().isUnprocessableEntity());
        create(owner, "x".repeat(101)).andExpect(status().isUnprocessableEntity());
        send(owner, get(ROOT + "?size=101"), "").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rosterVersionAndArchiveVisibility() throws Exception {
        long id = workspace();
        seedMember(id, "ADMIN");
        String path = ROOT + "/" + id;
        String target = path + "/members/" + other;
        send(owner, patch(target), "{\"role\":\"MANAGER\",\"version\":0}").andExpect(status().isUnprocessableEntity());
        send(owner, patch(target), "{\"role\":\"MEMBER\",\"version\":0}").andExpect(status().isNoContent());
        send(owner, delete(target + "?version=0"), "").andExpect(jsonPath("$.code").value("STALE_WORKSPACE"));
        send(owner, patch(path + "/members/" + owner), "{\"role\":\"MEMBER\",\"version\":1}")
                .andExpect(jsonPath("$.code").value("LAST_WORKSPACE_ADMIN"));
        send(owner, post(path + "/archive"), "{\"version\":1}").andExpect(status().isOk());
        send(other, get(path + "/members"), "").andExpect(status().isNotFound());
        send(other, get(ROOT + "?archived=true"), "").andExpect(jsonPath("$.total").value(0));
        send(owner, delete(target + "?version=2"), "").andExpect(status().isConflict());
        send(owner, get(path + "/members?size=1&page=1"), "").andExpect(jsonPath("$.items[0].userId")
                .value(Long.toString(other)));
    }

    @Test
    void adminLossPermanentlyRevokesOnlyTheirPendingLinksInThisWorkspace() throws Exception {
        long id = workspace();
        String path = ROOT + "/" + id + "/members/";
        long second = Long.parseLong(mapper.readTree(create(owner, "Another").andReturn()
                .getResponse().getContentAsString()).get("id").stringValue());
        seedMember(id, "ADMIN");
        seedMember(second, "ADMIN");
        long link = pending(id, other);
        long differentAdmin = pending(id, owner);
        long differentWorkspace = pending(second, other);
        send(owner, patch(path + other), "{\"role\":\"MEMBER\",\"version\":0}").andExpect(status().isNoContent());
        send(owner, patch(path + other), "{\"role\":\"ADMIN\",\"version\":1}").andExpect(status().isNoContent());
        assertRevokedOnce(link);
        long fresh = pending(id, other);
        send(owner, delete(path + other + "?version=1"), "").andExpect(status().isConflict());
        assertPending(fresh);
        send(owner, delete(path + other + "?version=2"), "").andExpect(status().isNoContent());
        assertRevokedOnce(fresh);
        assertRevokedOnce(link);
        send(owner, delete(path + owner + "?version=3"), "").andExpect(status().isConflict());
        assertPending(differentAdmin);
        assertPending(differentWorkspace);
    }

    private long pending(long workspace, long inviter) {
        return jdbc.sql("""
                INSERT INTO workspace_invites(workspace_id,email,role,token_hash,invited_by,expires_at)
                VALUES (?, ?, 'MEMBER', ?, ?, now()+interval '168 hours') RETURNING id
                """).params(workspace, UUID.randomUUID() + "@example.invalid",
                        UUID.randomUUID().toString().replace("-", "").repeat(2), inviter).query(Long.class).single();
    }

    private void assertRevokedOnce(long invite) {
        assertEquals(1, jdbc.sql("""
                SELECT count(*) FROM workspace_invites WHERE id=? AND status='REVOKED'
                AND revoked_at IS NOT NULL AND version=1
                """).param(invite).query(Integer.class).single());
    }

    private void assertPending(long invite) {
        assertEquals(1, jdbc.sql("""
                SELECT count(*) FROM workspace_invites WHERE id=? AND status='PENDING'
                AND revoked_at IS NULL AND version=0
                """).param(invite).query(Integer.class).single());
    }

    @Test
    void rollback(@Autowired PlatformTransactionManager manager) {
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            try {
                workspace();
                tx.setRollbackOnly();
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        });
        assertEquals(0, jdbc.sql("select count(*) from workspaces where created_by=?").param(owner)
                .query(Integer.class).single());
    }

    @Test
    void concurrentCreation() throws Exception {
        assertEquals(List.of(201, 409), race(() -> create(owner, "Studio"), () -> create(owner, "studio")));
        assertEquals(1, jdbc.sql("select count(*) from workspace_members where user_id=?").param(owner)
                .query(Integer.class).single());
    }

    @Test
    void competingAdminRemovals() throws Exception {
        long id = workspace();
        seedMember(id, "ADMIN");
        String path = ROOT + "/" + id + "/members/";
        assertEquals(List.of(204, 409), race(() -> send(owner, delete(path + owner + "?version=0"), ""),
                () -> send(other, delete(path + other + "?version=0"), "")));
        assertEquals(1, jdbc.sql("select count(*) from workspace_members where workspace_id=? and role='ADMIN'")
                .param(id).query(Integer.class).single());
    }

    private List<Integer> race(Callable<ResultActions> first, Callable<ResultActions> second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> left = pool.submit(() -> run(first, start));
            Future<Integer> right = pool.submit(() -> run(second, start));
            return List.of(left.get(15, TimeUnit.SECONDS), right.get(15, TimeUnit.SECONDS))
                    .stream().sorted().toList();
        }
    }

    private int run(Callable<ResultActions> call, CyclicBarrier start) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        return call.call().andReturn().getResponse().getStatus();
    }
}
