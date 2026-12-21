# Planova

Phase 8A.6-9 uses [profile-aware startup](docs/SharedDatabase.md). This supersedes earlier loader instructions. Use test for automated checks. Shared dev access and migration writes require separate authorization.


AI-powered intelligent project management and dependency risk analysis system. Two developers, 12-week college MVP.

The local foundation includes a React and TypeScript frontend and a Java 21 Spring Boot backend. See [Development](docs/Development.md) for the private environment template, PostgreSQL startup and local ports. See [Testing](docs/Testing.md) for browser installation and verification.

From the frontend directory, run `npm ci` on a fresh checkout and `npm run dev` to open the foundation at http://localhost:5173. Use `npm run verify` for local checks. Run `npm run test:e2e:live` separately with a healthy backend.

The home and verification pages are temporary. Remove or restrict them before public deployment. Frontend foundation merged into develop at 9c91527. Start with AGENTS.md and docs/Decisions.md for project constraints.

## v2 update
All four technical decisions approved. Read docs/Decisions.md and docs/Deployment.md before bootstrapping. Groq GPT-OSS 120B and Gemini Embedding 001 are cloud APIs in both environments; no Ollama. Production target Vercel/Render/Supabase, optional OCI backend. No paid resources without approval. See .env.example for configuration.


## v2.1 invitation amendment
Read docs/Invitations.md (from repository root) before implementing membership. It is normative for invitation schema, APIs, security and delivery; no direct member addition. SMTP development only; production HTTPS API deferred.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See docs/EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See docs/EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
