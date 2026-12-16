# Planova

AI-powered intelligent project management and dependency risk analysis system. Two developers, 12-week college MVP.

This kit contains planning documentation, not application code. Extract into the intended repository root. Open that root in VS Code and open backend/pom.xml in IntelliJ once initialized. Start with AGENTS.md, docs/PRD.md, docs/Roadmap.md, docs/TODO.md and docs/Development.md. See docs/Decisions.md for approved decisions and remaining validation gates.

Target repository: frontend/, backend/, docs/, infra/, compose.yaml, .env.example, AGENTS.md, README.md. Existing detailed specification and UI mockups are in docs/reference/. Do not assume setup commands work before Week 1 creates the application. Copy environment template to a private local configuration and fill values; never commit secrets.

First Codex prompt: Read AGENTS.md and the foundation checklist. Inspect the repository, propose the Week 1 bootstrap, identify unresolved decisions, then implement only the first agreed checklist slice and report tests.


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
