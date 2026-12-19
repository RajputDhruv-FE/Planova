# Planova — Local development

## Frontend workflow

From `frontend`, use the lockfile with `npm ci` on a fresh checkout. The verified Windows environment used Node 24.14.1 and npm 11.11.0. Install the matching browser with `npx --no-install playwright install chromium`. This also initializes a missing Playwright cache. Linux runners may need browser system libraries.

`npm run dev` serves localhost on 5173. Playwright starts its own Vite on localhost port 5174 and refuses port reuse. Run suites sequentially with permission to terminate child processes. Both servers proxy health to localhost port 8080.

Use `npm run typecheck`, `npm run lint` and `npm run format:check` for individual checks. `npm run lint:fix` applies ESLint fixes and `npm run format` writes Prettier changes to maintained frontend files. Review edits before committing.

Run `npm run verify` before review. See [Testing](Testing.md) for unit, coverage, browser and opt-in live commands. Use `npm run build` and `npm run preview` for a local production build and preview.

Open the repository root in VS Code so Codex sees AGENTS.md and docs. Open backend/pom.xml as a Maven project in IntelliJ IDEA; use JDK 21 for project SDK and Maven runner. Both IDEs must use the same Git checkout, not duplicate copies. Assign frontend/backend ownership and coordinate API changes before editing shared files.

## Local startup on Windows

On first setup only, copy the root `.env.example` to a private root `.env`. Never overwrite existing settings. Replace all 13 placeholders. Use DB_URL `jdbc:postgresql://127.0.0.1:5433/planova`, matching Compose credentials, GROQ_CHAT_MODEL `openai/gpt-oss-120b`, EMBEDDING_MODEL `gemini-embedding-001`, EMBEDDING_DIMENSIONS `768` and development SMTP settings per EmailIntegration.md. SMTP_TEST_RECIPIENT is required by the loader even when tests are off.

From the repository root with Docker running and JDK 21 available, use these commands when services are stopped.

```powershell
.\scripts\Start-Database.ps1
# Wait for PostgreSQL readiness before starting Spring Boot.
.\scripts\Start-Backend.ps1
```

Both scripts invoke `.\scripts\Load-Environment.ps1`, which also works independently for the current PowerShell process. It requires unique uppercase NAME=value entries, rejects unknown keys, empty values and YOUR_ placeholders, and accepts blank lines and full-line comments. Unquoted values allow letters, digits and _./:@- only. Single-quoted values cannot contain single quotes or backslashes. Keep opt-in test flags in the process environment outside the file. Use a separate clean terminal for frontend commands so backend credentials are never inherited.

The database script validates Compose, starts services detached and lists them without waiting for readiness. The backend script runs the Maven wrapper in the foreground on 8080. Neither script configures an already running IDE. Use a separate terminal for the frontend. No provider or email smoke test is part of frontend verification.

## Agent loop
Ask Codex to read AGENTS.md, TODO.md, Progress.md and relevant technical docs. Select one checklist ID. Request plan, implementation, tests, then update progress with actual commands/results. Review diff before committing. Use small feature branches and pull requests; do not let two agents modify migrations or API contracts concurrently. If tests cannot run, mark blocked and state why. No blanket completion claims.


## Approved setup
Use JDK 21, Maven wrapper 3.10.2 wrapper, Spring Boot 4.1.3 and Spring AI 2.0.3 (verify availability and compatibility before scaffolding). Open root in VS Code and backend/pom.xml in IntelliJ. Use dev profile, YAML, port 8080; configure environment variables in IntelliJ run configuration (Spring does not automatically load arbitrary .env files). Local Docker Compose runs PostgreSQL with pgvector; no Ollama. The local startup loader requires Groq and Gemini keys even for database startup. See Deployment.md for production. Use compose.yaml consistently.


## v2.1 — Email invitations
For an IDE launch, configure private SMTP settings per EmailIntegration.md. Keep SMTP tests opt-in.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
