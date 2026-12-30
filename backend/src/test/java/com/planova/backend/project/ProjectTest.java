package com.planova.backend.project;

import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.service.RegistrationService;
import com.planova.backend.email.EmailMessage;
import com.planova.backend.invitation.service.InvitationSender;
import java.util.UUID;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.address=127.0.0.1", "APP_FRONTEND_URL=http://localhost:5173"})
@ActiveProfiles("test")
class ProjectTest {
    private static final String PREVIEW = "/api/v1/invites/preview";
    private static final String ACCEPT = "/api/v1/invites/accept";
    private final JdbcClient jdbc;
    private final RegistrationService registrations;
    private final AccessTokens tokens;
    private final ObjectMapper mapper;
    private final String email = UUID.randomUUID() + "@example.invalid";
    private final AtomicReference<EmailMessage> sent = new AtomicReference<>();
    private MockMvc mvc;
    private long admin;
    private long guest;
    private long workspace;

    @MockitoBean
    private InvitationSender sender;

    @Autowired
    ProjectTest(JdbcClient jdbc, RegistrationService registrations, AccessTokens tokens, ObjectMapper mapper) {
        this.jdbc = jdbc;
        this.registrations = registrations;
        this.tokens = tokens;
        this.mapper = mapper;
    }

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).build();
        admin = register(UUID.randomUUID() + "@example.invalid");
        workspace = jdbc.sql("INSERT INTO workspaces(name,created_by) VALUES ('<Studio>',?) RETURNING id")
                .param(admin).query(Long.class).single();
        jdbc.sql("INSERT INTO workspace_members(workspace_id,user_id,role) VALUES (?,?,'ADMIN')")
                .params(workspace, admin).update();
        guest = register(email);
        capture();
    }

    private void capture() {
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(count("projects") > 0);
            sent.set(call.getArgument(0));
            return null;
        }).when(sender).send(any());
    }

    private long register(String address) {
        return Long.parseLong(registrations.register("Test guest", address, "sample-password").getId());
    }

    @AfterEach
    void cleanup() {
        jdbc.sql("delete from project_invite_events where actor_id in (?,?)").params(admin, guest).update();
        jdbc.sql("delete from project_invites where project_id in (select id from projects where workspace_id=?)")
                .param(workspace).update();
        jdbc.sql("delete from project_members where project_id in (select id from projects where workspace_id=?)")
                .param(workspace).update();
        jdbc.sql("delete from projects where workspace_id=?").param(workspace).update();
        jdbc.sql("delete from workspace_invite_events where actor_id in (?,?)").params(admin, guest).update();
        jdbc.sql("delete from workspace_invites where workspace_id=?").param(workspace).update();
        jdbc.sql("delete from workspace_members where workspace_id=?").param(workspace).update();
        jdbc.sql("delete from workspaces where id=?").param(workspace).update();
        jdbc.sql("delete from users where id in (?,?)").params(admin, guest).update();
    }

    private int count(String table) {
        return jdbc.sql("select count(*) from " + table + " where workspace_id=?").param(workspace)
                .query(Integer.class).single();
    }

    private ResultActions request(long actor, MockHttpServletRequestBuilder builder, String body) throws Exception {
        if (actor > 0) {
            builder.header("Authorization", "Bearer " + tokens.issue(actor));
        }
        return mvc.perform(builder.contentType("application/json").content(body));
    }

    private JsonNode json(ResultActions result) throws Exception {
        return mapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    private String token() {
        String text = sent.get().text();
        String prefix = "http://localhost:5173/invite#token=";
        assertTrue(text.contains(prefix));
        String token = text.substring(text.indexOf(prefix) + prefix.length());
        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
        assertFalse(sent.get().toString().contains(token));
        return token;
    }

    private ResultActions link(long actor, String url, String value) throws Exception {
        return request(actor, post(url), "{\"token\":\"" + value + "\"}");
    }


    private String directory() {
        return "/api/v1/workspaces/" + workspace + "/projects";
    }

    private String create(String name) throws Exception {
        String body = """
                {"name":"%s","description":"Launch","startDate":"2030-03-01","targetDeadline":"2030-03-01"}
                """.formatted(name);
        JsonNode result = json(request(admin, post(directory()), body).andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MANAGER")).andExpect(jsonPath("$.version").value(0)));
        return "/api/v1/projects/" + result.get("id").asString();
    }

    private JsonNode invite(String project, String role) throws Exception {
        return json(request(admin, post(project + "/invites"), """
                {"email":"%s","role":"%s"}
                """.formatted(email, role)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.deliveryStatus").value("SENT")));
    }

    @Test
    void lifecycleSearchAndOptimisticVersions() throws Exception {
        String project = create("  Studio  ");
        request(0, get(project), "").andExpect(status().isUnauthorized());
        request(guest, get(project), "").andExpect(status().isNotFound());
        request(admin, get(directory() + "?search=TuD"), "").andExpect(jsonPath("$.total").value(1));
        request(admin, patch(project), """
                {"version":0,"startDate":"2030-03-02"}
                """).andExpect(status().is(422));
        request(admin, patch(project), """
                {"version":0,"name":42}
                """).andExpect(status().is(422));
        request(admin, patch(project), """
                {"version":0,"description":null,"targetDeadline":"2030-04-01"}
                """).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.name").value("Studio")).andExpect(jsonPath("$.description").doesNotExist());
        request(admin, post(project + "/archive"), "{\"version\":0}").andExpect(status().isConflict());
        request(admin, post(project + "/archive"), "{\"version\":1}").andExpect(status().isOk());
        request(admin, get(directory()), "").andExpect(jsonPath("$.total").value(0));
        request(admin, get(directory() + "?archived=true"), "").andExpect(jsonPath("$.total").value(1));
        request(admin, post(directory()), """
                {"name":"studio","startDate":"2030-03-01","targetDeadline":"2030-03-02"}
                """).andExpect(status().isConflict());
        request(admin, post(project + "/restore"), "{\"version\":2}").andExpect(status().isOk());
        request(admin, delete(project + "/members/" + admin + "?version=3"), "")
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("LAST_PROJECT_MANAGER"));
    }

    @Test
    void isolatedAccessAndMembershipChanges() throws Exception {
        String project = create("Alpha");
        String other = create("Private");
        invite(project, "MEMBER");
        String link = token();
        link(0, PREVIEW, link).andExpect(jsonPath("$.projectName").value("Alpha"))
                .andExpect(jsonPath("$.email").doesNotExist());
        link(admin, ACCEPT, link).andExpect(status().isNotFound());
        link(guest, ACCEPT, link).andExpect(status().isOk()).andExpect(jsonPath("$.projectId").isString());
        link(guest, ACCEPT, link).andExpect(status().isNotFound());
        request(guest, get(directory()), "").andExpect(jsonPath("$.total").value(1));
        request(guest, post(directory()), "{}").andExpect(status().isForbidden());
        request(guest, get(other), "").andExpect(status().isNotFound());
        request(guest, get(other + "/members"), "").andExpect(status().isNotFound());
        request(guest, get(project + "/members"), "").andExpect(jsonPath("$.total").value(2));
        request(guest, get(project + "/invites"), "").andExpect(status().isForbidden());
        request(guest, patch(project), "{}").andExpect(status().isForbidden());
        request(admin, patch(project + "/members/" + guest), """
                {"role":"MANAGER","version":1}
                """).andExpect(status().isNoContent());
        request(guest, get(project + "/invites"), "").andExpect(status().isOk());
        request(admin, delete(project + "/members/" + guest + "?version=2"), "")
                .andExpect(status().isNoContent());
        request(guest, get(project), "").andExpect(status().isNotFound());
    }

    @Test
    void workspaceRemovalCannotOrphanProject() throws Exception {
        String project = create("Alpha");
        invite(project, "MANAGER");
        link(guest, ACCEPT, token()).andExpect(status().isOk());
        request(admin, delete(project + "/members/" + admin + "?version=1"), "")
                .andExpect(status().isNoContent());
        String remove = "/api/v1/workspaces/" + workspace + "/members/" + guest + "?version=1";
        request(admin, delete(remove), "").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LAST_PROJECT_MANAGER"));
        request(guest, get(project), "").andExpect(status().isOk());
        request(admin, get(project), "").andExpect(jsonPath("$.canManage").value(true));
    }

    @Test
    void adminOfferRequiresSeparateAcceptanceAndPreservesAdmin() throws Exception {
        String project = create("Alpha");
        invite("/api/v1/workspaces/" + workspace, "ADMIN");
        String workspaceToken = token();
        invite(project, "MEMBER");
        String projectToken = token();
        link(guest, ACCEPT, projectToken).andExpect(status().isConflict());
        assertEquals(1, count("workspace_members"));
        link(guest, ACCEPT, workspaceToken).andExpect(status().isOk());
        link(guest, ACCEPT, projectToken).andExpect(status().isOk());
        request(guest, get(project), "").andExpect(jsonPath("$.role").value("MEMBER"))
                .andExpect(jsonPath("$.canManage").value(true));
    }

    @Test
    void rotationRevokeAndRateLimit() throws Exception {
        String project = create("Alpha");
        JsonNode row = invite(project, "MEMBER");
        String path = project + "/invites/" + row.get("id").asString();
        String first = token();
        for (int index = 0; index < 2; index++) {
            row = json(request(admin, post(path + "/resend"), "{\"version\":" + row.get("version") + "}")
                    .andExpect(status().isOk()));
        }
        link(0, PREVIEW, first).andExpect(status().isNotFound());
        request(admin, post(path + "/resend"), "{\"version\":" + row.get("version") + "}")
                .andExpect(status().isTooManyRequests());
        request(admin, delete(path + "?version=0"), "").andExpect(status().isConflict());
        request(admin, delete(path + "?version=" + row.get("version")), "").andExpect(status().isNoContent());
        link(0, PREVIEW, token()).andExpect(status().isNotFound());
    }

    @Test
    void concurrentAcceptanceConsumesOnlyOnceAndClosesRedundantLink() throws Exception {
        String project = create("Alpha");
        invite("/api/v1/workspaces/" + workspace, "MEMBER");
        String redundant = token();
        invite(project, "MANAGER");
        String value = token();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Integer> accept = () -> {
                start.await();
                return link(guest, ACCEPT, value).andReturn().getResponse().getStatus();
            };
            Future<Integer> a = pool.submit(accept);
            Future<Integer> b = pool.submit(accept);
            start.countDown();
            assertEquals(List.of(200, 404), java.util.stream.Stream.of(a.get(10, TimeUnit.SECONDS),
                    b.get(10, TimeUnit.SECONDS)).sorted().toList());
        }
        link(0, PREVIEW, redundant).andExpect(status().isNotFound());
        assertEquals(2, count("workspace_members"));
    }

    @Test
    void rollbackIncludesBootstrapMembershipAndInvitationAudit(@Autowired PlatformTransactionManager manager)
            throws Exception {
        TransactionTemplate transaction = new TransactionTemplate(manager);
        transaction.executeWithoutResult(tx -> {
            try {
                create("Rolled back");
                assertEquals(1, count("projects"));
                tx.setRollbackOnly();
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        });
        assertEquals(0, count("projects"));
        String project = create("Alpha");
        invite(project, "MEMBER");
        transaction.executeWithoutResult(tx -> {
            try {
                link(guest, ACCEPT, token()).andExpect(status().isOk());
                assertEquals(2, count("workspace_members"));
                tx.setRollbackOnly();
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        });
        assertEquals(1, count("workspace_members"));
        assertEquals(0, jdbc.sql("select count(*) from project_invite_events where actor_id=?")
                .param(guest).query(Integer.class).single());
        link(guest, ACCEPT, token()).andExpect(status().isOk());
    }

    @Test
    void managerDemotionRevokesLinksAndWorkspaceRemovalClearsAllProjects() throws Exception {
        String first = create("Alpha");
        String second = create("Beta");
        for (String project : List.of(first, second)) {
            invite(project, "MANAGER");
            link(guest, ACCEPT, token()).andExpect(status().isOk());
            request(guest, post(project + "/invites"), """
                    {"email":"future@example.invalid","role":"MEMBER"}
                    """).andExpect(status().isCreated());
        }
        String pending = token();
        request(admin, patch(second + "/members/" + guest), """
                {"role":"MEMBER","version":1}
                """).andExpect(status().isNoContent());
        request(admin, patch(second + "/members/" + guest), """
                {"role":"MANAGER","version":2}
                """).andExpect(status().isNoContent());
        link(0, PREVIEW, pending).andExpect(status().isNotFound());
        request(admin, delete("/api/v1/workspaces/" + workspace + "/members/" + guest + "?version=1"), "")
                .andExpect(status().isNoContent());
        for (String project : List.of(first, second)) {
            request(guest, get(project), "").andExpect(status().isNotFound());
            request(admin, get(project + "/members"), "").andExpect(jsonPath("$.total").value(1));
            request(admin, get(project + "/invites"), "").andExpect(jsonPath("$.total").value(0));
        }
    }

    @Test
    void senderBudgetSpansProjectsAndWorkspaces() throws Exception {
        String project = create("Alpha");
        for (int i = 0; i < 10; i++) {
            String path = i % 2 == 0 ? project : "/api/v1/workspaces/" + workspace;
            request(admin, post(path + "/invites"), """
                    {"email":"person%d@example.invalid","role":"MEMBER"}
                    """.formatted(i)).andExpect(status().isCreated());
        }
        request(admin, post(project + "/invites"), """
                {"email":"blocked@example.invalid","role":"MEMBER"}
                """).andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
    }

    @Test
    void concurrentManagersCannotRemoveEachOther() throws Exception {
        String project = create("Alpha");
        invite(project, "MANAGER");
        link(guest, ACCEPT, token()).andExpect(status().isOk());
        String roster = project + "/members/";
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> a = pool.submit(() -> {
                start.await();
                return request(admin, delete(roster + guest + "?version=1"), "")
                        .andReturn().getResponse().getStatus();
            });
            Future<Integer> b = pool.submit(() -> {
                start.await();
                return request(guest, delete(roster + admin + "?version=1"), "")
                        .andReturn().getResponse().getStatus();
            });
            start.countDown();
            List<Integer> results = List.of(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
            assertTrue(results.contains(204));
            assertTrue(results.contains(404) || results.contains(409));
        }
        request(admin, get(roster.substring(0, roster.length() - 1)), "").andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void archiveAndExpiryBlockAcceptanceWithoutGrantingAccess() throws Exception {
        String project = create("Alpha");
        invite(project, "MEMBER");
        String pending = token();
        request(admin, post(project + "/archive"), "{\"version\":0}").andExpect(status().isOk());
        link(0, PREVIEW, pending).andExpect(status().isNotFound());
        link(guest, ACCEPT, pending).andExpect(status().isNotFound());
        request(admin, post(project + "/restore"), "{\"version\":1}").andExpect(status().isOk());
        link(0, PREVIEW, pending).andExpect(status().isOk());
        jdbc.sql("update workspaces set archived_at=now() where id=?").param(workspace).update();
        link(guest, ACCEPT, pending).andExpect(status().isNotFound());
        request(admin, patch(project), """
                {"name":"Blocked","version":2}
                """).andExpect(status().isConflict());
        jdbc.sql("update workspaces set archived_at=null where id=?").param(workspace).update();
        jdbc.sql("""
                update project_invites set created_at=now()-interval '8 days', expires_at=now()-interval '1 day'
                where invited_by=?
                """).param(admin).update();
        link(guest, ACCEPT, pending).andExpect(status().isNotFound());
        assertEquals(1, count("workspace_members"));
    }

    @Test
    void invisibleProjectRejectsEveryManagementPath() throws Exception {
        String project = create("Alpha");
        JsonNode row = invite(project, "MEMBER");
        String path = project + "/invites/" + row.get("id").asString();
        for (MockHttpServletRequestBuilder endpoint : List.of(get(project), patch(project),
                post(project + "/archive"), post(project + "/restore"), get(project + "/members"),
                patch(project + "/members/" + admin), delete(project + "/members/" + admin + "?version=0"),
                get(project + "/invites"), post(project + "/invites"), post(path + "/resend"),
                delete(path + "?version=0"))) {
            request(guest, endpoint, "{}").andExpect(status().isNotFound());
        }
        request(guest, get(directory()), "").andExpect(status().isNotFound());
        request(guest, post(directory()), "{}").andExpect(status().isNotFound());
    }
}
