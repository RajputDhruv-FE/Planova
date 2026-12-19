# Technical verification — updated 2026-12-19

## TEAM-2.5 · Windows laptop · 2026-12-19

Fetched develop contains frontend foundation 9c91527. The 120 unit, 10 mocked browser and one live smoke results below are historical. Coverage covers seven selected files only.

JAVA_HOME selected JDK 24 and PATH resolved Oracle javapath. Both java and javac reported 24.0.2. Selected installed JDK 21.0.10 for this process only. The sandbox wrapper failed with “Cannot index into a null array” and “Cannot start maven from wrapper” (exit 1). Docker config and engine pipe access were denied. Approved access succeeded without installation. Exact wrapper failure cause remains unisolated. Docker Compose v2.39.1-desktop.1, docker version server 28.3.2 and docker compose ps --services --status running showed postgres.

In a separate backend PowerShell session from Git root, set JAVA_HOME to the discovered JDK 21 directory. Check test guards before reuse. Use the existing local development DB only.

```powershell
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
javac -version
Set-Location backend
.\mvnw.cmd -v
.\mvnw.cmd -o compile
$ErrorActionPreference = 'Stop'
. ..\scripts\Load-Environment.ps1
if ($env:DB_URL -notmatch '^jdbc:postgresql://(localhost|127\.0\.0\.1):5433/planova$') { throw 'Local DB guard' }
$env:RUN_GEMINI_TESTS = $env:RUN_GROQ_TESTS = $env:RUN_SMTP_TESTS = $env:RUN_PGVECTOR_TESTS = 'false'
$env:SPRING_FLYWAY_ENABLED = 'false'
$ErrorActionPreference = 'Continue'
.\mvnw.cmd -o verify
$LASTEXITCODE
```

Wrapper 3.10.2 reported Java 21.0.10. Version and incremental compile succeeded (exit 0, classes current). First verification shell exited 1 when redirected Mockito stderr met Stop. Rerun with Continue and filtered console output propagated Maven exit 0. Mockito self-attachment, dynamic agent and JVM class sharing warnings remain. Surefire reported 90 total, 57 passed (10 SMTP unit, 24 Gemini local, 22 Groq loopback, 1 Spring context), zero failures/errors, 33 skipped (11 SMTP, 4 Gemini, 4 Groq, 14 pgvector). No live provider calls, migration validation or backend coverage claim. Offline mode requires cached artifacts. Close this session after verification to discard process overrides.

## Frontend preparation — Phase 7.5.10A–F

Windows, Node 24.14.1, npm 11.11.0 and Vite 8.4.4. The original static imports placed all verification screens in the entry. Vite module inspection showed Radix UI and Floating UI moving mainly to FoundationPage and Zod to ConnectivityPage. React DOM, routing, shared providers and Axios retry helpers remain eager. No test tooling appeared in the production module list. The older 638.06 kB build lacks a matching snapshot for attribution.

| Vite build | Entry and largest JS (gzip) | All JS (gzip) | JS files | Vite duration |
|---|---|---|---|---|
| Before | 723.73 kB (228.65) | 723.74 kB (228.65) | 1 | 689 ms |
| After | 507.22 kB (164.11) | 726.67 kB (233.01) | 7 | 593 ms |

Totals use emitted bytes and approximate sums of Vite gzip figures. Times are individual runs. Home loads about 30% less JS. Separate chunks add modest aggregate overhead. The 500 kB warning remains. Reassess with real product routes and measured load times before splitting shared code further.

`npm run verify` passed type checking, lint, formatting, 120 unit tests, per-file 100% coverage on all seven targets, 10 mocked Chromium tests and build. The separate live test passed through Vite to Spring Boot. Chromium preview on 4179 confirmed route-specific downloads, theme persistence, CSS, fonts and direct navigation without console errors. Health was mocked in preview. npm audit reported zero known vulnerabilities. All three scripts parsed and an isolated synthetic template loaded 13 keys. Service startup was not rerun.

