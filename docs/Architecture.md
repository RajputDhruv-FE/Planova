# Planova — Architecture

## P02-GAUTH-R · 2026-12-26

[Google authentication](GoogleAuthentication.md) uses Boot-managed Spring Security OAuth2 Client. An order-1 stateless chain handles the two Google navigation routes only. Browser-bound state, nonce and S256 PKCE protect the authorization exchange. A non-persisting authorized-client repository and null security-context repository prevent provider sessions from becoming API credentials. The existing external identity service handles transactional resolution. Only Planova JWTs authenticate protected API requests.


Organize business features under com.planova.backend according to [Backend Coding Standards](BackendCodingStandards.md).

Spring Boot owns all database access. Shared dev uses the Supabase session pooler with verify-full. Local and test use distinct loopback databases. See [Phase 8A setup](SharedDatabase.md).


## Implemented frontend foundation

`main.tsx` mounts one AppProviders tree above RouterProvider. ThemeProvider resolves system preferences and persists the selection locally. The HTML initializer applies it before React renders. Redux Toolkit stores sidebar and task view preferences in memory through typed hooks. TanStack Query owns remote health and simulated verification results. Its shared retry policy uses Axios error helpers, keeping Axios in the entry bundle.

The home page, shared layout, route error boundary and catch-all load immediately. React Router uses React.lazy components for `/foundation`, `/foundation/state` and `/foundation/connectivity`. Suspense surrounds the outlet so navigation and providers remain mounted. All foundation screens are temporary and must be removed or restricted before public deployment.

The Axios client uses same-origin `/api/v1` with a 30-second timeout. The health adapter uses `/actuator/health`, validates with Zod and passes cancellation signals. The UI normalizes errors for display. Vite proxies these paths during development. Public hosting needs separate SPA fallback and API routing. The broader environment inventory below includes future deployment settings. Only the 13 names in the root template belong in the local loader.

## Architecture and stack

Use React + TypeScript + Vite, Tailwind CSS, React Router, TanStack Query, Axios, React Flow, Recharts, dnd-kit and Zod for frontend forms. Backend: Java 21 LTS, Spring Boot, Maven wrapper, Spring MVC, Spring Security, Spring Data JPA/Hibernate, Jakarta Validation, Jackson, Spring AI, PostgreSQL JDBC, Flyway and Springdoc OpenAPI. Use PostgreSQL with pgvector, Groq as the external chat LLM provider and Google Gemini gemini-embedding-001 (768 dimensions, cosine similarity). No Python backend. Use JUnit, Mockito, Testcontainers and Playwright. Approved target versions: Spring Boot 4.1.3, Spring AI 2.0.3, Maven wrapper 3.10.2 wrapper and Java 21. Verify artifact availability, BOM compatibility and real provider requests in Week 1; stop and request approval if incompatible. Do not invent version numbers. Use a provider adapter and a deterministic fake provider for tests; never present fake results as real AI in production.

Architecture: browser -> REST /api/v1 -> security -> controllers -> feature services -> repositories -> PostgreSQL. AI services call Groq through Spring AI’s OpenAI-compatible chat adapter; vector retrieval uses pgvector. Keep API keys server-side. Use a modular monolith, package by feature, with DTOs rather than serializing entities. Graph engine is pure Java, independent of JPA and AI. Use transactional services for mutations, optimistic locking for edits and database constraints for integrity. Do not hold database transactions open during external AI calls.

Repository: /frontend, /backend, /docs, /infra, compose.yaml, .env.example, README.md. Backend packages com.planova.backend.auth, user, workspace, project, task, subtask, dependency, progress, risk, ai.planner, ai.rag, document, analytics, audit, config, security, exception. Each feature owns controllers, services, repositories, entities and DTOs as applicable. Frontend src/app, routes, features, components, api, types, hooks, utils. Use shared API types generated from OpenAPI or maintained against contract tests.

## Security, reliability and configuration

Use HTTPS in deployment, strict CORS allowlist, parameterized queries, DTO validation, escaped text rendering (no unsafe HTML), CSRF protection for cookie endpoints, JWT expiry, least privilege DB user, secrets in environment variables, no committed keys. Limit request bodies, file uploads and AI concurrency; proposed AI timeout 45 seconds, one retry only for transient failures, no automatic retry of approvals. Rate limit per user (proposed 10 AI requests/minute) and login per IP/account with bounded memory for single-instance MVP. Never log prompts, documents, credentials or tokens by default. Log trace IDs, operation status and latency. Use transactional audit for approvals and sensitive mutations. Enforce project membership before any AI call or retrieval. Provide generic errors externally. Back up database and document volume; document restore steps. No production claims without security testing.

Current development settings are the [20 profile-aware keys](SharedDatabase.md). JWT signing, issuer, frontend origin and document storage settings belong to future implementation and deployment contracts. Pin tested dependency and container versions; configure model dimension before first migration, require reindex if embedding model changes. Dev seed only under explicit profile. Production: Vercel frontend, Render Docker backend, Supabase PostgreSQL/pgvector and private object storage; optional OCI VM backend. See docs/Deployment.md (repository root). Health endpoint exposes no sensitive details. README includes prerequisites, setup, migrations, test commands, run commands, model configuration, safe demo setup and troubleshooting. Do not hardcode provider prices or assume free quota.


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
Shared invitation service calls EmailProvider after commit; SMTP local, HTTPS API production. See Invitations.md.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending.
