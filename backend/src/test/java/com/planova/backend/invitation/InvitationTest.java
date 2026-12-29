package com.planova.backend.invitation;

import com.planova.backend.auth.security.AccessTokens;
import com.planova.backend.auth.service.RegistrationService;
import com.planova.backend.email.EmailMessage;
import com.planova.backend.invitation.service.InvitationSender;
import com.planova.backend.invitation.service.InvitationMail;
import com.planova.backend.invitation.security.InvitationTokens;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"server.address=127.0.0.1", "APP_FRONTEND_URL=http://localhost:5173"})
@ActiveProfiles("test")
class InvitationTest {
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
    private String root;

    @MockitoBean
    private InvitationSender sender;

    @Autowired
    InvitationTest(JdbcClient jdbc, RegistrationService registrations, AccessTokens tokens, ObjectMapper mapper) {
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
        root = "/api/v1/workspaces/" + workspace + "/invites";
        capture();
    }

    private void capture() {
        doAnswer(call -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(count("workspace_invites") > 0);
            sent.set(call.getArgument(0));
            return null;
        }).when(sender).send(any());
    }

    private long register(String address) {
        return Long.parseLong(registrations.register("Test guest", address, "sample-password").getId());
    }

    @AfterEach
    void cleanup() {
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

    private ResultActions create(String recipient) throws Exception {
        return request(admin, post(root), "{\"email\":\"" + recipient + "\",\"role\":\"MEMBER\"}");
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

    private ResultActions resend(long id, long version) throws Exception {
        return request(admin, post(root + "/" + id + "/resend"), "{\"version\":" + version + "}");
    }

    @Test
    void previewBeforeRegistrationAndExplicitAcceptance() throws Exception {
        JsonNode created = json(create("  " + email.toUpperCase(java.util.Locale.ROOT) + "  ")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.deliveryStatus").value("SENT"))
                .andExpect(jsonPath("$.email").value(email)).andExpect(jsonPath("$.id").isString()));
        String value = token();
        assertTrue(sent.get().html().contains("&lt;Studio&gt;"));
        assertFalse(created.toString().contains(value));
        String digest = jdbc.sql("select token_hash from workspace_invites where workspace_id=?")
                .param(workspace).query(String.class).single();
        assertTrue(digest.equals(new InvitationTokens().digest(value)));
        JsonNode list = json(request(admin, get(root), "").andExpect(jsonPath("$.total").value(1)));
        assertFalse(list.toString().contains(digest) || list.toString().contains(value));
        link(0, PREVIEW, value).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$.workspaceName").value("<Studio>")).andExpect(jsonPath("$.email").doesNotExist());
        link(0, ACCEPT, value).andExpect(status().isUnauthorized());
        link(admin, ACCEPT, value).andExpect(status().isNotFound());
        assertEquals(1, count("workspace_members"));
        guest = register(email);
        link(guest, ACCEPT, value).andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceId").value(Long.toString(workspace)));
        link(guest, ACCEPT, value).andExpect(status().isNotFound());
        link(0, PREVIEW, value).andExpect(status().isNotFound());
        request(guest, get(root), "").andExpect(status().isForbidden());
        create(email).andExpect(status().isConflict());
        assertEquals(2, count("workspace_members"));
        assertEquals(1L, jdbc.sql("select version from workspaces where id=?").param(workspace).query(Long.class).single());
        assertEquals(2, jdbc.sql("select count(*) from workspace_invite_events where invitation_id=?")
                .param(Long.parseLong(created.get("id").stringValue())).query(Integer.class).single());
    }

    @Test
    void failureRotationRevocationAndStaleWrites() throws Exception {
        doThrow(new IllegalStateException("offline")).when(sender).send(any());
        JsonNode created = json(create(email).andExpect(status().isCreated())
                .andExpect(jsonPath("$.deliveryStatus").value("FAILED")));
        long id = Long.parseLong(created.get("id").stringValue());
        long version = created.get("version").longValue();
        create(email).andExpect(status().isConflict());
        capture();
        resend(id, version - 1).andExpect(status().isConflict());
        JsonNode retried = json(resend(id, version).andExpect(jsonPath("$.deliveryStatus").value("SENT")));
        String previous = token();
        JsonNode rotated = json(resend(id, retried.get("version").longValue()).andExpect(status().isOk()));
        link(0, PREVIEW, previous).andExpect(status().isNotFound());
        link(0, PREVIEW, token()).andExpect(status().isOk());
        long current = rotated.get("version").longValue();
        resend(id, current).andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        request(admin, delete(root + "/" + id + "?version=" + version), "").andExpect(status().isConflict());
        request(admin, delete(root + "/" + id + "?version=" + current), "").andExpect(status().isNoContent());
        link(0, PREVIEW, token()).andExpect(status().isNotFound());
        request(admin, get(root), "").andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void unauthorizedAndInvalidRequestsDoNotSend() throws Exception {
        guest = register(email);
        request(0, post(root), "{").andExpect(status().isUnauthorized());
        request(guest, get(root), "").andExpect(status().isNotFound());
        request(guest, post(root), "{}").andExpect(status().isNotFound());
        request(admin, post(root), "{\"email\":123,\"role\":\"ADMIN\"}").andExpect(status().isUnprocessableEntity());
        request(admin, post(root), "{\"email\":\"a@example.org\",\"role\":\"OWNER\"}")
                .andExpect(status().isUnprocessableEntity());
        create("bad").andExpect(status().isUnprocessableEntity());
        link(0, PREVIEW, "invalid").andExpect(status().isNotFound());
        assertThrows(IllegalArgumentException.class, () -> new InvitationMail("http://untrusted.example"));
        verifyNoInteractions(sender);
    }

    @Test
    void expiredAndArchivedLinksCannotGrantAccess() throws Exception {
        guest = register(email);
        create(email).andExpect(status().isCreated());
        String old = token();
        jdbc.sql("""
                update workspace_invites set created_at=now()-interval '8 days',expires_at=now()-interval '1 hour'
                where workspace_id=?
                """).param(workspace).update();
        link(guest, ACCEPT, old).andExpect(status().isNotFound());
        create(email).andExpect(status().isCreated());
        jdbc.sql("update workspaces set archived_at=now() where id=?").param(workspace).update();
        link(guest, ACCEPT, token()).andExpect(status().isNotFound());
        link(0, PREVIEW, token()).andExpect(status().isNotFound());
        create("new@example.invalid").andExpect(status().isNotFound());
        assertEquals(1, count("workspace_members"));
    }

    @Test
    void emptyOrMalformedPreviewRequestsAreThrottledByDirectPeer() throws Exception {
        for (int i = 0; i < 60; i++) {
            mvc.perform(post(PREVIEW).with(request -> {
                request.setRemoteAddr("192.0.2.10");
                return request;
            }).contentType("application/json").content("{")).andExpect(status().isBadRequest());
        }
        mvc.perform(post(PREVIEW).with(request -> {
            request.setRemoteAddr("192.0.2.10");
            return request;
        }).header("X-Forwarded-For", "192.0.2.11").contentType("application/json").content("{}"))
                .andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
    }

    @Test
    void acceptanceRollsBackMembershipAndAuditTogether(@Autowired PlatformTransactionManager manager)
            throws Exception {
        guest = register(email);
        create(email).andExpect(status().isCreated());
        new TransactionTemplate(manager).executeWithoutResult(tx -> {
            try {
                link(guest, ACCEPT, token()).andExpect(status().isOk());
                assertEquals(2, count("workspace_members"));
                tx.setRollbackOnly();
            } catch (Exception failure) {
                throw new AssertionError(failure);
            }
        });
        assertEquals(1, count("workspace_members"));
        assertEquals(0, jdbc.sql("select count(*) from workspace_invite_events where actor_id=?")
                .param(guest).query(Integer.class).single());
        link(guest, ACCEPT, token()).andExpect(status().isOk());
    }

    @Test
    void removedAuthorityAndDuplicateMembershipRejectOutstandingLinks() throws Exception {
        guest = register(email);
        create(email).andExpect(status().isCreated());
        jdbc.sql("update workspace_members set role='MEMBER' where workspace_id=? and user_id=?")
                .params(workspace, admin).update();
        link(guest, ACCEPT, token()).andExpect(status().isNotFound());
        link(0, PREVIEW, token()).andExpect(status().isNotFound());
        jdbc.sql("update workspace_members set role='ADMIN' where workspace_id=? and user_id=?")
                .params(workspace, admin).update();
        jdbc.sql("insert into workspace_members(workspace_id,user_id,role) values (?,?,'ADMIN')")
                .params(workspace, guest).update();
        link(guest, ACCEPT, token()).andExpect(status().isConflict());
        request(guest, get(root), "").andExpect(status().isOk());
    }

    @Test
    void inviterLimitCountsFailedAttemptsAndRejectsWithoutSavingAnotherRow() throws Exception {
        doThrow(new IllegalStateException("offline")).when(sender).send(any());
        for (int i = 0; i < 10; i++) {
            create("recipient" + i + "@example.invalid").andExpect(status().isCreated());
        }
        create("blocked@example.invalid").andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
        assertEquals(10, count("workspace_invites"));
    }

    @Test
    void lateFailureCannotOverwriteSuccessfulResend() throws Exception {
        CountDownLatch issued = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        doAnswer(call -> {
            if (sent.compareAndSet(null, call.getArgument(0))) {
                issued.countDown();
                assertTrue(finish.await(15, TimeUnit.SECONDS));
                throw new IllegalStateException("delayed failure");
            }
            return null;
        }).when(sender).send(any());
        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<ResultActions> creation = pool.submit(() -> create(email));
            try {
                assertTrue(issued.await(10, TimeUnit.SECONDS));
                JsonNode pending = json(request(admin, get(root), "")).get("items").get(0);
                resend(Long.parseLong(pending.get("id").stringValue()), pending.get("version").longValue())
                        .andExpect(jsonPath("$.deliveryStatus").value("SENT"));
            } finally {
                finish.countDown();
            }
            creation.get(10, TimeUnit.SECONDS).andExpect(status().isCreated());
        }
        request(admin, get(root), "").andExpect(jsonPath("$.items[0].deliveryStatus").value("SENT"));
    }

    @Test
    void onlyOneConcurrentAcceptanceSucceeds() throws Exception {
        guest = register(email);
        request(admin, post(root), "{\"email\":\"" + email + "\",\"role\":\"ADMIN\"}").andExpect(status().isCreated());
        String secret = token();
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = pool.submit(() -> accept(start, secret));
            Future<Integer> second = pool.submit(() -> accept(start, secret));
            start.countDown();
            List<Integer> codes = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));
            assertEquals(List.of(200, 404), codes.stream().sorted().toList());
        }
        request(guest, get(root), "").andExpect(status().isOk());
        assertEquals(2, count("workspace_members"));
    }

    private int accept(CountDownLatch start, String secret) throws Exception {
        assertTrue(start.await(5, TimeUnit.SECONDS));
        return link(guest, ACCEPT, secret).andReturn().getResponse().getStatus();
    }
}
