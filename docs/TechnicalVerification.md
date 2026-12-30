# Technical verification

## P02-07 frontend verification

On feature/p02-07-projects from 3f97885, ran in frontend using npm.cmd run check:contract, npm.cmd run lint, npm.cmd run format:check, npm.cmd test and npm.cmd run build. Final checks passed, including 15 project routes and 147 unit tests across 10 files. The initial build caught browser globals in the Node-typed mobile test. Evaluating the width expression inside the page fixed the type error. Reformatted the API test. Vite warned about the 695.87 kB main chunk. No dependency or schema changes in this frontend step.

- playwright test --config=playwright.google.config.ts --workers=2 --reporter=list --output=test-results/mocked passed 43/43, exit 0. Includes mocked Google popup return, explicit project acceptance, workspace admin offer conflict, manager promotion, stale edits, read-only settings, member restrictions and workspace regressions. Stopped the test Vite process on 5176 after the last assertion to finish Windows teardown.
- playwright test --config=playwright.live.config.ts projects.live.ts workspaces.live.ts --reporter=list --timeout=60000 --output=test-results/live passed 2/2, exit 0. Isolated test backend 18082 and PostgreSQL 5434. Width 375 px. Covered create, invalid dates, edit, manager protection, simulated delivery failure, resend, revoke, archive, search, restore and horizontal overflow. No live email, Google service, shared database or production deployment. The owner subsequently reported successful manual frontend checks without a scenario breakdown. See [UI checks](UI.md).

## P02-07 project backend verification

2026-12-30. The owner reported successful manual backend checks. Individual scenarios and live mail delivery were not separately confirmed.

From the repository root on feature/p02-07-projects based on 3f97885, powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1 exited 0 at all three stages. The lifecycle baseline ran 268 tests, the initial invitation integration ran 275 and the final regression ran 281. Final result 248 passed, zero failures or errors, 33 skipped (opt-in SMTP, provider, Gemini, Groq and pgvector checks disabled). Maven repository metadata warnings did not block verification. Expected constraint failures were exercised by negative tests.

Isolated PostgreSQL on 5434 received V8 and V9. A separate transactional test upgraded a populated V7 fixture. ProjectTest passed 12 cases including duplicate names, implicit admin permissions, archive behavior, isolation, stale versions, shared sender throttling, invitation overlap, rollback, concurrent acceptance and manager removal. MockMvc used a captured mail sender. The broader independent P02-08 security review remains open. No separate fresh empty database rebuild, real delivery, shared migration, browser run or coverage measurement for this slice.

An offline Node check from frontend compared 15 OpenAPI operations to controller annotations and Postman methods and paths, resolved schema references, parsed example request bodies and exercised script guards with synthetic variables. All passed. This was a static and script check, not a Postman run. See [manual checks](API.md).

## P02-06 integration and shared migration

Clean develop at 3f97885 matched feature 475498f after PR #15. From frontend, npm.cmd run check:contract passed. From the repository root, scripts/Migrate-CloudDatabase.ps1 verified a read-only session at V5 with only V6 (1191429727) and V7 (481192585) pending. The approved -Apply run rechecked both scripts and applied two migrations. A fresh read-only run reported V7, seven validated and zero pending. All three runs exited 0. Maven metadata warnings were nonblocking. Packaging skipped tests. The owner reported successful startup. No separate hosted CI result or shared end-to-end mail test is asserted.

## P02-06 invitation frontend

On feature/p02-06-workspace-invitations from a4cfa10, owner reported manual API checks passed. In frontend, npm.cmd run check:contract, npm.cmd run lint, npm.cmd run format:check, npm.cmd run build and npm.cmd test passed after correcting list narrowing and mapping Axios errors without retaining sensitive request data. Vitest 142 passed. Build warns about a 695 kB main chunk. No coverage measurement.

Playwright ran against local Vite servers. The initial playwright test --config=playwright.google.config.ts --reporter=list run failed during profile trace cleanup with missing files while the live suite shared the results directory. Rerun with separate output (playwright test --config=playwright.invite-temp.ts --reporter=list --output=test-results/recheck, temporary Google config reusing 5176) passed 37/37, exit 0. After adding registration to the recipient flow, invitations.spec.ts alone passed 3/3, exit 0. Mocked browser coverage includes Google popup preservation, password sign-in, explicit acceptance, unavailable link and admin controls.

playwright test --config=playwright.invite-temp.ts workspaces.live.ts --reporter=list --timeout=60000 with the temporary live config reusing isolated 18082 passed 1/1, exit 0. At mobile width the admin sent, resent and revoked with the test provider reporting failed delivery. Temporary configs removed. No live mail or shared writes. The owner subsequently reported successful manual frontend testing without a per-scenario breakdown.

## P02-06 invitation backend

On feature/p02-06-workspace-invitations from a4cfa10, ran powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1 at repository root with isolated PostgreSQL 5434. Focused MAVEN_ARGS=-Dtest=WorkspaceTest,WorkspaceInviteMigrationTest passed 12. The initial InvitationTest passed five. The final unfiltered suite exited 0 with 268 tests, 235 passed, 33 opt-in skips, zero errors and zero failures. All ten invitation API tests, one limiter test, four migration tests and eight workspace tests passed. V6 and V7 were tested only on the isolated database.

MockMvc and fake delivery exercised admin boundaries, normalized input, stale requests, failure and resend, delayed delivery, expiry, revocation, archive, account mismatch, registration after invitation, promotion protection, concurrent acceptance, rollback, audit and rate limits. The preview budget is local to a process. No real provider was contacted. Root powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-GoogleEnvironment.ps1 passed with synthetic origin and provider values. Compared the six Spring method/path pairs with the parsed [OpenAPI file](WorkspaceInvitations.openapi.json). No browser or live SMTP tests performed. Frontend files were unchanged during this backend step.

## P02-06 workspace invitation persistence

