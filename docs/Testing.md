# Planova — Testing

Phase 8A.10 adds three context refresh tests with an instantiation observer on DataSource and Flyway. The offline suite keeps all provider flags off. The separate [live verification record](TechnicalVerification.md) documents one authorized run. Do not replay it automatically. Verify the single recipient and endpoints privately before any newly authorized run. Count distinct cases across runs because a filtered Surefire run can overwrite earlier class reports.

The [verification record](TechnicalVerification.md) covers 56 transport cases, dynamic test overrides and ten cloud setting checks. Run scripts/Test-Environment.ps1 and scripts/Run-BackendTests.ps1 from the root and npm run verify followed by npm run test:e2e:live from frontend. Keep browser runs sequential.

Use Run-BackendTests.ps1. Playwright live launches test on 18082. The pgvector suite calls real Gemini and stays opt-in. See [Phase 8A setup](SharedDatabase.md).


## Frontend foundation checks

For production preview, build first and run `npm run preview -- --host 127.0.0.1 --port 4179 --strictPort`. Check direct navigation to home, all three verification URLs and an unknown URL. Inspect requests for each route chunk, CSS and fonts. Confirm theme persistence on reload and check the console. The local preview check intercepted health with an UP response. The separate live test covers real development proxy traffic. Neither verifies deployed routing.

Run from `frontend` after the setup in [Development](Development.md).

- `npm test` runs Vitest once. `npm run test:watch` watches for edits. Both use Node and discover tests under `src`.
- `npm run test:coverage` cleans and regenerates V8 text, HTML, JSON summary and LCOV reports in `coverage/`. Each of the following files must individually reach 100% statements, branches, functions and lines. Paths are relative to `src/`.
  - `api/client.ts`, `api/errors.ts`, `api/health.ts`
  - `app/queryClient.ts`, `app/queryKeys.ts`, `app/store.ts`
  - `features/preferences/preferencesSlice.ts`
- `npm run test:e2e` runs Chromium against the temporary foundation pages in fresh contexts. `npm run test:e2e:ui` opens the interactive runner. The default suite selects `e2e/*.spec.ts` and intercepts health requests. Spring Boot is optional for this suite. Tests cover routing, theme resolution, Redux preferences, query state, retry counts and refresh recovery.
- `npm run test:e2e:live` selects only `e2e/*.live.ts`. Leave ports 18082 and 5174 free for the isolated servers. The smoke test requires HTTP 200 and UP through the Vite proxy at `/actuator/health` and verifies the rendered result.
- `npm run verify` runs typecheck, lint, format check, unit tests with coverage once, mocked Chromium tests and the production build. Live testing is separate.

Playwright runs one worker with no local retries and one retry in CI. Each run replaces the HTML report in `playwright-report/` and stores failure screenshots, traces and videos under `test-results/`. Keep these local. Foundation coverage excludes UI components. Chromium checks on temporary routes leave full product acceptance and mobile testing pending.

## Testing and acceptance criteria

Unit: hierarchy rollup, typed IDs, DAG cycle detection, topological sort, CPM/slack, parallel children, cross-level edges, date boundaries, risk severity, no double counting, DTO validation. Integration with real PostgreSQL/pgvector: migrations, FK/check/unique constraints, transaction rollback, concurrent graph edits, stale approvals, idempotency, membership removal, authorization for every endpoint, refresh rotation, document filtering and deletion. Mock AI: valid plan, malformed JSON, hallucinated keys, cycle, missing delay, repeated blocker, timeout, prompt injection in document, fabricated citation, empty retrieval. Use real provider smoke test separately with explicit credentials and bounded cost. E2E Playwright: register two users, invite, create project, assign task/subtask, member updates status, generate/edit/approve plan, visualize graph, submit blocker, simulate and approve, verify analytics, upload document and ask question, reject cross-project access, logout. Test mobile-width usability and keyboard navigation. Do not use only mocked frontend data for final acceptance.

Acceptance: users cannot access unauthorized workspace/project IDs; task owner and child assignee independent; parent progress correct; no circular graph; schedule fixture yields 12/15/12 days; AI draft never creates tasks before approval; approval atomic and repeat-safe; risk extraction stores evidence and uncertain delay requires clarification; RAG answers cite authorized source or abstain; dashboard matches executable records; AI outage does not break manual CRUD; clean checkout can run with documented commands. Proposed evaluation: compare manual vs Planova planning time, risk analysis time and document lookup time using same sample projects; report actual measurements and limitations, not invented savings.

## Security, reliability and configuration

Use HTTPS in deployment, strict CORS allowlist, parameterized queries, DTO validation, escaped text rendering (no unsafe HTML), CSRF protection for cookie endpoints, JWT expiry, least privilege DB user, secrets in environment variables, no committed keys. Limit request bodies, file uploads and AI concurrency; proposed AI timeout 45 seconds, one retry only for transient failures, no automatic retry of approvals. Rate limit per user (proposed 10 AI requests/minute) and login per IP/account with bounded memory for single-instance MVP. Never log prompts, documents, credentials or tokens by default. Log trace IDs, operation status and latency. Use transactional audit for approvals and sensitive mutations. Enforce project membership before any AI call or retrieval. Provide generic errors externally. Back up database and document volume; document restore steps. No production claims without security testing.

Environment keys: DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SIGNING_KEY (strong random secret or keypair), JWT_ISSUER, FRONTEND_ORIGIN, AI_PROVIDER=groq, GROQ_API_KEY, GROQ_BASE_URL=https://api.groq.com/openai/v1, GROQ_CHAT_MODEL, EMBEDDING_PROVIDER=gemini, GEMINI_API_KEY, EMBEDDING_MODEL=gemini-embedding-001, EMBEDDING_DIMENSIONS=768, DOCUMENT_STORAGE_DIR, SPRING_PROFILES_ACTIVE. Provide .env.example placeholders. Configure local Postgres+pgvector via Docker Compose; use Flyway to create extension with appropriate privileges. Pin tested dependency and container versions; configure model dimension before first migration, require reindex if embedding model changes. Dev seed only under explicit profile. Production: Vercel frontend, Render Docker backend, Supabase PostgreSQL/pgvector and private object storage; optional OCI VM backend. See docs/Deployment.md (repository root). Health endpoint exposes no sensitive details. README includes prerequisites, setup, migrations, test commands, run commands, model configuration, demo credentials and troubleshooting. Do not hardcode provider prices or assume free quota.


## v2 integration checks
Opt-in live Groq strict-schema test and Gemini document/query embedding test (768 finite values, relevant fixture ranks above unrelated text). Mock 429, timeout, invalid credentials and malformed output; verify manual workflows remain usable. Test no cross-project retrieval, mixed embedding version rejection, staged migration rollback, private storage authorization and persistence across restart. Verify production cookie refresh, CORS/CSRF, HTTPS, JVM memory and database restore. CI uses fakes and no production secrets.


## v2.1 — Email invitations
Invitation security, delivery failure and real SMTP/API smoke tests required; see Invitations.md.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
