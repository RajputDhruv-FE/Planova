# Planova progress

## P02-07 project frontend

Implemented workspace project navigation, searchable active and archived lists, create and edit forms, project overview, manager settings, roster changes and project invitation management. Shared invitation acceptance handles project and workspace destinations. No new dependencies. The owner confirmed manual frontend checks passed. Review and integration remain open.

## P02-07 project backend

Implemented lifecycle, membership, invitation and revocation operations with isolated database verification. See [API](API.md) and [verification](TechnicalVerification.md). The owner confirmed manual backend checks passed. Frontend implementation, browser acceptance and integration remain open.

## P02-07 planning history

[Plan](ProjectPlan.md) approved. Carry these records in the next feature commit.

## P02-06 closeout

Merged PR #15, verified identical trees and applied V6 and V7 on shared development. The subsequent read-only check validated all seven migrations with zero pending. The owner reported the application working after startup. Earlier entries describe checks at each stage.

## P02-06 workspace invitation frontend

Implemented the admin dialog, paged pending invitations and recipient flow after owner approval. Reused the session write queue, added typed response validation and updated the contract checker and browser tests. Owner reported successful manual API checks. The owner also confirmed the frontend works in manual testing.

## P02-06 workspace invitation backend

Implemented six [API operations](WorkspaceInvitations.openapi.json), secure 168-hour links, V7 audit and send limits, bounded preview throttling, after-commit delivery and explicit acceptance. Reused the existing email provider and workspace locks. Updated backend startup to scope APP_FRONTEND_URL and redacted email string representations. [Backend verification](TechnicalVerification.md) passed using fake delivery. No real mail, shared database access, publication or frontend development. Frontend permission was later granted.

## P02-06 workspace invitation persistence

From a4cfa10 on feature/p02-06-workspace-invitations, added V6, PostgreSQL migration tests, transactional issuer revocation, the six-operation draft and static checks. Docker Desktop was stopped on the first test attempt. Starting it allowed isolated tests to run. [Evidence](TechnicalVerification.md) and [approved limits](Decisions.md) are recorded. Issuance and delivery followed in the backend step above. No real email, shared V6 or frontend invitation actions.

## P02-05 workspace management

Implemented the [approved plan](WorkspacePlan.md) on feature/p02-05-workspaces from 38b230e. Added V5, the workspace module and tests, OpenAPI and contract checks, authenticated workspace pages and session-aware query handling. See [verification](TechnicalVerification.md) for fixes and results. Owner confirmed local manual checks passed. Hosted CI passed, PR #14 merged and shared V5 verified. Invitations remain P02-06.

## P01-07 authentication contract

Added the OpenAPI entry point, a contract checker, GitHub workflow, client example tests and an isolated browser round trip. The first Playwright import required a JSON attribute. Corrected that and the schema type, then verified the client and test backend. See [verification](TechnicalVerification.md). Hosted PR CI passed and PR #13 merged at 38b230e. The owner approved the [P02-05 plan](WorkspacePlan.md). Implementation and verification remain pending.

## P02-GAUTH-R · 2026-12-26

**Live follow-up.** Developer confirmed Google sign-in through to the Google-only profile. See [verification](TechnicalVerification.md). The developer also confirmed that reload retained the session, logout and repeat sign-in worked, and the edited Planova name survived another sign-in.

Continued feature/p02-google-identity-foundation from e8121ab. Reviewed 40 modified and 25 untracked files. Local pre-refactor checkpoint 00b0b4c contains 64 named files and excludes the edited template. Normalized the template separately. Added the Boot-managed OAuth2 Client starter, bounded authorization repository, scoped filters, transient client storage, success and failure handlers, conditional PowerShell configuration and credential ignore rules. React now discovers providers, navigates to the backend, restores once at /auth/callback and preserves invitation context using an opener-validated popup. Removed obsolete SDK, challenge endpoints, DTOs and fixtures. Reused identity, session, profile and rate limiting code. V1–V4 unchanged. [Offline tests](TechnicalVerification.md) passed. PR #9 merged at 61cf704 with the same tree as 9a7004f. V4 was applied to shared Supabase and verified with no pending migrations. Dev startup and provider discovery passed. The developer confirmed live cancellation and conflict checks passed.

## P02-GAUTH · 2026-12-25