2026-12-29 on feature/p02-06-workspace-invitations from a4cfa10. From repository root run powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1. Docker was initially unavailable. After docker desktop start --detach, process-local MAVEN_ARGS=-Dtest=WorkspaceInviteMigrationTest passed four tests on isolated PostgreSQL 5434. Full regression with no filter passed 223 of 256 with 33 opt-in skips before service revocation changes. Final MAVEN_ARGS=-Dtest=WorkspaceInviteMigrationTest,WorkspaceTest passed all 12 with no failures, errors or skips. All successful commands exited 0. The tests replay V2 through V6 in rolled-back schemas and check populated V5 upgrades, constraints, rejection paths and permanent revocation through MockMvc including reappointment, stale writes and cross-workspace isolation.

From frontend, npm run check:contract passed the six proposed invitation operations and the existing nine workspace and ten authentication operations. The invitation check verifies contract structure only. No invitation endpoints, delivery or browser flows were exercised.

## P02-05 post-merge verification

PR #14 passed the hosted contract check per owner screenshot. The merged tree at a4cfa10 matched eaa52ea. The separately approved shared V5 migration validated all five migrations. After a transient DNS error, the read-only follow-up confirmed V5 with zero pending. Dev health was UP, Google discovery was enabled and the unauthenticated workspace request returned 401. No new shared inspection was performed for P02-06.

## P02-05 workspace management

After the isolated preview, the owner approved local startup with V5. Start-Backend.ps1 -Profile local applied V4 to V5 on port 5433. Health returned UP through Vite on 5173 and Chromium confirmed Google buttons on login and registration. The owner reported that the manual checklist passed, covering authentication, workspace naming and lifecycle, sole-admin protection, account isolation, concurrent edits and responsive UI. Invitations and actions involving additional existing members were excluded from manual verification. Shared Supabase was unchanged.

From the repository root, the scoped Run-BackendTests.ps1 with process-local MAVEN_ARGS=-Dtest=WorkspaceTest passed the first six tests. After adding archive and roster coverage, powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1 exited 0. Test profile on 5434 applied V5. Of 252 tests, 219 passed, 33 opt-in tests skipped and none failed. Seven workspace tests exercise rollback, name races, concurrent administrator removal, revocation, archive visibility, validation, optimistic locking and creator-scoped conflicts. Additional members are isolated SQL fixtures.

From frontend, npm run check:contract, npm run typecheck, npm run lint, npm run format:check, npm run test:coverage and npm run build exited 0. Contracts cover 9 workspace and 10 authentication operations. All 142 unit tests passed. Coverage thresholds apply only to the existing eight configured files. Vite retained the large entry chunk warning. Corrected a NodeNext DOM type error in the mobile viewport assertion and formatted LoginPage before the final run.

From frontend, .\node_modules\.bin\playwright.cmd test --config=playwright.google.config.ts --project=chromium passed 34 mocked tests including role visibility, promotion and stale rename recovery. npm run test:e2e:live passed three Chromium tests on Vite 5174 and Spring test 18082. The mobile workspace test created an isolated password account and checked creation, last-admin rejection, rename, archive, case-insensitive duplicate rejection and restore. Provider calls disabled. No shared migration or hosted workspace check performed.

## P01-07 authentication contract

From frontend, `npm run check:contract` verified 10 operations and eight schema examples. `npm run typecheck`, `npm run lint`, `npm run format:check`, `npm test` (137 passed) and `npm run build` exited 0. Vite reported the existing chunk-size warning. The initial NodeNext JSON import and schema type errors were corrected before rerunning.

`npm run test:e2e:live` exited 0 with two Chromium passes. Vite 5174 proxied Spring test 18082 and isolated PostgreSQL 5434. A synthetic account exercised registration, a 401 problem, login, refresh, profile read and update, password change, repeat login and logout. Health passed. Google was disabled. Rate-limit feedback is unit tested. The full backend suite was not rerun for this slice. The owner supplied screenshots showing a successful hosted API contract / authentication check on PR #13 and the merge into develop. After git pull --ff-only origin develop, git diff --exit-code d2e7832 HEAD returned 0 at 38b230e. The Git trees matched. The contract check, type check and all 137 unit tests passed again on the merged tree. The owner subsequently supplied a screenshot confirming the develop push check passed for 38b230e.

## P02-GAUTH-R19 post-merge verification

At repository root, `git fetch origin` succeeded. `git rev-list --left-right --count develop...origin/develop` returned 0 0. `git diff --exit-code --stat 9a7004f 61cf704` exited 0 with no changes. PR #9 preserves the tested tree. The application suites below were run before merge.

On clean develop at 61cf704, `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Migrate-CloudDatabase.ps1` exited 0. The session verified read-only access and validated Flyway history at V3. Only `V4__add_external_auth_identities.sql` was pending (checksum -1635010932). This first inspection made no changes.

After separate approval, `.\scripts\Migrate-CloudDatabase.ps1 -Apply` ran on clean synchronized develop at 61cf704. Only the reviewed V4 matched the pending list and checksum. Flyway validated four migrations and exited 0. A fresh read-only inspection exited 0 at V4 with zero pending migrations.

The first `.\scripts\Start-Backend.ps1 -Profile dev` attempt failed because port 8080 was occupied. With process-scoped SERVER_ADDRESS=127.0.0.1 and SERVER_PORT=18080, Spring reported successful startup. GET /api/v1/auth/providers returned HTTP 200. The temporary server was stopped. No live Google sign-in or application test suite was run during this migration. The developer later confirmed that cancelling Google sign-in and attempting Google sign-in with an existing password account email both passed.

## P02-GAUTH-R · 2026-12-26

**Subsequent developer-run live check.** The developer reported successful Google sign-in on localhost and supplied a screenshot of the authenticated profile showing Google as the sign-in method and no password form. The local login page returned HTTP 200 and provider discovery returned google=true. The developer subsequently confirmed all three manual checks passed. Reload preserved the session, logout and sign-in with the same Google account succeeded, and the edited Planova display name survived another logout and sign-in. No database inspection or independent live rerun was performed. The offline evidence below predates these checks.

Base e8121ab, checkpoint 00b0b4c. Only isolated data and synthetic provider settings were used. No user environment values were examined. The template was excluded from the checkpoint and given placeholders in the working tree. A broad staging operation was denied by automatic review. Staging the 64 explicitly reviewed files succeeded.

