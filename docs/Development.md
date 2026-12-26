# Planova — Local development

Open the repository root in VS Code so Codex sees AGENTS.md and docs. Open backend/pom.xml as a Maven project in IntelliJ IDEA; use JDK 21 for project SDK and Maven runner. Both IDEs must use the same Git checkout, not duplicate copies. Assign frontend/backend ownership and coordinate API changes before editing shared files.

## Bootstrap (not yet implemented)
1. Initialize Git; create frontend with Vite React TypeScript and backend with Spring Initializr/Maven Java 21. Verify compatible Spring Boot/Spring AI BOM before pinning. Commit wrappers and lockfiles.
2. Create compose.yaml with PostgreSQL and pgvector, persistent volume, local-only port; configure DB credentials. Create Flyway migrations and use ddl-auto=validate.
3. Configure IntelliJ Spring Boot run configuration with environment variables from the template (IDE does not automatically load root .env). Keep secrets out of shared run configurations. Backend proposed port 8080; frontend 5173. Configure Vite proxy or explicit CORS consistently.
4. Run backend from IntelliJ or `cd backend; .\mvnw.cmd spring-boot:run` on Windows. Run tests with `.\mvnw.cmd verify`. In frontend run `npm ci` after lockfile exists, then `npm run dev`; configure lint, typecheck, test and build scripts. Use `docker compose up -d` after compose exists.
5. Run real provider smoke tests only with explicit credentials; normal tests use deterministic fake AI. Never commit .env, keys or private documents.

## Agent loop
Ask Codex to read AGENTS.md, TODO.md, Progress.md and relevant technical docs. Select one checklist ID. Request plan, implementation, tests, then update progress with actual commands/results. Review diff before committing. Use small feature branches and pull requests; do not let two agents modify migrations or API contracts concurrently. If tests cannot run, mark blocked and state why. No blanket completion claims.


## Approved setup
Use JDK 21, Maven wrapper 3.10.2 wrapper, Spring Boot 4.1.3 and Spring AI 2.0.3 (verify availability and compatibility before scaffolding). Open root in VS Code and backend/pom.xml in IntelliJ. Use dev profile, YAML, port 8080; configure environment variables in IntelliJ run configuration (Spring does not automatically load arbitrary .env files). Local Docker Compose runs PostgreSQL with pgvector; no Ollama. Groq and Gemini keys are required only for opt-in live tests and AI features. See Deployment.md for production. Use compose.yaml consistently.


## v2.1 — Email invitations
Add spring-boot-starter-mail; configure .env.example values in IntelliJ. Run opt-in SMTP smoke test per Invitations.md.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Invitation business logic and production HTTPS email API remain pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