Local feature/p02-google-identity-foundation from e8121ab includes the credential-free work in one uncommitted checkout. V4 and the auth module add external identities, password compatibility, challenges, verification, shared session issuance, account capabilities and rate limits. React adds optional Google controls, profile handling and invitation continuation. Tests use isolated data and synthetic identities. See [verification](TechnicalVerification.md). No shared migration, real Google requests, commit, push or PR. Review the foundation, server and UI changes separately before integration.

## P02-04 · 2026-12-25

Local feature/p02-04-login-protection from b5c0280. Reconciled PR #7 in TODO, Roadmap and Handoff. Extended SessionTest for Origin rejection and secure cookies. Docker access required elevated execution. All 27 focused checks passed. After policy approval, added LoginRateLimiter, LoginThrottledException and LoginRateLimiterTest, updated SessionController, AuthenticationAdvice, SessionTest, API and Decisions. All 32 focused checks passed. No schema, dependency or frontend changes. Acceptance and merge pending.

## Frontend P02-03 · 2026-12-23

Developer reported login working after the HTTP correction. Continued on `feature/p02-01-frontend-registration` from `1bd84d6`. Added ProfilePage and profile browser tests. Updated session client and tests, shared profile schema, query keys, router, RootLayout and LoginPage. No backend, migration or dependency changes in this slice. See [verification](TechnicalVerification.md). Review pending.

## P02-02 shared dev transport · 2026-12-23

On the existing authentication branch, updated OriginPolicy and added OriginPolicyTest after reproducing the reported 403. See [decision](Decisions.md) and [test results](TechnicalVerification.md). No migration, frontend or database settings changed for this fix.

## Frontend P02-02 · 2026-12-23

The developer reported completing manual registration checks and requested the next task. Continued on `feature/p02-01-frontend-registration` from `1bd84d6` with the uncommitted P02-01 changes intact. Added LoginPage, the session API and Redux status slice, unit and mocked browser tests. Updated main, store, router, RootLayout and the registration success link. No backend or database changes. See [verification](TechnicalVerification.md). P02-03 remains separate.

## Frontend P02-01 · 2026-12-23

Branch `feature/p02-01-frontend-registration` from `1bd84d6`. Added RegisterPage, the registration API client and unit and Playwright tests. Updated the router, RootLayout navigation and Vitest coverage list. No backend, schema or dependency changes. See [verification](TechnicalVerification.md) for browser startup issues and results. Review and live integration after P01-07 remain pending.

## Development readiness · 2026-12-23

The project owner accepted the PR #5 reconciliation and confirmed successful teammate onboarding. Independent authentication work can proceed under the [handoff](Handoff.md). Backend P02-04 and frontend P02-01 are ready for separate assignments. P01-07 schemas and examples precede live frontend integration. No product or release acceptance changed.

## PR #5 reconciliation · 2026-12-23

Squash merge 0ad0678 integrated P02-01 through P02-03, BCS-01–03 and AUTH-REF-01–08 into develop. Both developers synchronized. Shared V2 and V3 applied, Flyway current and dev startup healthy. See [verification](TechnicalVerification.md). Product acceptance remains pending.

Phase 8A remains 11/12. PR #4 integrated the kit at 75b0995. See [verification](TechnicalVerification.md) for the owner confirmation and remaining 8A.12 evidence. The individual 7.6–7.9 criteria still need an approved mapping.

## Developer acceptance and pre-commit review · 2026-12-22

The developer formally accepted all 11 tasks listed below and their implementation exceptions. The [accepted regression](TechnicalVerification.md) recorded 212 discovered, 179 passed, 33 intentional skips and zero failures or errors. This review updated only acceptance records. PR #5 subsequently integrated the reviewed changes. P02-04 and earlier acceptance gates remain open.

## Backend standards and authentication refactoring · 2026-12-22

Started from the approved 21-file local checkpoint cb3b07e on feature/p02-01-registration, parent 75b0995. Steps below describe pre-merge work. See [verification](TechnicalVerification.md) for before/after evidence and [handoff](Handoff.md) for the review boundary.