- From root, powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-GoogleEnvironment.ps1 exited 0. Checked enabled and disabled settings, absent flag, incomplete and duplicate settings, synthetic Groq/Gemini/SMTP/database keys, nested test isolation and restoration. The real dev startup script was not launched.
- Java 21 with process JAVA_HOME and PATH set to the installed JDK. Initial wrapper sandbox failure resolved using approved Maven cache access. From root, powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1 ran on test PostgreSQL 5434. Initial focused Google tests found an empty subject reaching Spring authorized-client construction. Moved that validation earlier. Focused tests with process MAVEN_ARGS=-Dtest=Google*Test,SessionTest#googleDisabledDoesNotCreateLoginOrRedirectTheApi passed 10, then expanded Google*Test passed 11. Final full verify with selector cleared exited 0, 245 total, 212 passed, 33 opt-in integration skips, zero failures or errors.
- MockMvc with the real filter chain exercised redirects, cancellation, browser binding, one-time state, PKCE S256 checked at a loopback token server, signed nonce and claims, invalid code, timeout without retry, cookie issuance, token discard, prior Google subject compatibility and account conflict. V4 constraints, rollback, concurrency, password authentication, refresh rotation and logout remained covered. Browser and backend tests ran separately.
- From frontend, npm.cmd run typecheck, npm.cmd run lint, npm.cmd run format:check, npm.cmd run test:coverage and npm.cmd run build exited 0. Final unit results were 135 passed with full coverage on the eight configured targets only. Existing bundle size warning remains. .\node_modules\.bin\playwright.cmd test --config=playwright.google.config.ts --project=chromium exited 0, initially 28 then 31 passed on localhost:5176, including the 17 standard cases. Port 5174 was already occupied and left alone. The synthetic popup tests cover opener-only rotation, blocked/closed windows and a missing opener. Unit tests cover origin, window and attempt mismatches.
- P01-07, live Google consent, real browser-to-backend sign-in, shared database verification, production deployment and explicit membership acceptance remain open. See [local live procedure](GoogleAuthentication.md).

## P02-GAUTH · 2026-12-25

From the root, Java 21.0.10 with powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1 on isolated test 5434 passed focused authentication (42), IdentityTest (3), compatibility (33) and Google tests (6). Those overlapping runs preceded the final rollback and shared limit cases. Full verify with MAVEN_ARGS cleared exited 0 with 237 total, 204 passed, 33 opt-in skips, zero failures or errors. Shared data and provider calls were excluded.

From frontend, npm.cmd run verify initially found lint issues retaining error causes and a browser test typing error. After corrections, type checking, lint, formatting, 136 unit tests and all 17 standard mocked Chromium cases passed. The combined process stalled during server cleanup on 5174. No combined success exit claimed. npm.cmd run build, npm.cmd run lint and npm.cmd run format:check passed separately. Existing chunk warning remains. Google Playwright initially found 5174 occupied. Moved mocks to 5176. After explicitly mocking refresh on reload, .\node_modules\.bin\playwright.cmd test --config=playwright.google.config.ts --project=chromium passed all four cases, exit 0. No real SDK, browser-to-live-backend authentication, invitation acceptance or production verification.

## P02-04 · 2026-12-25

After approval, used the same Java 21 runner below with MAVEN_ARGS=-Dtest=LoginRateLimiterTest,OriginPolicyTest,SessionTest (32 passed, no skips, exit 0), then cleared MAVEN_ARGS for full verify (226 total, 193 passed, 33 opt-in provider and vector integration skips, zero errors or failures, exit 0). Covered concurrent admission, rolling expiry, bounded capacity, independent peer and account limits, normalized email, 429 response and unchanged session count. No live browser or shared database checks.

### Before policy approval

From repository root with Java 21.0.10 and process-only MAVEN_ARGS=-Dtest=OriginPolicyTest,SessionTest, ran `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1`. Sandbox Docker access denied (exit 1). Authorized isolated reruns on 5434 with providers off passed 25 baseline and 27 expanded tests (both exit 0, no failures, errors or skips). MockMvc covered duplicate Origin and HTTP Origin over HTTPS for login, refresh and logout, continued refresh after rejection and secure host-only cookie issuance, rotation and expiry. No full regression, live UI, shared database or throttling tests in this pass.

## Frontend P02-03 · 2026-12-23

From frontend, `npm.cmd test -- src/api/session.test.ts` passed 7/7 (exit 0). `npm.cmd run verify` passed types, lint, formatting and 130 unit tests before exiting 1 because Vite detected the existing developer server on 5173. Kept that server running. A temporary copy of the Playwright settings added Vite's --bypass-lock on strict port 5174. `playwright.cmd test --config=playwright.profile-check.ts --project=chromium` passed all 17 mocked cases (exit 0). Removed the temporary config. `npm.cmd run build` exited 0 with the existing chunk warning. No test failures, errors or skips on completed runs.

Covered anonymous redirect, stale edit recovery, retry after rejected logout, serialized rotation and logout, cache clearing, rejected writes, password confirmation and mobile password change. No shared requests, live integration or cross-tab verification. P01-07 remains required before live frontend integration.

## P02-02 shared dev loopback HTTP · 2026-12-23

From the repository root, Java 21, `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1` used test on loopback 5434 with live flags off. With process MAVEN_ARGS=-Dtest=OriginPolicyTest, the original policy returned ORIGIN_DENIED on the mocked dev request (exit 1, 6 passed, 1 error). After the change all seven passed (exit 0). With MAVEN_ARGS empty, verify exited 0 with 219 total, 186 passed, 33 external provider skips, zero failures or errors. No Supabase operation or live frontend login. Restart required for existing JVMs.

## Frontend P02-02 · 2026-12-23

The developer reported completing P02-01 manual checks. Environment and individual results were unspecified. From frontend, `npm.cmd test -- src/api/session.test.ts` exited 0 with four passes. Initial `npm.cmd run verify` exited 2 on a DOM reference in the Node test configuration. Used Playwright cookie inspection. The next run exited 1 on error chaining lint. Mapped login failures by status to avoid retaining credential-bearing Axios errors and preserved the original protected read failure.

Final `npm.cmd run verify` exited 0. Typecheck, lint, formatting, 127 unit tests, 14 mocked Chromium tests and build passed with zero failures, errors or skips. Existing terminal color and chunk warnings remain. Session tests cover overlapping 401s, forbidden reads, one replay, rotation loss, invalid responses and concurrent sign-in. Chromium covers login errors, synthetic cookie use and reload recovery. Session files are outside the configured coverage list. No live backend, cross-tab coordination, provider or database verification. Live integration awaits P01-07.

