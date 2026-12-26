# Planova — Deployment

## P02-GAUTH-R · 2026-12-26

The [OAuth implementation](GoogleAuthentication.md) currently allows only the approved localhost callback. Vercel and Render on unrelated domains do not reliably support Strict refresh cookies. Prefer a same-origin HTTPS proxy for API, OAuth start and callback. Production requires explicit fixed URLs, Secure cookies, approved Origin and trusted forwarding settings, and browser validation of CSRF, CORS and popup behavior. Do not relax cookie policy without approval.


Shared dev has administrator access. Production requires restricted roles and an independent deployment review. Data API saved state remains unconfirmed. See [Phase 8A setup](SharedDatabase.md).


## Approved topology
Vercel serves React/Vite; Render runs a single Dockerized Spring Boot backend; Supabase hosts PostgreSQL with pgvector and private document storage. Groq and Gemini are external APIs. GitHub Actions runs CI. Development uses the profiles and Docker scripts in [SharedDatabase](SharedDatabase.md). Local file storage is the development target. Use IntelliJ for backend and VS Code for frontend. No AI inference server. Target zero cost; verify current limits, eligibility, sleep, storage and billing before provisioning. Never enable paid resources without approval.

## Deployment sequence
1. Create Supabase project, enable pgvector with appropriate privileges, configure TLS JDBC connection (verify IPv4/pooler compatibility and migration permissions), run Flyway and use least-privilege runtime credentials. Create private bucket; backend alone holds storage credentials. Test backup/restore.
2. Build multi-stage Java 21 Docker image, non-root runtime, configurable PORT (default 8080), minimal health endpoint, bounded JVM heap and connection pool. Render filesystem is not durable; store documents in Supabase. Configure secrets via platform environment, not image or Git. Test memory and restart recovery.
3. Deploy Vite build to Vercel with SPA fallback. Keep all Google client configuration on the backend. Prefer same-origin /api proxy for refresh cookies; validate forwarding and Set-Cookie behavior. If separate origins are used, explicitly validate CORS credentials, Secure/SameSite cookies, CSRF and browser third-party-cookie restrictions before release. Never use wildcard credentialed CORS.
4. GitHub Actions runs Maven verify and frontend lint/test/build; no live provider secrets in ordinary CI. Deploy only after passing checks. Record deployment URLs, versions, rollback steps and smoke results. Keep dev and prod credentials separate.
5. Smoke test login/refresh/logout, workspace isolation, graph, planner, document upload/retrieval and persistence after restart. Verify quota and free-tier privacy notices. Warm up sleeping backend before demo.

## Storage abstraction
Use local filesystem adapter in dev and private Supabase Storage adapter in production. Store provider and opaque key in DB; authorize every download in Spring Boot. Never expose service credentials or public bucket URLs. Clean up orphan files on failed operations; retry cleanup. Preserve original bytes and extracted chunks. Use bounded ingestion and recover interrupted PROCESSING jobs after restart.

## Conditional Oracle Cloud alternative
Only if user obtains eligible Always Free VM. Initially replace Render backend only; keep Vercel and Supabase. Verify free eligibility, capacity, idle reclamation, CPU architecture (ARM64 or AMD64), disk and network limits. Build compatible Docker image, run non-root container, restrict SSH and firewall, expose HTTPS via Nginx or equivalent reverse proxy, keep application port private, configure restart policy and secret file permissions. Update frontend API/proxy target and allowed origins; run same smoke tests. Do not self-host DB/storage unless separately approved. No paid provisioning. OCI setup is not a core release dependency.

## Open validation
Actual hosting quotas, memory, TLS/connectivity, cookie topology, provider availability and deployment costs are unverified. Exact platform configuration and commands must be validated during implementation; this is a deployment plan, not a tested runbook.


## v2.1 — Email invitations
Production HTTPS email API required; select provider before release. Render free blocks SMTP; no automatic fallback. See Invitations.md.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending.