- **BCS-01** — Permanent standards and Agent Kit entry points. Links and whitespace.
- **BCS-02** — Characterization on original implementation. 22 focused.
- **BCS-03** — ModelMapper allowlist and removal of unused Lombok. 207 total.
- **AUTH-REF-01** — Six public POJOs with strict JSON field checks. 22 focused.
- **AUTH-REF-02** — Service interfaces, constructor injection and shared BCrypt. 22 focused.
- **AUTH-REF-03** — Domain failures and central auth REST advice. 207 total.
- **AUTH-REF-04** — User entity, atomic registration and proxy mapping. 24 focused.
- **AUTH-REF-05** — Conditional profile edit and locked password change. 16 focused.
- **AUTH-REF-06** — Refresh entity, session repository and atomic consumption. 208 total.
- **AUTH-REF-07** — Verified subject, Origin policy, cookie and token components. 24 focused.
- **AUTH-REF-08** — Loopback collection replay and final equivalence review. Final suite.

Reorganized the eight original auth files under auth subpackages, added config beans and removed unused Lombok in backend/pom.xml. Extended RegistrationTest and SessionTest, added MappingPolicyTest and PostmanContractTest. Linked BackendCodingStandards.md from AGENTS, README, onboarding, MasterPrompt, workflow, architecture, development, testing and decisions. No migration, frontend, shared environment or provider change. P02-04 remains pending.

## P02-03 · 2026-12-22

Continued feature/p02-01-registration from 75b0995. Added ProfileController and ProfileService. Updated SessionController and SessionService for cookie logout and user locking during session issuance. Extended SessionTest, Postman, API, Database, TODO, verification and handoff. Two backend builds passed. Review P02-03 before P02-04. No new dependencies, migrations or frontend work.

## P02-02 · 2026-12-22

Continued the approved local authentication branch from 75b0995. Added Boot-managed JOSE, AccessTokens, SessionController, SessionService, V3 and SessionTest. Extracted AuthHttp from RegistrationController. Updated Postman, API, Database, Decisions, tracking and handoff. Verified single-use rotation under contention and added a real loopback cookie-jar test. Review before P02-03. No frontend, shared migration or publication.

## P02-01 · 2026-12-22

Explicit module assignment after Agent Kit integration. Synced develop at 75b0995 and created feature/p02-01-registration. Added Boot-managed spring-security-crypto in backend/pom.xml, RegistrationController, RegistrationService, V2__create_users.sql and RegistrationTest. Updated API, Database, Decisions, TODO, TechnicalVerification and Handoff. No frontend or shared DB changes. First regression output pipeline stopped early after six registration passes. See TechnicalVerification for rerun status. Review registration before publication. P02-02 needs a refresh design decision.

## Foundation history · 2026-12-21

Phase 8A.11 approved and complete. **11/12 milestones (91.67%).** PR #3 squash-merged into develop at 5c8eacb. Both development environments accepted. Laptop two verified persistent test provisioning and restart, 282 passes and 33 intentional provider skips. See [reported evidence](TechnicalVerification.md) for transient issues and limits.

8A.12 was prepared on `feature/phase-8a-12-agent-kit`. Documentation only. Updated the entry points, onboarding, workflow, report, handbook, setup and tracking records. Added [common prompt](MasterPrompt.md) and [change record](ChangeLog_v2_6.md). Backend, frontend, API, database and product acceptance unchanged. Git fetch and v2.5 comparison, PowerShell documentation checks, Test-Environment.ps1 and git diff --check passed (exit 0). Review found stale import, live provider, Compose and port guidance. Corrected those instructions and clarified priority wording. Runtime regression was outside this documentation-only change. PR #4 subsequently merged the kit. See [handoff](Handoff.md).

## Historical session log

Earlier status and next steps below describe their own dates.

2026-12-21 Phase 8A.10. Reviewed 29 modified and 11 new files. Added three refresh-order tests in PlanovaBackendApplicationTests. Fixed inspection pool initialization and sanitized diagnostics in CloudMigration. Updated Testing, TechnicalVerification, Roadmap, TODO, Progress and Handoff. All 184 distinct backend cases passed across offline and authorized live runs. Frontend 120 unit, 10 mocked browser and 1 live browser passed. First inspection failed with one connection, two passed. See [commands and limitations](TechnicalVerification.md). Developer approved 8A.10. Phase 8A progress is 10/12 (83.33%). Updated Roadmap, TODO, Handoff and Progress for integration. Git ls-remote confirmed develop at 4d176ee. Review the explicit git add list, staged diff and credential audit before authorizing a commit. Phase 8A.11 has not started.

2026-12-21 acceptance. Fixed Docker port interpolation, fresh probe and TCP readiness in Start-Database, inherited credential handling in Load-Environment and Test-Environment, duplicate Playwright live servers, masked profile conflicts in DatabasePolicy and read-only enforcement in CloudMigration. Expanded PlanovaBackendApplicationTests. See [commands and failures](TechnicalVerification.md). First-laptop acceptance passed. Git publication pending.