## Frontend P02-01 · 2026-12-23

From `frontend`, final `npm.cmd run verify` exited 0. Typecheck, ESLint, formatting, 123 unit tests, 12 mocked Chromium tests and production build passed. Zero failures, errors or skips. Configured coverage files including registration.ts reached 100% statements, lines, functions and branches. Existing chunk-size and terminal color warnings remain.

Three registration unit tests cover validation, whitespace, Unicode and 201 response shape. Two intercepted Chromium tests cover mobile submission and pending state, separate sign-in, 409, 422, 400 and network errors. No live backend, database or provider calls. P01-07 precedes live integration.

Initial sandboxed verify timed out starting Vite. Elevated verify and a browser retry exited 1 on occupied 5174. Normal process stop failed. After confirming the matching Vite command, PID and start time, stopped only the stalled test process with Force and reran the full suite successfully.

## Owner confirmation · 2026-12-23

The project owner accepted the PR #5 reconciliation, confirmed both repositories were synchronized and confirmed successful teammate onboarding. This closes the reconciliation review and teammate onboarding action. No second checkout or onboarding transcript was independently inspected. The confirmation did not explicitly accept the whole of 8A.12 or define 7.6–7.9.

Local inspection found the seven authentication mappings, two repository interfaces and V1–V3. The frontend router still exposes foundation screens without login or registration. No OpenAPI schema or Springdoc entry was found in the tracked contract files or backend POM. See [API](API.md) for the integration prerequisite.

## PR #5 reconciliation · 2026-12-23

Local checks before documentation edits showed clean develop and origin/develop at 0ad0678314a035abc1c1f3d7c843bf948ae02fd5, single parent 75b0995. Git diff between feature/p02-01-registration (1a72f76) and develop exited 0 with no differences. The developer confirmed squash merge and synchronization on both laptops. The remote-tracking ref was inspected locally.

Developer-reported post-integration checks, retained without rerun

- Shared Supabase applied V2__create_users.sql (Flyway checksum 270607541) and V3__create_refresh_sessions.sql (-2112129189). Current version 3, three validated, zero pending.
- Active profile dev, shared Supabase PostgreSQL 17.12. Two JPA repositories detected. EntityManagerFactory initialized without schema validation errors. Startup took 12.822 seconds. Health UP, graceful shutdown completed, Maven BUILD SUCCESS.

This verifies startup against the migrated schema. Shared authentication flows and product acceptance remain unverified by this check.

## Phase 7.6–7.9 · criteria missing

[Roadmap](Roadmap.md) and [TODO](TODO.md) identify the range without defining each gate. Obtain the approved wording and source for each ID. Compare existing evidence first, verify only gaps and record reviewer, outcome and any resolution per ID. Frontend 7.5, workflow integration and repository synchronization alone cannot establish closure.

| Gate | Approved criterion | Evidence and decision |
|---|---|---|
| 7.6 | Needed | Unmapped, open |
| 7.7 | Needed | Unmapped, open |
| 7.8 | Needed | Unmapped, open |
| 7.9 | Needed | Unmapped, open |

## Developer acceptance and evidence review · 2026-12-22

The developer accepted the BCS-01 through AUTH-REF-08 results below. The 15 saved Surefire summaries reconcile to 212 discovered, 179 passed, 33 intentionally skipped and zero failures or errors. No full rerun was needed. All 41 changed or added Java files matched the final implementation content after line-ending and end-of-file whitespace normalization. The current POM matched the packaged Maven descriptor. The JAR contains ModelMapper 3.2.4 and no Lombok. Migration SHA-256 fingerprints match the preservation baseline. API documentation, Postman collection, runtime resources, scripts and frontend are unchanged against cb3b07e.

The pre-merge review covered 16 modifications, 8 removals and 40 additions.

## BCS-01 through AUTH-REF-08 · 2026-12-22

Branch feature/p02-01-registration, local checkpoint cb3b07e. Process-only JDK 21.0.10 in JAVA_HOME and first on PATH. For each row from the root, set process-only MAVEN_ARGS as shown (empty for default) and run `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1`. This runs wrapper verify, test profile, loopback 5434 with external tests disabled. All rows exited 0 with zero failures and errors. Counts are per run. Full runs skip 4 Groq, 4 Gemini, 14 Gemini-backed pgvector and 11 email cases.

| Task | MAVEN_ARGS | Total | Passed | Skipped |
|---|---|---:|---:|---:|
| BCS-02 original application | -Dtest=RegistrationTest,SessionTest | 22 | 22 | 0 |
| BCS-03 | clean | 207 | 174 | 33 |
| AUTH-REF-01 | -Dtest=RegistrationTest,SessionTest | 22 | 22 | 0 |
| AUTH-REF-02 | clean -Dtest=RegistrationTest,SessionTest | 22 | 22 | 0 |
| AUTH-REF-03 | default | 207 | 174 | 33 |
| AUTH-REF-04 | -Dtest=RegistrationTest,SessionTest,MappingPolicyTest | 24 | 24 | 0 |
| AUTH-REF-05 | -Dtest=SessionTest | 16 | 16 | 0 |
| AUTH-REF-06 | clean | 208 | 175 | 33 |
| AUTH-REF-07 | clean -Dtest=RegistrationTest,SessionTest,MappingPolicyTest | 24 | 24 | 0 |
| AUTH-REF-08 | clean -Dtest=PostmanContractTest,RegistrationTest,SessionTest,MappingPolicyTest | 25 | 25 | 0 |
| AUTH-REF-08 final including additional boundary and rollback cases | clean | 212 | 179 | 33 |

BCS-01 checked links and diff whitespace. BCS-03 source scan found no Lombok usage. From backend, `.\mvnw.cmd dependency:tree '-Dincludes=org.modelmapper:*,org.projectlombok:*,net.bytebuddy:*,org.ow2.asm:*'` exited 0. ModelMapper 3.2.4 compile, Byte Buddy 1.18.17 runtime, matching test agent and ASM 9.11.1 test. No Lombok. Clean packaged artifact contains ModelMapper, V1–V3 and no Lombok, .env or test profile. No additional security starter or formatting plugin.

