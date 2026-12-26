# Planova — Testing

## P02-GAUTH-R · 2026-12-26

From the root run .\scripts\Test-GoogleEnvironment.ps1 with synthetic settings, then .\scripts\Run-BackendTests.ps1 using Java 21 and isolated PostgreSQL 5434. The test profile excludes real registration. GoogleAuthenticationTest drives Spring filters against a loopback mock token endpoint and JWKS with synthetic keys. Do not supply provider credentials. From frontend run npm.cmd run typecheck, npm.cmd run lint, npm.cmd run format:check, npm.cmd run test:coverage, npm.cmd run build and .\node_modules\.bin\playwright.cmd test --config=playwright.google.config.ts --project=chromium. The latter includes standard and OAuth mocked cases on localhost:5176. [Live instructions](GoogleAuthentication.md) require separate authorization.


Before backend refactoring, characterize API responses, authorization, rollback and race behavior. Recheck them against isolated PostgreSQL following [Backend Coding Standards](BackendCodingStandards.md).

## Authentication equivalence checks

OriginPolicyTest uses mock requests and mock profile names without loading shared dev. Run it through the isolated backend runner. SessionTest covers cookie rotation and transport behavior with the test database.

Use the scoped backend runner below with Java 21. To focus locally set process-only MAVEN_ARGS to `-Dtest=RegistrationTest,SessionTest,MappingPolicyTest,PostmanContractTest` in a disposable backend shell. Clear the selector before full regression. RegistrationTest and SessionTest check strict fields, identity, errors, races and rollback against real test PostgreSQL. MappingPolicyTest checks explicit fields. PostmanContractTest reads [the collection](Planova-Auth.postman_collection.json) from this checkout and replays its request data with a random synthetic user and a loopback HTTP client. It does not execute JavaScript or access the configured server. Keep the collection and its expected outcomes synchronized. Check the Postman client separately when scripts change.

## Backend and integration checks

Use [the handbook](Development.md) for setup. At the root run `.\scripts\Test-Environment.ps1` for parser checks and `.\scripts\Run-BackendTests.ps1` for Maven verify against the isolated test database. Inspect relevant test selectors first. For focused Maven tests use the same scoped test environment, explicit test profile and disabled provider flags as the runner. Never repoint a test at shared dev or local development. Preserve the three startup-order checks.

Run `npm.cmd run verify` then `npm.cmd run test:e2e:live` from frontend for relevant integration work. The latter owns ports 5174 and 18082 and uses the test database on 5434. No external AI or delivery calls are needed for it.

Provider runs require separate authorization. Verify exact models, endpoints, budget and single approved test mailbox before enabling only the requested suite. The pgvector suite uses real Gemini embeddings. Do not replay [historical verification](TechnicalVerification.md) automatically. Count distinct cases because targeted Surefire reports can overwrite class results.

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

Current development settings are the [20 profile-aware keys](SharedDatabase.md). JWT signing, issuer, frontend origin and document storage settings belong to future implementation and deployment contracts. Pin tested dependency and container versions; configure model dimension before first migration, require reindex if embedding model changes. Dev seed only under explicit profile. Production: Vercel frontend, Render Docker backend, Supabase PostgreSQL/pgvector and private object storage; optional OCI VM backend. See docs/Deployment.md (repository root). Health endpoint exposes no sensitive details. README includes prerequisites, setup, migrations, test commands, run commands, model configuration, safe demo setup and troubleshooting. Do not hardcode provider prices or assume free quota.


## v2 integration checks
Opt-in live Groq strict-schema test and Gemini document/query embedding test (768 finite values, relevant fixture ranks above unrelated text). Mock 429, timeout, invalid credentials and malformed output; verify manual workflows remain usable. Test no cross-project retrieval, mixed embedding version rejection, staged migration rollback, private storage authorization and persistence across restart. Verify production cookie refresh, CORS/CSRF, HTTPS, JVM memory and database restore. CI uses fakes and no production secrets.


## v2.1 — Email invitations
Invitation security, delivery failure and real SMTP/API smoke tests required; see Invitations.md.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending.