Phases 1–6 completed as feasibility checks, based on developer-reported local runs. This is not production feature completion. Preserve existing backend, migrations, Git history and secrets.

- Java 21.0.10, Spring Boot 4.1.3, Spring AI 2.0.3, Maven wrapper 3.10.2; clean verify and health UP reported. Permanent Windows JAVA_HOME not confirmed. IntelliJ importer configuration may differ from wrapper.
- Root compose.yaml uses pgvector/pgvector:pg17, loopback host port 5433 mapped to container 5432. PostgreSQL 17.12 and vector 1.0.0 reported. V1__enable_pgvector.sql applied; 768-dimensional vector and cosine operator checked. Existing Windows PostgreSQL on 5432 was a suspected conflict. Use DB_USERNAME (not DB_USER), DB_PASSWORD and DB_URL. Keep UTC in .mvn/jvm.config, Spring Boot plugin JVM arguments, Surefire system property, IntelliJ VM options and Hibernate JDBC timezone.
- Groq live text, Java conversion and explicit strict JSON schema passed. Base URL https://api.groq.com/openai/v1, SDK appends /chat/completions. Model openai/gpt-oss-120b explicitly set per request. One strict-schema run reported 253 input, 544 output, 797 total tokens; not a quota or schema-overhead estimate.
- Automatic schema generation failed on numeric format metadata. Use explicit versioned schemas, OpenAiChatModel.ResponseFormat with JSON_SCHEMA, setJsonSchema and setStrict(true), then validate business rules. Do not set a global response format for RAG.
- Mock suite GroqFailureHandlingTest: developer reported 22 tests, zero failures/errors/skips, BUILD SUCCESS. Reference source retained in docs/reference; do not copy over newer tests blindly. Covers ten HTTP errors, success/usage, strict payload, five invalid outputs, four reference retry cases and timeout. Test-only retry and validation helpers are not production services.
- Initialization-level base URL and retries worked; per-prompt overrides did not reliably control client transport. Both spring.ai.openai.chat.max-retries and spring.ai.openai.chat.options.max-retries set to 0 in mock tests; individual effective property not isolated. Both timeout properties set to 2s in mock tests. Production configuration not yet changed. Proposed production timeout 60s, SDK retries disabled, application retries max 2 for 500/502/503/504, no automatic 429 or auth retries, one bounded structured-output repair. Confirm actual production wiring and backoff with tests; no fallback model.

All product TODOs remain unchecked unless separately verified against actual implementation. No production code or account quotas verified by this documentation update.

## Phase 5 — completed 2026-12-16
- Direct Gemini API: four 768-dimensional finite nonzero vectors; related cosine scores 0.76325 and 0.71860 exceeded unrelated 0.49535. First account free-tier access failed; second account worked. Quotas not verified.
- Original Spring AI integration: 10/10 passed after excluding OpenAiEmbeddingAutoConfiguration. Earlier 401 cause not conclusively isolated. Bytecode inspection revealed task-type forwarding omission; original tests did not establish wire-level task types.
- Original pgvector fixture: 14/14 passed; temporary table cleanup returned zero rows.
- Direct SDK verification: 25/25 passed, zero failures/errors/skips. User approved Option A. Permanent migration replaced starter, introduced provider interface and Spring wiring. Developer confirmed all migration regression tests passed: expected 25 direct SDK + 3 Spring integration + 14 pgvector = 42; Groq live and 22 failure tests also passed. Final health response UP with liveness/readiness. Exact post-migration individual reports were not supplied; aggregate success is developer-confirmed.
- See EmbeddingIntegration.md for configuration, retry policy and regression commands. Production RAG, authorization, indexing, overall deadline and quota validation remain pending.
- Phase 6 subsequently completed; next: Phase 7 GitHub/Codex; Phase 8 deployment deferred.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