Final reports include RegistrationTest 8, SessionTest 18, MappingPolicyTest 1, PostmanContractTest 1 and all 95 database safeguards passing. The collection replay exercised all 19 requests and their expected status sequence over actual loopback HTTP using synthetic credentials. No Postman scripts executed. Tests checked strict scalar types, pre-binding 401 vs 400/403 ordering, issued and invalid signed claims, Unicode and byte limits, cookie rejection, duplicate key behavior, ownership isolation, same-name versions, registration and rotation rollback, password rollback and concurrent registration, profile, login, refresh and password changes. Mapping tests checked strict opt-in assignment and Hibernate proxy output. Expected startup guard failures were asserted. Mockito self-attachment and Git line-ending/global-ignore warnings remain.

Flyway validated all three migrations. Source hashes before and after matched the checkpoint. No migration, shared database, external provider, API document, collection, frontend or script changes.

```text
V1__enable_pgvector.sql A183B9E16FC492735DB807B4C73D765C12B07B330987CAA5E65C3ECA71BACC16
V2__create_users.sql 73843C19B8984D35F6E6A77DCD1DBC143DBA4F44FFE216FAB18B5741BE12C8B4
V3__create_refresh_sessions.sql 6DD4AF173EC269A0EE0A545141AF08D5721D1451B88EE01F482FC52F361157AA
```

## Authentication preservation · 2026-12-22

From the repository root, process-local Java 21.0.10, PowerShell -NoProfile -ExecutionPolicy Bypass -File with scripts/Test-Environment.ps1 and scripts/Run-BackendTests.ps1 each exited 0. Isolated test 127.0.0.1:5434 validated V1–V3, schema current. 200 discovered, 167 passed, zero failures or errors, 33 intentional provider skips. Registration 7/7, session 9/9 and database guards 95/95. All 19 Postman requests parsed. Before and after baseline and checkpoint, SHA-256 matched for the 21 approved files and V1. Local checkpoint cb3b07e0d8ce78d39ac14e625fa2fba178c55fdd matched the reviewed 21-path index and left a clean tree. No shared or external calls.

## P02-03 · 2026-12-22

From root on JDK 21.0.10, `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1` exited 0 twice on test PostgreSQL port 5434. First run 199 total, 166 passed. Final run 200 total, 167 passed. Both had 0 failures/errors and 33 intentionally skipped provider cases. Mockito self-attachment warning remains.

RegistrationTest 7/7 and SessionTest 9/9. MockMvc covered signed subjects, two-account isolation, stale edits, logout scope, password verification, concurrent rotation and all-session revocation. Loopback HTTP covered GET me with tokens from login and two rotations. Node parsed 19 Postman requests, bodies and script syntax. No Postman execution, shared DB or external provider calls.

## P02-02 · 2026-12-22

From root with JDK 21.0.10, `powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1` ran twice, exit 0 both times. Test profile on loopback 5434 applied V3 on the first run (194 total, 161 passed). Final run added actual random-port loopback HTTP login and two cookie rotations. 195 total, 162 passed, zero failures or errors, 33 opt-in provider skips on both runs. SessionTest 4/4, RegistrationTest 7/7. Mockito self-attachment warning persists.

MockMvc checked generic login errors, JWT subject, lifetime and different-key rejection, cookie flags, origin and peer rejection, replay, expiry, unchanged deadline and a concurrent 200/401 pair. Eight Postman requests parsed locally. Postman execution, protected routes, production signing and shared migrations remain outside this verification.

## P02-01 · 2026-12-22

From root, powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-Environment.ps1 passed. From backend, .\mvnw.cmd -v confirmed Maven 3.10.2 and Java 21.0.10 UTC with process-local JDK selection.

From root, powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Run-BackendTests.ps1 used profile test and loopback 5434. First run applied V2 and passed six registration cases before a limited console pipeline interrupted verification (exit -1). Removed output limit, added concurrency coverage. Approval review timed out before launch, retry exited 0, BUILD SUCCESS. 191 discovered, 158 passed, 0 failures/errors, 33 external provider skips. Mockito self-attachment warning remains.

RegistrationTest passed 7/7 using MockMvc with real PostgreSQL. Verified safe response, case normalization, cost 12 hash matching, duplicate conflict, 72/73 UTF-8 byte boundary, invalid fields, malformed JSON and concurrent inserts. No shared dev, live delivery, browser or deployed checks.

Use [Development](Development.md) and [Testing](Testing.md) for current commands. Earlier sections below are historical results. Superseded profiles, next steps and live flags must not be replayed.

## Phase 8A.12 · documentation checks on the preparation branch

The preparation session compared the earlier team branch with its integrated tree using `git diff --stat feature/team-handover-v2-5 4d176ee`. No differences. `git fetch origin` confirmed the synchronized baseline 5c8eacb. The review used inline PowerShell checks for relative links, file references, script syntax and parameters, npm scripts, the 20 environment keys in template order, 18 report fields and preservation of 71 existing product checklist entries. The candidate scan checked credential patterns and configured secret values without recording them. `.\scripts\Test-Environment.ps1` and `git diff --check` passed. No application, Docker, cloud or live regression rerun was needed for documentation-only changes.

Manual workflow review covered a held “Continue”, a backend-to-frontend handoff, a missing endpoint, conflicts and publication boundaries. These checks are distinct from real onboarding. PR #4 merged at 75b0995. For any missing result, use an existing report if available. Otherwise, on the relevant clean synchronized develop checkout, start a fresh read-only session using the [common prompt](MasterPrompt.md). Confirm the baseline, open gates, test ports (database 5434, live backend 18082 and Vite 5174), approvals, next bounded action and backend-only versus frontend-only scope. Compare both reports, resolve discrepancies and obtain final review. Prior environment acceptance and synchronization do not cover this exercise.

| Onboarding | Tested develop revision | Reviewer | Outcome | Discrepancies and resolution |
|---|---|---|---|---|
| Teammate | Unreported | Owner confirmation | Successful | Details unreported |
| Other developer | Unreported | Unreported | Separate result missing | Unreported |

