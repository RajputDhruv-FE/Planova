# Planova — Implementation Checklist

## Foundation status

Phase 8A progress is **11/12 (91.67%)**. Keep infrastructure acceptance separate from the product checklist. Use [ ] pending, [-] in progress, [x] verified, [~] blocked. P0 is required MVP work and P1 is polish after core acceptance.

- [x] Frontend 7.5 integrated at 9c91527 and TEAM-2.5 integrated at 4d176ee
- [ ] Obtain approved criteria for 7.6, 7.7, 7.8 and 7.9 and record evidence and acceptance separately in [verification](TechnicalVerification.md). Production deployment deferred.
- [x] 8A.1–8A.10 approved, shared foundation merged at 5c8eacb
- [x] 8A.11 Second-laptop environment and persistent test database verified and approved
- [-] 8A.12 Agent Kit merged in PR #4. Owner confirmed teammate onboarding. Complete the remaining laptop record, reconcile results and obtain phase acceptance.

## Active slice tracking

Use one row per active ID. Record tests and acceptance independently. Keep the same ID in [Progress](Progress.md) and [Handoff](Handoff.md). A mock or one completed layer cannot close a module. Reconcile earlier evidence against each product criterion before selecting pending work.

| ID | Backend | Frontend | Database | API | Integration | Tests | Acceptance | Git |
|---|---|---|---|---|---|---|---|---|
| P02-07 | Implemented | Implemented | V8/V9 isolated | 13 new and 2 shared | MockMvc and isolated Chromium | 248 backend passed, 33 skipped. 147 frontend unit, 43 mocked and 2 isolated browser passed | Owner reports API and UI passed | feature/p02-07-projects |
| P02-06 | Implemented | Implemented | V6/V7 shared and isolated | Six operations | MockMvc and fake mail | 235 backend passed, 33 skipped. 142 unit and 37 browser passed | Owner reports API and UI passed | Merged #15 at 3f97885 |
| P02-05 | Implemented | Implemented | V5 shared, local and test | 9 operations | Isolated Chromium | 7 backend, 5 API unit, 3 mocked and 1 live workspace tests | Manual and hosted checks passed | Merged #14 at a4cfa10 |
| P01-07 | MVC routes and DTOs checked | Examples tested | Test only | Auth OpenAPI 3.1 | Chromium round trip | 137 unit and 2 browser passed | Hosted PR check passed | Merged #13 at 38b230e |
| 8A.11 | Verified | Verified | Verified | N/A | Verified | 282 passed, 33 skipped | Approved | Baseline 5c8eacb |
| 8A.12 | N/A | N/A | N/A | N/A | Teammate onboarding confirmed by owner | Documentation checks | Phase acceptance pending | Merged 75b0995 |
| P02-01 | Verified | Registration implemented | V2 test + shared dev | Verified | MockMvc + PostgreSQL, isolated browser verified | 8 backend tests and client contract tests | Pending | Backend merged #5, frontend merged #7 |
| P02-02 | Verified | Login and session handling implemented | V3 test + shared dev | Verified | MockMvc, loopback HTTP and PostgreSQL, isolated browser verified | See TechnicalVerification | Pending | Backend merged #5, frontend merged #7 |
| P02-03 | Verified | Profile and account controls implemented | Reuses V2/V3 | Verified | MockMvc, loopback profile and PostgreSQL, isolated browser verified | See TechnicalVerification | Pending | Backend merged #5, frontend merged #7 |
| P02-04 | Login limits and cookie checks verified | Deferred | Isolated V2/V3 | 429 verified | MockMvc | 32 focused passes | Merged | PR #8 |
| P02-GAUTH-R | Code flow verified offline | 135 unit, 31 mocked browser | V4 unchanged | Redirect and discovery contracts | Developer confirmed login, reload, logout, repeat login and name preservation | 212 backend passes | Pending | Local after 00b0b4c |
| BCS-01 | Standards verified | N/A | N/A | N/A | Agent Kit | Links and whitespace | Accepted | Merged #5 at 0ad0678 |
| BCS-02 | Verified | N/A | Test | Contract | Isolated | 22 focused | Accepted | Merged #5 at 0ad0678 |
| BCS-03 | Verified | N/A | Test | Unchanged | Isolated | 207 total | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-01 | Verified | N/A | Test | Verified | Isolated | 22 focused | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-02 | Verified | N/A | Test | Verified | Isolated | 22 focused | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-03 | Verified | N/A | Test | Verified | Isolated | 207 total | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-04 | Verified | N/A | V2 | Verified | Isolated | 24 focused | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-05 | Verified | N/A | V2/V3 | Verified | Isolated | 16 focused | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-06 | Verified | N/A | V2/V3 | Verified | Isolated | 208 total | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-07 | Verified | N/A | Test | Verified | Isolated | 24 focused | Accepted | Merged #5 at 0ad0678 |
| AUTH-REF-08 | Verified | N/A | V1–V3 | Verified | Isolated | 212 total | Accepted | Merged #5 at 0ad0678 |