2026-12-21. Implemented profiles, DatabasePolicy, CloudMigration, test activation and guard tests, PowerShell scripts, environment template, ignore exception, Vite and Playwright isolation and setup docs. See TechnicalVerification.md for commands, failures and remaining acceptance. No Git publication. See [Phase 8A setup](SharedDatabase.md).


Status: local technical foundation phases 1–6 verified by developer-reported tests; product implementation remains pending.

Technical foundation: 6/8 phases (75%, equally weighted); not product completion.

## Historical milestone
Week 1 — Frontend 7.5 merged. See [current handoff](Handoff.md) before using older entries.

## 2026-12-19 — TEAM-2.5 on feature/team-handover-v2-5

- Added AgentWorkflow, AgentHandover_v2_5, TaskReportTemplate, ChangeLog_v2_5 and Handoff in docs. Updated AGENTS.md, README.md and docs/{Decisions,Development,Progress,Roadmap,TODO,TechnicalVerification}.md.
- git fetch origin develop, git rev-list --left-right --count develop...origin/develop (0/0), git merge --ff-only origin/develop and git switch -c feature/team-handover-v2-5 succeeded. Git warned that the sandbox could not access the global ignore file. Repository ignore rules cover .env. Tracked source directories, backend/mvnw.cmd and frontend/package-lock.json verify P01-01 and P01-03 only.
- Java default mismatch, sandbox wrapper and Docker failures and PowerShell stderr handling resolved for this run. See TechnicalVerification for commands and counts. No frontend changes or rerun. Next review and authorize publication, then verify the other laptop after merge.

## 2026-12-19 — Frontend preparation on feature/frontend-foundation

- Updated router.tsx, RootLayout.tsx and e2e/foundation.spec.ts for lazy routes and paused-clock synchronization. Aligned .env.example with the loader. Updated both READMEs, AGENTS and the Architecture, Decisions, Development, Progress, Roadmap, TechnicalVerification and Testing documents.
- Fast Refresh lint rejected lazy component declarations beside the router export. Inline route Component fields resolved it. The paused browser clock stalled Suspense, so the query test now advances until the state page appears and still checks pending status. Registry access required a permitted npm audit rerun.
- npm ls --all and npm audit passed. npm run verify passed 120 unit and 10 mocked tests plus build. npm run test:e2e:live passed 1/1. See TechnicalVerification for preview evidence and the outstanding 507.22 kB entry warning.
- Review candidate files manually before staging or opening a PR into develop. No product checklist changes.

## 2026-12-19 — Frontend quality checks on feature/frontend-foundation

- Updated frontend package scripts, Vitest, ESLint and Node TypeScript configuration. Added Prettier settings and ignores, Playwright default and live configurations and three e2e files. Formatted source, index.html and tsconfig.json. Updated Development, Testing and this log. Product checklist unchanged.
- Verified installed versions with npm ls --depth=0. Playwright inventory initially failed on missing .links. npx --no-install playwright install chromium succeeded. The sandbox left Vite running after the mocked run, blocking the first live launch. Closed only the verified test Vite process and reran with Windows process permissions.
- npm run format and npm test succeeded. npm run test:e2e:live passed 1/1 through Vite. npm run verify passed typecheck, lint, format check, 120/120 tests across five files, 100% per metric for each of seven selected files, 10/10 mocked Chromium tests and build. Vite warned about a 723.73 kB minified JS chunk. No threshold change.
- Review the untracked frontend and bundle warning in 7.5.10. Full product acceptance, Agent Kit v2.5 and PR remain pending.

## Session log template
- Date / developer / branch:
- Checklist IDs and scope:
- Backend / frontend / database / API / integration / test / acceptance / Git status:
- Files changed:
- Commands and actual results:
- Decisions and contract changes:
- Blockers / untested behavior:
- Next action:


## 2026-12-13 — Documentation v2.0
Four technical decisions approved and consolidated. No code, builds, API calls or deployments performed. Next: user review, then Week 1 compatibility and provider smoke tests.


## v2.1 — Email invitations
v2.1 documentation updated; no implementation or live verification completed.


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified; next is Phase 7 GitHub/Codex (see v2.4 handover).

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Workspace invitation business logic is implemented. The production HTTPS email API remains pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