The confirmation did not identify a laptop number. Record the available session details, compare the two results and resolve any differences before final 8A.12 acceptance. No repeat of successful teammate onboarding is requested.

## Phase 8A.11 · approved second-laptop acceptance

Developer-supplied evidence, accepted for the second laptop. No application tests were repeated during Agent Kit preparation. PR #3 integrated the shared database at develop `5c8eacb`. Laptop two matched origin/develop with a clean working tree and needed no tracked source changes.

- Java 21.0.13.1, Maven Wrapper 3.10.2, Node 24.16.0 and npm 11.13.0 verified. Existing tools and frontend dependencies reused.
- Private environment upgraded from 13 to 20 variables. Existing local database and provider credentials preserved. Private file remained excluded from Git. Supabase CA configured and secure JDBC verify-full verified.
- Initial cloud inspection encountered EOFException. The identical read-only retry succeeded. Root cause unknown. V1 validated with zero pending migrations. Shared dev and offline local backend health both UP.
- Fresh persistent isolated database provisioned on 5434 with PostgreSQL 17.10 and pgvector 0.8.2. Stop, restart and persistence verified. Existing Docker containers and volumes preserved.
- Temporary frontend execution permissions, process and port issues were resolved. No unresolved second-laptop setup blockers. No cloud migrations or unauthorized live calls.

| Approved results | Laptop one | Laptop two |
|---|---:|---:|
| Backend passed | 184 | 151 |
| Frontend unit passed | 120 | 120 |
| Mocked browser passed | 10 | 10 |
| Isolated live browser passed | 1 | 1 |
| Total passed | 315 | 282 |
| Intentionally skipped | 0 | 33 |
| Failures and errors | 0 | 0 |

Laptop two intentionally excluded Groq, Gemini, Gemini-backed pgvector and SMTP provider tests. Its report supplied outcomes, not per-command exit codes. Do not infer new provider authorization. Saved Supabase Data API state and production least privilege remain unverified. Shared V2 and V3 were subsequently applied after PR #5. Mockito dynamic-agent, Vite chunk-size and Git line-ending warnings remain open. See the separate 8A.12 onboarding record above.

## 2026-12-21 Phase 8A.10 consolidated regression

First laptop, JDK 21.0.10, test database planova_test on loopback 5434. All final commands below exited 0. The earlier verification sections are historical.

| Command | Evidence |
| --- | --- |
| scripts/Test-Environment.ps1 | Parsing, credential isolation and restoration passed |
| scripts/Run-BackendTests.ps1 (backend mvnw.cmd verify) | 184 discovered, 151 passed, 33 live cases skipped, 0 failures and 0 errors |
| mvnw.cmd -o "-Dtest=GroqIntegrationTest,GroqStrictSchemaIntegrationTest" -Dsurefire.skipAfterFailureCount=1 test | 4 passed |
| mvnw.cmd -o "-Dtest=GeminiDirectSdkVerificationTest#liveSemanticRetrieval,GeminiEmbeddingIntegrationTest" -Dsurefire.skipAfterFailureCount=1 test | 4 passed |
| mvnw.cmd -o "-Dtest=PgVectorIntegrationTest" -Dsurefire.skipAfterFailureCount=1 test | 14 passed using temporary test fixtures and real Gemini embeddings |
| mvnw.cmd -o "-Dtest=GmailSmtpIntegrationTest,EmailProviderLiveTest" -Dsurefire.skipAfterFailureCount=1 test | 11 passed, four SMTP submissions to the configured single recipient. Inbox delivery unconfirmed |
| npm.cmd run verify | Typecheck, lint, formatting, 120 unit and 10 mocked browser passes, production build |
| npm.cmd run test:e2e:live | One Chromium pass via 5174 to isolated test backend 18082 |
| java -Duser.timezone=UTC -jar target/planova-backend-0.0.1-SNAPSHOT.jar | Scoped local then dev on 127.0.0.1 port 8080. Invoke-RestMethod http://127.0.0.1:8080/actuator/health returned UP twice. Probe exited 0 after stopping its own processes. Local V1 current. Dev logged zero migration events |
| scripts/Migrate-CloudDatabase.ps1 | Verified read-only transaction state, one migration validated, current V1 and zero pending, consistent with 8A.9 |

The loader provided only each group's test credentials and provider keys. The four runs enabled RUN_GROQ_TESTS, RUN_GEMINI_TESTS, RUN_PGVECTOR_TESTS and RUN_SMTP_TESTS respectively. Preflight checked the exact database, models, dimensions, single recipient and SMTP endpoint. No live cases were repeated. Aggregate 184 unique backend passes with no outstanding skips. All database tests ran locally.

The original inspection pool limit was set after startup. Moving the one-connection cap before startup led to exit 1 after read-only confirmation. The original exception was suppressed, so contention is inferred. Setting zero minimum idle and a maximum of two before first access resolved the failure. Diagnostics now expose only the exception class. The final inspector was rebuilt and rechecked directly. No Apply, cloud migrations or business writes.

Three new unsafe context refreshes checked DataSource URL, Flyway URL and Hibernate DDL. A bean instantiation observer recorded no DataSource or Flyway construction before policy rejection. The static post-processor checks before singleton creation and the lazy pool factory rechecks. This covers application wiring, not arbitrary direct JDBC or administrator access.

Git ls-remote origin refs/heads/develop matched HEAD 4d176ee. Git diff --check, cached diff and V1 and manifest comparisons passed. No new dependency or model. Packaged Flyway core and PostgreSQL support 12.4.0, PostgreSQL JDBC 42.7.14, Google GenAI 1.65.0 and Spring AI OpenAI 2.0.3. Jar inspection found no test profile, private environment file or certificate. Exact-value checks across 73 candidate, report and built frontend files found no password, provider key or configured mail address matches. Private .env ignored. This was a change audit, not a vulnerability scan.

Docker inspect and local read-only psql queries showed the original named volumes, successful V1 and PostgreSQL/vector 17.12/1.0.0 local and 17.10/0.8.2 test. No recreation. Existing Mockito agent, Vite chunk size and Windows line-ending warnings remain. Windows PowerShell and the present jar filename are launch assumptions. Second laptop, dashboard state, production roles and write workflow remain outside this review. No Git publication.