## 1. Foundation (P0)
- [x] P01-01 Initialize Git repository and frontend/backend directories
- [ ] P01-02 Verify and pin approved Java 21 / Spring Boot 4.1.3 / Spring AI 2.0.3 / Maven wrapper 3.10.2
- [x] P01-03 Create Maven wrapper and frontend lockfile
- [ ] P01-04 Configure PostgreSQL/pgvector and Flyway
- [ ] P01-05 Verify Groq GPT-OSS 120B strict JSON and Gemini 768-dimensional retrieval; check account quotas
- [ ] P01-06 Configure environment placeholders and secret exclusions
- [x] P01-07 Authentication OpenAPI and CI checks verified locally and on PR #13.

## 2. Identity and workspace (P0)

P02-01–03 checkmarks cover the merged backend only. Product acceptance is pending. See [handoff](Handoff.md) for the parallel assignments and integration dependencies.

- [-] Frontend P02-01 registration implemented, isolated browser verified, acceptance pending
- [-] Frontend P02-02 login and session handling, isolated browser verified, acceptance pending
- [-] Frontend P02-03 account controls implemented, isolated browser verified, acceptance pending (auth scope of P08-04 and P08-05)
- [-] P01-07 password flow passed in Chromium. P02-04 cooldown covered by unit tests. Live throttle response remains unverified.

### Backend
- [x] P02-02 loopback HTTP correction for shared dev. Merged #7. P02-04 remains separate.
- [x] P02-01 Register with BCrypt password hashing
- [x] P02-02 Login JWT and refresh rotation
- [x] P02-03 Logout and profile/password changes
- [x] P02-04 Backend login throttling, HTTP 429 and cookie endpoint protection verified and merged in PR #8.
- [x] P02-G01–G04 Contracts, V4, identity mapping and nullable password compatibility (local)
- [x] P02-GAUTH-R01–R11 Local checkpoint, startup configuration, scoped OAuth chain, transactional sign-in, state, PKCE, nonce and session protections verified offline.
- [x] P02-GAUTH-R12–R17 Provider discovery, callback, invitation continuation, regression and contract updates verified offline.
- [-] P02-GAUTH-R18–R19 PR #9 merged. Shared V4 and dev startup verified. Developer confirmed all three manual Google session and profile checks after live login. Live cancellation and conflict checks passed. Final acceptance remains open. Membership acceptance remains separate.
- [x] P02-05 Workspace lifecycle and membership roles merged in PR #14. Shared V5 verified.
- [x] P02-06 Workspace invitation backend verified with fake delivery. Owner reports manual API and frontend checks passed. Merged #15. Shared V7 verified. See [invitations](Invitations.md).
- [-] P02-07 Project CRUD/archive and invitation-based project membership. [Plan](ProjectPlan.md) approved. Backend implemented. Owner reports manual backend checks passed. Owner confirmed frontend checks. Review and integration pending.
- [ ] P02-08 Test cross-project isolation and last-admin/manager protection

## 3. Work items (P0)
- [ ] P03-01 Task CRUD with nullable owner
- [ ] P03-02 Separate one-level subtask CRUD with nullable assignee
- [ ] P03-03 Validate active project membership on assignment
- [ ] P03-04 Derive parent status progress and dates
- [ ] P03-05 Handle conversion and archival rules
- [ ] P03-06 Kanban and task/subtask detail editor
- [ ] P03-07 Test no double counting

