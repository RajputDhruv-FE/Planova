# Planova — Decisions

## P02-07 approved project defaults

The owner approved the [project plan](ProjectPlan.md). Workspace admins create projects. Names are unique within a workspace including archived rows. Dates are required, description optional. Preserve separate roles and explicit acceptance. The hourly sender budget spans both invitation types. Recipient budgets are per scope. Preserve pending workspace administrator offers by requiring separate resolution.

## P02-06 workspace invitation decisions

Approved 2026-12-29. Count creates and resends together. Allow 10 sends per inviter per hour, 3 per recipient per workspace per hour and 60 public previews per IP per five minutes. Reject excess requests with 429 and Retry-After. Removing or demoting an issuing admin permanently revokes their pending workspace links, even if they later regain the role.

## P02-05 workspace management

The owner approved the [implementation plan](WorkspacePlan.md), including creator administration, roster visibility, archive restrictions, validation and workspace version checks for membership writes.

Workspace names are unique per original creator, ignoring case. Archived workspaces retain their names. These rules apply to creation and rename, including edits by another administrator. Different creators may use the same name. See the [workspace plan](WorkspacePlan.md).

## P02-GAUTH-R · 2026-12-26

The approved v3 refactor supersedes browser credential submission. Google web credentials stay backend-only. Use the Boot-managed OAuth2 Client, confidential authorization code and S256 PKCE, state and OIDC nonce. Keep browser-bound, five-minute single-use requests in memory, capped at 10,000. Keep the V4 identity model and Strict refresh cookie. Allow Lax only for temporary callback correlation. Use full-page navigation normally and a popup for pending invitations. No provider credential storage, linking or extra service permissions. See [OAuth security](GoogleAuthentication.md).


## P02-04 login protection · 2026-12-25

Owner approved 10 attempts per normalized email and 60 per IP in five minutes, counting successes and failures. Each in-memory index holds up to 10,000 active keys. At capacity, reject new keys with 429 and Retry-After until space expires. Implementation uses a rolling window with monotonic time, shared within one JVM and cleared at restart. Use the servlet peer address without parsing forwarded headers. Revisit trusted proxy configuration and shared limits before multi-instance deployment.

The developer formally accepted [Backend Coding Standards](BackendCodingStandards.md) and the authentication refactoring on 2026-12-22. Acceptance covers BCS-01 through BCS-03 and AUTH-REF-01 through AUTH-REF-08, including ModelMapper 3.2.4 adoption, unused Lombok removal and the documented exceptions below. The accepted approach uses feature packages, separate POJOs, service interfaces with constructor injection, centralized MVC error handling and Spring Data JPA with specialized atomic SQL behind repositories.

## Authentication implementation conventions · 2026-12-22

ModelMapper 3.2.4 passed the Java 21 build, explicit property allowlist, proxy and response checks. Use it for the approved user-to-profile type map with server ID conversion by hand. Authentication requests and secrets remain manually handled. Removed unused Lombok dependency and compiler processor entries after source checks and clean build verification. No new security starter or formatter.

Spring Data handles entity lookup and session creation. Repository fragments retain JDBC for conflict-safe insertion and conditional session consumption with RETURNING in the service transaction. Native modifying queries preserve PostgreSQL wall time and explicit version increments even for unchanged names. Native user locks preserve the tested lock modes. Password changes keep the two-field command, exclusive lock and transactional session revocation. See [API](API.md).

Use the internal immutable session result, consumed-session projection and normalized email constraint target only inside the module. Keep the existing pre-binding bearer check for profile requests. One auth-scoped advice maps typed failure reasons to the existing problem responses. These choices avoid adding security dependencies or altering other controllers.

## P02-02 development sessions

Approved V3 and Boot-managed spring-security-oauth2-jose on the current branch. Use a per-process HS256 key and 15-minute JWTs. Restart invalidates access tokens. Opaque rotation uses a seven-day absolute deadline, hashed storage, HttpOnly SameSite=Strict cookies and mandatory Origin checks. Production signing keys, origins and topology remain deferred.

On 2026-12-23 the owner approved extending the existing loopback HTTP exception to shared dev, superseding the HTTPS-only rule for that profile. See [API](API.md) for exact restrictions. Local HTTP carries credentials without transport encryption and omits Secure on the refresh cookie. Keep development servers private to the machine. Production still requires HTTPS and Supabase still requires verify-full.

## P02-01 registration

Approved Boot-managed spring-security-crypto with BCrypt cost 12, unchanged HTTP security, V2 users, public registration with a 201 safe profile and no session, 422 validation and 409 duplicate email including the account enumeration tradeoff. See [API](API.md).