## 2026-12-21 Phase 8A.6-9 acceptance on laptop one

This supersedes the preliminary local results below. Branch feature/shared-cloud-database at 4d176ee, uncommitted. JDK 21.0.10, Maven wrapper, Windows PowerShell. The following final checks exited 0.

- Run-BackendTests.ps1 ran mvnw.cmd verify on 5434. 181 total, 148 passed, 0 failures or errors, 33 live skips (4 Groq, 4 Gemini, 11 SMTP, 14 Gemini-backed pgvector). Mockito dynamic-agent warning remains. Packaging passed.
- PlanovaBackendApplicationTests ran 80 cases. Four Spring property-source transports times 14 settings, 12 direct overrides, one dynamic override, ten cloud setting rejections and one positive context. Used Spring environment and JVM property objects, CLI parser, Boot JSON processor and DynamicPropertySource in process. No separate JVM per combination. DatabasePolicyTest added 12 existing endpoint, profile and TLS cases. The first matrix run had six failures from replacing the test environment. Preserving that environment exposed a masked JSON profile in a focused run (one failure). The guard now rejects conflicting selections across sources.
- In the scoped loader with each configured credential group and profile local then dev, ran java -Duser.timezone=UTC -jar target/planova-backend-0.0.1-SNAPSHOT.jar on loopback 18081. Checked listener ownership before Invoke-RestMethod http://127.0.0.1:18081/actuator/health and stopped each temporary JVM. Both returned UP with normal mail health enabled. Local validated one migration and was current. Dev used verify-full, showed zero migration events and no mail failure. No AI or email delivery tests.
- Migrate-CloudDatabase.ps1 without Apply succeeded before and after startup. PostgreSQL confirmed read-only, one migration validated, current 1, pending 0. No write path invoked. Clean develop and confirmation requirements retained for apply.
- Start-Database.ps1 -Isolated -ProvisionProbe passed twice after correcting empty port interpolation and Docker tmpfs mount inspection. Earlier probes exited 1. New isolated memory-backed database on 15434 verified by TCP readiness and psql identity. Start-TestDatabase.ps1 confirmed the original 5434 database. Docker ps and inspect confirmed no leftover probe and both original named volumes attached.
- From frontend, npm.cmd run test:e2e:live passed one Chromium health test twice via 5174 and test backend 18082. Two earlier runs exited 1 due to duplicate Vite servers in merged Playwright configuration. Fixed by replacing the inherited server list. npm.cmd run verify passed 120 unit and 10 mocked browser tests, typecheck, lint, formatting and build. Existing chunk size warning remains.
- PowerShell parsing and Test-Environment.ps1 passed including inherited credential masking and failure restoration. No password or provider key matches in backend stdout or the scan of 64 candidate and text report files. Git check-ignore confirmed private .env ignored. Git diff --check and V1 diff exited 0.
- First-laptop scope only. Fresh persistent storage on laptop two, dashboard saved state, production roles and authorized migration writes were outside these checks. No API, DTO, authorization, business, product UI or migration changes.

## 2026-12-21 Phase 8A.6-9 local evidence

This supersedes the historical loader commands below. See [setup](SharedDatabase.md). Branch feature/shared-cloud-database, base 4d176ee. Initial sandbox Git ref and Docker access denied. Approved retries succeeded. Git fetch origin develop and rev-list comparison returned 0 ahead and behind. Default Java 24, no standalone mvn or pwsh. Selected JDK 21.0.10 in process. Backend wrapper -v returned 0, Maven 3.10.2 UTC.

- Docker ps and inspect confirmed original containers and named volumes. Start-Database.ps1 and Start-TestDatabase.ps1 returned ready on 5433 and 5434 with current database and role checked by psql. Test server reported PostgreSQL 17.10. No creation or upgrade exercised.
- From backend, .\mvnw.cmd -o verify exited 0 on three runs (101, 113 and 114 total). Final 81 passed, zero failures/errors, 33 intentionally skipped (4 Groq, 4 Gemini, 11 SMTP, 14 Gemini-backed pgvector). Existing test password passed in process memory from Docker, profile test, offline provider placeholders, four RUN flags false. Packaging passed. Mockito self-attachment warning. Guard tests cover exact destinations, conflicting profiles, TLS properties and effective override maps. No exhaustive per-transport launch matrix.
- Local probe from backend used java -Duser.timezone=UTC -jar target/planova-backend-0.0.1-SNAPSHOT.jar with local profile, loopback 18081 and offline fixtures. Initial working directory and non-UTC attempts exited 1. UTC validated V1 with zero pending. Health returned 503 with offline mail (probe exit 1). With MANAGEMENT_HEALTH_MAIL_ENABLED=false, Invoke-RestMethod http://127.0.0.1:18081/actuator/health returned UP, exit 0. Temporary process stopped.
- PowerShell script parsing and Test-Environment.ps1 passed after correcting fixture concatenation and file handle cleanup. Packaged PropertiesLauncher with CloudMigration inspect and intentionally invalid URL exited 1 as required. No Supabase request, migration apply, live AI or SMTP test. Private .env untouched.
- Frontend npm.cmd run verify exited 0 with 120 unit and 10 mocked Chromium passes, build chunk warning above 500 kB. Formatting fixed with Prettier. First browser cleanup stalled, overlapping retry exited 1 on occupied port, targeted Vite cleanup and fresh run passed. Live browser launch, full private script flow, default cloud health, cloud history, second laptop and production remain unverified.


## TEAM-2.5 · Windows laptop · 2026-12-19

Fetched develop contains frontend foundation 9c91527. The 120 unit, 10 mocked browser and one live smoke results below are historical. Coverage covers seven selected files only.

JAVA_HOME selected JDK 24 and PATH resolved Oracle javapath. Both java and javac reported 24.0.2. Selected installed JDK 21.0.10 for this process only. The sandbox wrapper failed with “Cannot index into a null array” and “Cannot start maven from wrapper” (exit 1). Docker config and engine pipe access were denied. Approved access succeeded without installation. Exact wrapper failure cause remains unisolated. Docker Compose v2.39.1-desktop.1, docker version server 28.3.2 and docker compose ps --services --status running showed postgres.

