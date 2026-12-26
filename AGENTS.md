# Planova agent instructions

For all backend business work, including Continue, apply [Backend Coding Standards](docs/BackendCodingStandards.md).

Both developers use this entry point. Start each task with the [onboarding checklist](docs/AgentHandover_v2_5.md), [autonomous workflow](docs/AgentWorkflow.md) and [current handoff](docs/Handoff.md). Apply nested instructions where relevant. Finish with the [task report](docs/TaskReportTemplate.md). The current handoff supersedes dated next steps, old import notes and earlier setup recipes.

## Contracts and boundaries

- Read the [PRD](docs/PRD.md), [reference specification](docs/reference/Planova_Development_Specification.md) and [decisions](docs/Decisions.md). Separate approved requirements from proposed defaults. Use actual code for current behavior. Record discrepancies and pause the affected decision instead of guessing. [UI mockups](docs/reference/Planova_UI_Mockups.html) are visual references only.
- Preserve Java 21, the Spring Boot modular monolith, React TypeScript, PostgreSQL with pgvector and the approved versions and models. No Node or Python backend, Ollama or Spring AI Gemini starter. Keep Groq chat separate from the [direct Gemini embedding adapter](docs/EmbeddingIntegration.md). Keep storage portable. No unapproved retries, fallback or paid provisioning.
- Enforce server-side permission checks for every project resource including documents, graph and RAG. Follow [Invitations](docs/Invitations.md) for membership, schema, APIs and delivery. No direct addition. [SMTP](docs/EmailIntegration.md) is for development. Production HTTPS email is deferred.
- Preserve one-level subtasks, independent owner and assignee, summary semantics without double counting, DTOs, transactions, version checks and tested migrations. AI proposes, Java calculates and authorized managers approve consequential changes. No autonomous AI business writes.
- Follow [database safeguards](docs/SharedDatabase.md). Automated database tests use isolated test only. Never rewrite applied migrations. Keep secrets out of frontend, commands, logs, reports and Git. Never inspect private environment contents. Use scoped scripts.
- Preserve temporary foundation routes for review and restrict or remove them before public deployment. Mocked screens and feasibility tests do not establish product acceptance.

Follow the [approval rules](docs/AgentWorkflow.md) even when a task is short. Do not publish, deploy or expand scope on your own.
