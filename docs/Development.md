# Planova — Local development

Use the new Windows setup for both laptops. Keep legacy DB keys local only. See [Phase 8A setup](SharedDatabase.md).


## Frontend workflow

From `frontend`, use the lockfile with `npm ci` on a fresh checkout. The verified Windows environment used Node 24.14.1 and npm 11.11.0. Install the matching browser with `npx --no-install playwright install chromium`. This also initializes a missing Playwright cache. Linux runners may need browser system libraries.

`npm run dev` serves localhost on 5173. Playwright starts its own Vite on localhost port 5174 and refuses port reuse. Run suites sequentially with permission to terminate child processes. Both servers proxy health to localhost port 8080.

Use `npm run typecheck`, `npm run lint` and `npm run format:check` for individual checks. `npm run lint:fix` applies ESLint fixes and `npm run format` writes Prettier changes to maintained frontend files. Review edits before committing.

Run `npm run verify` before review. See [Testing](Testing.md) for unit, coverage, browser and opt-in live commands. Use `npm run build` and `npm run preview` for a local production build and preview.

Open the repository root in VS Code so Codex sees AGENTS.md and docs. Open backend/pom.xml as a Maven project in IntelliJ IDEA; use JDK 21 for project SDK and Maven runner. Both IDEs must use the same Git checkout, not duplicate copies. Assign frontend/backend ownership and coordinate API changes before editing shared files.

## Agent loop
Follow [AgentWorkflow](AgentWorkflow.md) and [Handoff](Handoff.md). Use the repository root discovered by Git. Live AI or email checks require explicit approval.


## Historical setup record

The following import and live regression notes are historical. Do not repeat the import or enable live flags during routine checks. See [TechnicalVerification](TechnicalVerification.md) for guarded local checks.

Use JDK 21, Maven wrapper 3.10.2 wrapper, Spring Boot 4.1.3 and Spring AI 2.0.3 (verify availability and compatibility before scaffolding). Open root in VS Code and backend/pom.xml in IntelliJ. Use dev profile, YAML, port 8080; configure environment variables in IntelliJ run configuration (Spring does not automatically load arbitrary .env files). Local Docker Compose runs PostgreSQL with pgvector; no Ollama. The local startup loader requires Groq and Gemini keys even for database startup. See Deployment.md for production. Use compose.yaml consistently.


## v2.1 — Email invitations
For an IDE launch, configure private SMTP settings per EmailIntegration.md. Keep SMTP tests opt-in.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