The former local database test recipe was retired. Use the isolated runner in [Testing](Testing.md).

Wrapper 3.10.2 reported Java 21.0.10. Version and incremental compile succeeded (exit 0, classes current). First verification shell exited 1 when redirected Mockito stderr met Stop. Rerun with Continue and filtered console output propagated Maven exit 0. Mockito self-attachment, dynamic agent and JVM class sharing warnings remain. Surefire reported 90 total, 57 passed (10 SMTP unit, 24 Gemini local, 22 Groq loopback, 1 Spring context), zero failures/errors, 33 skipped (11 SMTP, 4 Gemini, 4 Groq, 14 pgvector). No live provider calls, migration validation or backend coverage claim. Offline mode requires cached artifacts. Close this session after verification to discard process overrides.

## Frontend preparation — Phase 7.5.10A–F

Windows, Node 24.14.1, npm 11.11.0 and Vite 8.4.4. The original static imports placed all verification screens in the entry. Vite module inspection showed Radix UI and Floating UI moving mainly to FoundationPage and Zod to ConnectivityPage. React DOM, routing, shared providers and Axios retry helpers remain eager. No test tooling appeared in the production module list. The older 638.06 kB build lacks a matching snapshot for attribution.

| Vite build | Entry and largest JS (gzip) | All JS (gzip) | JS files | Vite duration |
|---|---|---|---|---|
| Before | 723.73 kB (228.65) | 723.74 kB (228.65) | 1 | 689 ms |
| After | 507.22 kB (164.11) | 726.67 kB (233.01) | 7 | 593 ms |

Totals use emitted bytes and approximate sums of Vite gzip figures. Times are individual runs. Home loads about 30% less JS. Separate chunks add modest aggregate overhead. The 500 kB warning remains. Reassess with real product routes and measured load times before splitting shared code further.

`npm run verify` passed type checking, lint, formatting, 120 unit tests, per-file 100% coverage on all seven targets, 10 mocked Chromium tests and build. The separate live test passed through Vite to Spring Boot. Chromium preview on 4179 confirmed route-specific downloads, theme persistence, CSS, fonts and direct navigation without console errors. Health was mocked in preview. npm audit reported zero known vulnerabilities. All three scripts parsed and an isolated synthetic template loaded 13 keys. Service startup was not rerun.

Phases 1–6 completed as feasibility checks, based on developer-reported local runs. This is not production feature completion. Preserve existing backend, migrations, Git history and secrets.

- Java 21.0.10, Spring Boot 4.1.3, Spring AI 2.0.3, Maven wrapper 3.10.2; clean verify and health UP reported. Permanent Windows JAVA_HOME not confirmed. IntelliJ importer configuration may differ from wrapper.
- Root compose.yaml uses pgvector/pgvector:pg17, loopback host port 5433 mapped to container 5432. PostgreSQL 17.12 and vector 1.0.0 reported. V1__enable_pgvector.sql applied; 768-dimensional vector and cosine operator checked. Existing Windows PostgreSQL on 5432 was a suspected conflict. Use DB_USERNAME (not DB_USER), DB_PASSWORD and DB_URL. Keep UTC in .mvn/jvm.config, Spring Boot plugin JVM arguments, Surefire system property, IntelliJ VM options and Hibernate JDBC timezone.
- Groq live text, Java conversion and explicit strict JSON schema passed. Base URL https://api.groq.com/openai/v1, SDK appends /chat/completions. Model openai/gpt-oss-120b explicitly set per request. One strict-schema run reported 253 input, 544 output, 797 total tokens; not a quota or schema-overhead estimate.
- Automatic schema generation failed on numeric format metadata. Use explicit versioned schemas, OpenAiChatModel.ResponseFormat with JSON_SCHEMA, setJsonSchema and setStrict(true), then validate business rules. Do not set a global response format for RAG.
- Mock suite GroqFailureHandlingTest: developer reported 22 tests, zero failures/errors/skips, BUILD SUCCESS. Reference source retained in docs/reference; do not copy over newer tests blindly. Covers ten HTTP errors, success/usage, strict payload, five invalid outputs, four reference retry cases and timeout. Test-only retry and validation helpers are not production services.
- Initialization-level base URL and retries worked; per-prompt overrides did not reliably control client transport. Both spring.ai.openai.chat.max-retries and spring.ai.openai.chat.options.max-retries set to 0 in mock tests; individual effective property not isolated. Both timeout properties set to 2s in mock tests. Production configuration not yet changed. Proposed production timeout 60s, SDK retries disabled, application retries max 2 for 500/502/503/504, no automatic 429 or auth retries, one bounded structured-output repair. Confirm actual production wiring and backoff with tests; no fallback model.

All product TODOs remain unchecked unless separately verified against actual implementation. No production code or account quotas verified by this documentation update.

## Phase 5 — completed 2026-12-16
- Direct Gemini API: four 768-dimensional finite nonzero vectors; related cosine scores 0.76325 and 0.71860 exceeded unrelated 0.49535. First account free-tier access failed; second account worked. Quotas not verified.
- Original Spring AI integration: 10/10 passed after excluding OpenAiEmbeddingAutoConfiguration. Earlier 401 cause not conclusively isolated. Bytecode inspection revealed task-type forwarding omission; original tests did not establish wire-level task types.
- Original pgvector fixture: 14/14 passed; temporary table cleanup returned zero rows.
- Direct SDK verification: 25/25 passed, zero failures/errors/skips. User approved Option A. Permanent migration replaced starter, introduced provider interface and Spring wiring. Developer confirmed all migration regression tests passed: expected 25 direct SDK + 3 Spring integration + 14 pgvector = 42; Groq live and 22 failure tests also passed. Final health response UP with liveness/readiness. Exact post-migration individual reports were not supplied; aggregate success is developer-confirmed.
- See EmbeddingIntegration.md for configuration, retry policy and regression commands. Production RAG, authorization, indexing, overall deadline and quota validation remain pending.
- Phase 6 subsequently completed; next: Phase 7 GitHub/Codex; Phase 8 deployment deferred.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Workspace invitation business logic is implemented. The production HTTPS email API remains pending. Phase 7 GitHub/Codex is next; Phase 8 deployment deferred. Product TODOs remain unchanged.
