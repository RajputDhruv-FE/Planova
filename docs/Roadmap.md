# Planova — Roadmap

Phase 8A.1 through 8A.10 are approved and complete. Phase 8A progress is 10/12 milestones (83.33%). Git integration and second-laptop verification remain pending. See [regression evidence](TechnicalVerification.md).

Week 1 checkpoint (2026-12-19) — Phases 1–6 have prior local evidence. Frontend 7.5 merged at 9c91527. Team workflow v2.5 awaits integration. Individual 7.6–7.9 gates remain unconfirmed. Phase 8 deployment deferred. See [Handoff](Handoff.md).

## Delivery plan and agent handoff

Week 1: repo, API contract, version compatibility, real AI/embedding spike, DB migrations. Weeks 2–3: auth, workspace, project, membership. Week 4: task/subtask CRUD and Kanban. Week 5: graph engine and visualization. Week 6: AI planner and approval. Weeks 7–8: updates, risk simulation/approval, analytics. Week 9: document ingestion and RAG. Week 10: end-to-end integration. Week 11: security, tests, deployment. Week 12: evaluation, documentation and demo. Member 1 leads React and integration; member 2 leads Spring Boot, AI and graph engine; share schema, API contract and tests. Prioritize planner + graph + risk workflow; if behind, simplify dashboard polish and document coverage, not security or correctness.

Deliver source code, Maven wrapper, frontend lockfile, migrations, Compose config, environment template, OpenAPI spec, ER diagram, architecture diagram, test fixtures/results, README, deployment instructions, demo dataset and known limitations. At each milestone report files changed, commands run, actual test results, unresolved blockers and next steps. Do not generate the entire app in one unverified pass. Start with a runnable skeleton and vertical slice, then integrate modules in order. Final demo: create project from brief, approve hierarchical plan, assign children, report delay, show graph impact, approve revision, inspect dashboard and ask a document-grounded question.

| Week | Backend lead | Frontend lead | Exit gate |
|---|---|---|---|
| 1 | Maven, DB, Groq GPT-OSS 120B and Gemini embedding spike | Vite, shell, API types | Clean boot and provider smoke tests |
| 2 | Auth and security | Login/register | Auth integration tests |
| 3 | Workspace/project permissions | Workspace/project screens | Two-user isolation test |
| 4 | Task/subtask services | Kanban and editor | Rollup and assignment tests |
| 5 | DAG and CPM | React Flow graph | 12/15/12 fixture passes |
| 6 | Planner and approval | Editable plan preview | Atomic approval |
| 7 | Updates and extraction | Update history | Failure preserves update |
| 8 | Risk and analytics | Risk review/dashboard | Stale and duplicate approval tests |
| 9 | Ingestion and retrieval | Documents and assistant | Authorized citations |
| 10 | Integration fixes | End-to-end flows | Full demo works |
| 11 | Security and deployment | Accessibility/responsive fixes | Restore and security tests |
| 12 | Evaluation and report | Demo and documentation | Reproducible submission |


## v2 validation gates
Week 1: verify approved versions, Groq strict JSON, Gemini dimensions/task types and account quotas; confirm hosting feasibility early (memory, DB connectivity, authentication topology). Week 9: private storage adapter, metadata and re-embedding tests. Week 11: deploy Vercel/Render/Supabase, test HTTPS, auth, persistence across restart and restore. OCI backend is conditional, not a release dependency.


## v2.1 — Email invitations
Week 1 SMTP spike; weeks 2–3 invitation implementation; week 11 production API selection and delivery gate. Preserve 12-week target.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