## 4. Graph (P0)
- [ ] P04-01 Typed dependency endpoints and DB checks
- [ ] P04-02 Expanded virtual summary nodes
- [ ] P04-03 Kahn topological sort and cycle rejection
- [ ] P04-04 CPM forward/backward pass and slack
- [ ] P04-05 BFS downstream impact and simulation
- [ ] P04-06 Graph locking and version checks
- [ ] P04-07 React Flow graph and critical highlighting
- [ ] P04-08 Verify 12/15/12 and parallel child fixtures

## 5. Planner (P0)
- [ ] P05-01 Groq structured draft generation
- [ ] P05-02 Validate keys enums durations and cycles
- [ ] P05-03 Editable preview and assumptions
- [ ] P05-04 Atomic idempotent approval for empty projects
- [ ] P05-05 Reject stale proposals and malformed output

## 6. Updates and risks (P0)
- [ ] P06-01 Persist progress before AI call
- [ ] P06-02 Extract blocker evidence and delay
- [ ] P06-03 Clarification and retry workflow
- [ ] P06-04 Manual risk creation
- [ ] P06-05 Compare baseline and simulated schedule
- [ ] P06-06 Review approve reject resolve
- [ ] P06-07 Prevent stale and repeated delay application
- [ ] P06-08 Audit schedule changes

## 7. Documents and assistant (P0)
- [ ] P07-01 Validate PDF/TXT upload and limits
- [ ] P07-02 Private storage and authorized download
- [ ] P07-03 Extract chunk embed and store with project scope
- [ ] P07-04 Retry failed ingestion and delete chunks/files
- [ ] P07-05 Retrieve authorized evidence only
- [ ] P07-06 Ground answers and validate citations
- [ ] P07-07 Handle prompt injection and insufficient evidence

## 8. Analytics and UI (P0)
- [ ] P08-01 Compute executable counts and completion
- [ ] P08-02 Compute overdue workload critical items and variance
- [ ] P08-03 Build charts and accessible equivalents
- [ ] P08-04 Implement all routes and responsive themes
- [ ] P08-05 Loading empty error and confirmation states

## 9. Release (P0)
- [ ] P09-01 Run unit and PostgreSQL integration tests
- [ ] P09-02 Run Playwright full workflow and mobile checks
- [ ] P09-03 Test provider failure and security boundaries
- [ ] P09-04 Document backup and restore and verify restore
- [ ] P09-05 Prepare demo dataset and measured evaluation
- [ ] P09-06 Document limitations and final setup

## P1 polish
- [ ] Refine chart and graph presentation after core tests pass.
- [ ] Measure query performance before adding indexes beyond baseline.

Completion requires code, tests, integration and Progress.md evidence.


## v2 additional acceptance tasks (P0)
- [ ] P01-08 Verify Gemini free quota and Groq quota; record actual smoke results without secrets.
- [ ] P01-09 Verify production hosting eligibility, JVM memory and database connectivity.
- [ ] P07-08 Implement embedding adapter, model metadata and staged re-embedding migration.
- [ ] P07-09 Implement local/private Supabase storage adapters and restart-safe ingestion.
- [ ] P09-07 Build Docker image and GitHub Actions CI; deploy Vercel/Render/Supabase.
- [ ] P09-08 Test production HTTPS, cookie/CORS topology, private files and restart persistence.
- [ ] P09-09 Verify provider budgets and document free-tier privacy limitations.

## Conditional (only if OCI VM obtained)
- [ ] OCI-01 Validate free eligibility, architecture, firewall, TLS and Docker image; deploy backend only and run smoke tests.


## v2.1 — Email invitations
- [ ] P01-EMAIL Verify Gmail account eligibility, connectivity and controlled delivery
- [ ] P02-EMAIL Implement invitation schema, endpoints, SMTP adapter, templates and UI; test security and failure cases
- [ ] P09-EMAIL Select production HTTPS API, implement adapter and verify deployed delivery


## v2.2 technical verification amendment
Read docs/TechnicalVerification.md from repository root for verified local setup, Groq integration findings and pending production work. It supersedes older setup assumptions; do not mark product implementation complete based on feasibility tests.

## v2.3 update — 2026-12-16
Direct Gemini SDK migration approved and locally verified. See EmbeddingIntegration.md and TechnicalVerification.md for authoritative embedding configuration and evidence. Preserve existing backend source; do not reinstall the Spring AI Gemini starter. Product checklist remains unchanged; Phase 6 Gmail SMTP is now locally verified.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Workspace invitation business logic is implemented. The production HTTPS email API remains pending.