Approved for development only. Use the existing postgres administrator on planova-dev despite DDL and RLS bypass risks. Restricted roles are deferred to production preparation. See [Phase 8A setup](SharedDatabase.md).


## Frontend foundation review — 2026-12-19

Phase 7.5.9 quality infrastructure is approved. Keep Redux preferences separate from TanStack Query server state. The requested route split defers verification screens while retaining the shared provider tree. Keep mocked regression checks independent of the opt-in live backend test. Frontend foundation merged into develop at 9c91527.

## Phase 8A.12 workflow direction

Both developers use the same [prompt](MasterPrompt.md) and [workflow](AgentWorkflow.md). Independent assignments may proceed in parallel. Dependent work follows integration into develop. Routine implementation within approved scope is autonomous. Explicit approval remains required for publication and consequential actions. The owner accepted the PR #5 reconciliation and confirmed teammate onboarding. Outstanding [phase evidence](TechnicalVerification.md) does not suspend eligible development. Product contracts are unchanged.

## Team workflow v2.5 — 2026-12-19

Adopt [AgentWorkflow](AgentWorkflow.md) for sequential development and explicit publication approvals. Product decisions remain unchanged.

## Decisions to confirm before implementation

The product scope and separate task/subtask design are agreed. Role permissions, archive policy, calendar-day CPM and virtual summary-node semantics, upload limits and severity thresholds remain proposed defaults requiring review.

## Groq LLM integration (approved provider update)

Groq is the selected chat inference provider for AI plan generation, blocker extraction and RAG answer generation. Use Spring AI's OpenAI-compatible chat integration, with base URL `https://api.groq.com/openai/v1` and chat completions path `/chat/completions`. Keep `GROQ_API_KEY` exclusively on the backend; never expose it through Vite variables, frontend requests or logs. Configure `GROQ_CHAT_MODEL` externally. Use approved model openai/gpt-oss-120b for all chat operations; verify availability, strict structured output, context limits and account quotas. Verify the chosen Spring AI version's configuration properties and endpoint composition to avoid duplicating `/v1`.

Use separate prompts for planning, risk extraction and RAG. Require strict JSON schema output for planning and extraction, plus server-side validation and one bounded repair attempt. If unsupported, report blocker rather than silently downgrade. Apply explicit request timeouts, bounded retries for transient failures, rate-limit handling and token limits. Preserve human approval and deterministic Java graph calculations. Never silently substitute another chat provider.

Embeddings are a separate concern: do not assume Groq supplies an embedding endpoint. Use Google Gemini Developer API with gemini-embedding-001, 768 dimensions, RETRIEVAL_DOCUMENT and RETRIEVAL_QUERY task types, cosine similarity. No Ollama. Keep provider adapter independent. Disable any unintended default OpenAI embedding configuration. Use the same embedding model for ingestion and queries, match pgvector dimensions, and re-embed existing chunks if the model changes. Week 1 acceptance requires a real Groq chat request, structured-output validation and a separate embedding/retrieval smoke test. Update `.env.example`, README and deployment configuration accordingly. Live Groq and direct Gemini SDK feasibility checks passed; see TechnicalVerification.md and EmbeddingIntegration.md.


## Approved technical baseline (v2.0 — 2026-12-13)

| Area | Approved selection |
|---|---|
| Backend | Java 21, Spring Boot 4.1.3, Spring AI 2.0.3, Maven wrapper 3.10.2, modular monolith |
| IDE / package | IntelliJ IDEA backend, VS Code + Codex, com.planova.backend, YAML, local port 8080 |
| Chat | Groq, openai/gpt-oss-120b, single model, strict JSON for structured tasks, no automatic fallback |
| Embeddings | Gemini Developer API, gemini-embedding-001, 768 dimensions, cosine, document/query retrieval task types |
| Hosting | Vercel frontend, Render Docker backend, Supabase PostgreSQL/pgvector and private Storage |
| Alternative | OCI Always Free VM if obtained; initially replace backend only |
| Delivery | GitHub, GitHub Actions, local Docker via [profile scripts](SharedDatabase.md) |

These selections are approved; local AI and database feasibility is verified as recorded in TechnicalVerification.md. Deployment and account quotas remain unverified. Week 1 must verify exact artifacts, BOM, API model availability, account quotas and real smoke tests. No silent substitutions or automatic paid billing. Free-tier target is zero cost, not guaranteed. Use synthetic/non-confidential documents with free Gemini; user screenshot confirms free input and $0.15/million paid, not quotas. Other previously proposed product defaults remain subject to review. No application code is delivered in this kit.


## v2.1 — Email invitations
Approved v2.1: emailed project/workspace invites; Gmail SMTP local; HTTPS email API production (provider deferred). Seven-day tokens and provider abstraction retained.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending.
