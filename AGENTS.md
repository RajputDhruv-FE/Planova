# Planova — Agent instructions

Phase 8A.6-9 uses [profile-aware startup](docs/SharedDatabase.md). This supersedes earlier loader instructions. Use test for automated checks. Shared dev access and migration writes require separate authorization.


## Permanent team workflow v2.5

Read docs/AgentHandover_v2_5.md, docs/AgentWorkflow.md and docs/Handoff.md before each task. Follow their synchronization and approval rules. Finish with docs/TaskReportTemplate.md. Current handoff supersedes historical next steps.

## Current frontend handover (2026-12-19)
Phase 7.5.9 is approved. Phase 7.5.10A–F has local evidence in docs/TechnicalVerification.md. Frontend foundation merged into develop at 9c91527. Follow docs/Development.md for the profile-aware loader and docs/Testing.md for frontend checks. Preserve temporary routes during foundation review. Remove or restrict them before public deployment.

Read docs/PRD.md, docs/Roadmap.md, docs/TODO.md and docs/Progress.md before implementation. Read relevant architecture, API, database and module contracts before editing. docs/Decisions.md distinguishes approved scope from proposed defaults. The reference specification is the detailed baseline; if documents conflict, stop and record the conflict instead of guessing. UI mockups are visual references only.

Use Java 21 Spring Boot modular monolith, React TypeScript, PostgreSQL/pgvector and Groq chat. No Node backend, Python backend, autonomous writes or new scope. Keep embedding provider separate. One-level subtasks, independent owner/assignee, no double counting. AI proposes; Java calculates; manager approves. Enforce server-side authorization for every project resource, including RAG. No secrets in frontend or logs. Use migrations, DTOs, transactions, graph version checks and tested contracts.

Implement one TODO slice at a time. Inspect existing files first; preserve unrelated changes. Never overwrite user work or run destructive commands without approval. Run relevant tests and report actual results. Update TODO only after verification; update Progress with changed files, commands, failures and next action. Update Decisions and affected contracts when an approved change is made. Ask before scope/data semantics changes. Do not invent dependency versions or model names. Do not mark a mocked UI as implemented.


## v2 approved decisions
Read docs/Decisions.md and docs/Deployment.md. Use approved framework versions and Groq/Gemini model IDs; do not silently substitute if unavailable. No Ollama. Keep embedding and storage adapters portable. Verify exact dependencies and quotas before claiming readiness. OCI is optional; do not provision paid resources. Preserve all prior product contracts. All checklist items remain unimplemented until tested.


## v2.1 invitation amendment
Read docs/Invitations.md (from repository root) before implementing membership. It is normative for invitation schema, APIs, security and delivery; no direct member addition. SMTP development only; production HTTPS API deferred.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See docs/EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See docs/EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
