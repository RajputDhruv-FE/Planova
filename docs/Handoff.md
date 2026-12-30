# Project management planning | PR #15 integrated

Develop at a4cfa10 includes P02-01 through P02-04 and the 11 technically accepted BCS and AUTH-REF tasks. PR #9 adds Google authentication. Shared Supabase was last verified at V5. See [verification](TechnicalVerification.md), [progress](Progress.md) and [implementation choices](Decisions.md). The previous Git and V2/V3 holds are resolved.

The project owner accepted the reconciliation and confirmed successful teammate onboarding. No general review hold remains. Phase 8A stays at 11/12 pending the remaining onboarding evidence and explicit 8A.12 acceptance. The 7.6–7.9 criteria remain unmapped. See [evidence gaps](TechnicalVerification.md). These records do not block independent product work.

## P02-07 project management

Owner approved the [project plan](ProjectPlan.md). Backend on feature/p02-07-projects from 3f97885 includes V8/V9, lifecycle, roster, invitations, workspace cleanup and [project APIs](API.md). Keep P02-06 records with the next implementation commit. Shared development remains V7. The owner reported successful manual backend checks. The React project directory, overview, settings and invitation flow are implemented. See [browser checks](UI.md) and [verification](TechnicalVerification.md). The owner also confirmed the frontend works. Next review the combined diff for a PR targeting develop. Publication, shared migration and live provider checks by the agent remain outside this change.

## P02-06 workspace invitations

PR #15 merged at 3f97885 with the same tree as 475498f. The [six endpoints](WorkspaceInvitations.openapi.json), admin controls and explicit acceptance flow are integrated. The owner reported successful manual API and frontend checks. Shared development reached V7 with zero pending migrations. See [verification](TechnicalVerification.md). The isolated provider simulates failure. Production email remains deferred.

## Next assignments

P02-GAUTH-R18 passed developer-run login, reload, logout, repeat Google sign-in and edited-name preservation checks. See [verification](TechnicalVerification.md). The developer also confirmed live cancellation and account conflict checks passed. This report grants no additional provider or database access.

PR #9 matches the tested feature tree at 9a7004f. The server-side [Google flow](GoogleAuthentication.md) replaces browser credential submission. See [API](API.md) and [verification](TechnicalVerification.md). The controller now exposes GET /api/v1/auth/providers. Login and registration navigate through the scoped OAuth chain. A pending invitation stays in the opener. V4 is required even when Google is off. The test runner uses a mock registration only, never private Google settings. The approved [V4 migration](SharedDatabase.md) completed from clean develop at 61cf704. Membership acceptance remains separate.

PR #7 merged the P02-02 correction and frontend P02-01 through P02-03. Shared dev now accepts the same loopback HTTP origins as local and test. Restart the backend to pick up the change. See [API](API.md) and [verification](TechnicalVerification.md). No shared login was performed during verification.

Use the [common prompt](MasterPrompt.md) with one layer and task per checkout. Start separate branches from synchronized develop. Coordinate overlapping records, API changes and migration versions directly.

- **Backend P02-04** — Apply [backend standards](BackendCodingStandards.md). POST /api/v1/auth/login now rejects attempts over 10 per normalized email or 60 per peer IP in five minutes with 429 LOGIN_RATE_LIMITED and Retry-After. Existing DTOs, sessions and V2/V3 are unchanged. See [API](API.md) for client handling. Keep React out of scope.
- **Frontend P02-01** — PR #7 adds public `/register` and navigation. React Hook Form and Zod validate inputs. The TanStack mutation posts through Axios to `/api/v1/auth/register` without retries. It checks the 201 profile, handles 400/409/422 and connection errors, and clears the form on success without creating a session. Manual checks reported complete.
- **Frontend P02-02** — PR #7 adds `/login`, linked from registration and navigation. Credentialed POST login and refresh use the browser Origin. Redux stores status only. An in-memory bearer and tab-local storage hint support expiry rotation and reload. Refresh calls share one promise within a tab. Failed rotation requires sign-in. Developer reported login working.
- **Frontend P02-03** — Account menu links to protected `/profile` and offers Sign out. TanStack Query loads GET /auth/me. PATCH sends name and version and reloads on conflict. Password confirmation stays local. Session writes queue behind refresh without automatic replay. Successful password change or logout clears the token, timer, tab hint and cached profile. Failed logout offers retry. See [verification](TechnicalVerification.md). Live integration and acceptance pending. Preserve foundation routes.

The merged P02-01–03 [API](API.md) and [collection](Planova-Auth.postman_collection.json) support parallel client development. P01-07 schemas and examples are available in [OpenAPI](Planova.openapi.json). Use [approved transport rules](Decisions.md) for shared dev. Workspace behavior depends on P02-05. Mocked checks cannot establish product acceptance.

For dependent changes, the producer verifies and documents the contract and integrates through authorized review. The receiver fast-forwards develop and checks the merged contract before consuming it. Follow [workflow approvals](AgentWorkflow.md) for publication, shared access, providers and other consequential operations.

## P01-07 authentication contract

PR #13 merged at 38b230e. See [API](API.md) and [verification](TechnicalVerification.md). Hosted PR CI passed. P01-07 required no shared migration. The owner approved the [P02-05 plan](WorkspacePlan.md). Workspace contracts and implementation are ready for review.

## Integrated backend handoff

Public POST /api/v1/auth/register takes name, email and password. See [API](API.md) for validation and 400/409/422 problems. Returns 201 id (string), name, normalized email and version. No automatic login. The future client should handle duplicate and field errors and require separate login. No frontend work performed.

Transactional insert with BCrypt cost 12 and atomic email uniqueness. V2 creates users. Isolated tests cover registration. Shared startup verified schema compatibility. See [verification](TechnicalVerification.md) for MockMvc and regression evidence.

P02-02 adds public POST /api/v1/auth/login with email and password and POST /api/v1/auth/refresh with a single-use cookie. Both require Origin. See [API](API.md) for 200 responses and 400/401/403 errors. Keep access tokens in memory, send credentials, serialize refresh and sign in again after failed rotation. V3 depends on V2. Test with the [Postman collection](Planova-Auth.postman_collection.json).

P02-03 adds bearer-authenticated GET /api/v1/auth/me, PATCH /api/v1/auth/me (name and version) and POST /api/v1/auth/change-password (currentPassword and newPassword). POST /api/v1/auth/logout uses Origin and the refresh cookie. See [API](API.md) for validation and 400/401/403/409/422 responses. Handle stale versions by reloading. Discard access tokens on 204 and sign in again after password change. No new migration, frontend changes or deployment. See [test evidence](TechnicalVerification.md).

P02-04 merged in PR #8. The V4 approval is complete. Further shared operations and live provider tests require separate approval. Keep temporary review routes until deployment preparation.
