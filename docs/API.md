# Planova — API

## P02-07 Project backend

See [project OpenAPI](Projects.openapi.json), [Postman requests](Projects.postman_collection.json) and the [approved plan](ProjectPlan.md). The 13 new operations and two shared link operations use /api/v1. Project roles are MANAGER and MEMBER. A null role with canManage=true means the workspace admin has no explicit project membership. Check both archived and workspaceArchived before enabling changes. Lists use zero-based page, size 1-100 (default 20), archived=false and literal case-insensitive name search. PATCH validates supplied fields against retained dates. Null description clears it. Role changes, archive and removal use project version. Reload details after a 204. Invitation changes use their own version.

Workspace links keep their response shape. Project preview adds projectName and project acceptance adds projectId. A 409 WORKSPACE_ADMIN_INVITATION_PENDING means resolve the separate admin offer first. If a pending MEMBER link becomes redundant, acceptance revokes it in the same transaction. Never infer membership from a preview.

### Manual backend checks

Start the isolated service with scripts/Run-BackendTests.ps1 -Serve and use the collection one request at a time. Set a private environment with baseUrl http://127.0.0.1:18082/api/v1, adminAccess (bare JWT) and workspaceId from an active workspace administered by that user. Use synthetic data. Create a project, search, edit, archive and restore. The collection records projectId and projectVersion. Change a version to exercise 409, then read the project again. Use a second account to verify 404 before joining. Set recipientEmail to test invitation issuance. The isolated provider returns FAILED intentionally. List pending rows and verify resend and revoke using the current invitationVersion.

For an authorized real delivery check only, use localhost:8080 with the local profile, credentials issued there and a controlled recipient. The URL alone cannot distinguish local from shared dev. Set allowEmail to SEND ONE before each send or resend. Use the latest fragment value in linkToken, preview, then accept with guestAccess. Verify replay fails, reload project details, and set userId to the accepted member for role and removal tests. Never export the environment.

## P02-06 workspace invitations

[Six backend operations](WorkspaceInvitations.openapi.json) cover creation, pending list, resend, revoke, public preview and authenticated acceptance. Use bearer authentication except for preview. Never send a token in a URL to the API. See [workflow and authorization](Invitations.md).

| Method under /api/v1 | Request and result |
|---|---|
| POST /workspaces/{w}/invites | Admin supplies email and ADMIN or MEMBER. 201 returns a pending invitation with delivery status and version. |
| GET /workspaces/{w}/invites | Admin receives unexpired pending invitations in descending ID order. Page starts at 0, size defaults to 20 with maximum 100. |
| POST /workspaces/{w}/invites/{id}/resend | Send the invitation version in JSON. 200 returns a rotated invitation and a fresh expiry. |
| DELETE /workspaces/{w}/invites/{id}?version=... | Use the latest invitation version. 204 on revoke. |
| POST /invites/preview | JSON token. 200 returns workspaceName, role and expiresAt. Does not consume the invitation. |
| POST /invites/accept | JSON token plus the matching user's bearer token. 200 returns workspaceId. Refresh workspace queries after acceptance. |

Creation and resend commit before contacting the provider. FAILED leaves a pending invitation for manual resend. SENT indicates provider acceptance. PENDING can mean delivery was interrupted or superseded. Refresh the list before a subsequent change. No automatic retries. Use the invitation version for resend and revoke, not the parent version.

Expect 400 for malformed requests, 401 for missing authentication, 403 for non-admin workspace members, generic 404 INVITATION_UNAVAILABLE for inaccessible or inactive links including wrong accounts, 409 INVITATION_CONFLICT or STALE_INVITATION, 422 VALIDATION_FAILED and 429 INVITATION_RATE_LIMITED with Retry-After seconds. No recipient details in public responses.

## P02-05 workspaces

The [workspace OpenAPI contract](Workspace.openapi.json) references the existing Planova problem schema. All nine operations require a bearer token and use string IDs. Never send the creator ID or caller permissions. The server derives them from the verified session and membership. Lists return items, page, size and total. The default page is 0, size 20, maximum 100.

| Endpoint under /api/v1 | Result |
|---|---|
| GET /workspaces | Active memberships by descending workspace ID. Use archived=true for archived spaces administered by the caller. |
| POST /workspaces | Send name. Returns 201 with the new workspace and ADMIN role. |
| GET /workspaces/{w} | Returns name, id, createdBy, version, archived and caller role. |
| PATCH /workspaces/{w} | Send name and version. Returns the updated workspace. |
| POST /workspaces/{w}/archive or /restore | Send version. Returns the updated workspace. |
| GET /workspaces/{w}/members | Returns member userId, name and role by ascending user ID. |
| PATCH /workspaces/{w}/members/{u} | Send ADMIN or MEMBER as role and the workspace version. Returns 204. |
| DELETE /workspaces/{w}/members/{u}?version=... | Remove existing membership with the workspace version. Returns 204. |

Only admins can mutate existing workspaces. Archived workspaces allow admin reads and restore only. Refresh workspace details after 204. A 409 can indicate WORKSPACE_NAME_EXISTS, STALE_WORKSPACE, LAST_WORKSPACE_ADMIN or WORKSPACE_STATE_CONFLICT. Reload before another edit. Nonmembers receive 404 and disallowed member writes receive 403. New joins require the future invitation flow.

## P01-07 authentication contract

The [OpenAPI 3.1 entry point](Planova.openapi.json) covers the seven implemented password and session operations and references [Google navigation and discovery](GoogleAuth.openapi.json) via relative path items. Keep both JSON files together. Schema examples use synthetic values. Workspace invitations and projects remain planned.

From frontend run `npm run check:contract` to compare literal Spring mappings and DTO getters, validate references and examples and check required session protections. This targeted check does not validate every OpenAPI rule. Run `npm run test:e2e:live` separately against the isolated test profile. The GitHub workflow runs offline contract checks, type checking and unit tests without database or provider credentials.

## P02-GAUTH-R · 2026-12-26

The [OAuth navigation contract](GoogleAuthentication.md) uses [OpenAPI](GoogleAuth.openapi.json). Use [Postman](GoogleAuth.postman_collection.json) for safe discovery only. The browser follows redirects. No API accepts a Google token from React.

| Method and path | Behavior |
|---|---|
| GET /api/v1/auth/providers | Public, no-store, 200 with only the boolean google. Disabled configuration returns false. |
| GET /oauth2/authorization/google | Enabled only. Optional popup parameter is 32 lowercase hexadecimal characters. Sets a Lax browser binding and redirects to Google with 302. Other parameters are rejected. |
| GET /login/oauth2/code/google | Google callback with state and either code or error. Validates and consumes the transaction. On success sets the standard refresh cookie. Redirects with 303 to the fixed frontend completion route. |
| POST /api/v1/auth/refresh | Existing Origin and cookie checks. The completion page or the original invitation tab restores once. |

Completion outcomes are success, cancelled, expired, authentication_failed, account_conflict, profile_incomplete, rate_limited and provider_unavailable. Rate-limited navigation carries Retry-After. No caller-supplied destination, provider error text or credentials enter the completion URL.

GET and PATCH /auth/me add hasPassword (boolean) and authProviders (array of PASSWORD or GOOGLE). POST /auth/register retains its four-field response. POST /auth/change-password rejects a Google-only account with 422 PASSWORD_AUTH_UNAVAILABLE. No provider subject is exposed.

## REST API contract

Base /api/v1. JSON camelCase, ISO dates, IDs serialized as strings to avoid JS integer precision loss, pagination page=0,size=20 max100, stable sort. Success 200/201/204; errors application/problem+json with status, title, detail, code, fieldErrors, traceId. 400 malformed, 401 unauthenticated, 403 forbidden, 404 inaccessible/not found, 409 conflict/cycle/stale, 413 upload limit, 422 invalid semantic input, 429 rate limit, 503 provider unavailable. All update requests include version for optimistic locking; graph mutations include graphVersion. Never trust project ID in body over route. Define OpenAPI schemas and generate examples before frontend integration.

Auth: POST /auth/register {name,email,password}; POST /auth/login {email,password}; POST /auth/refresh; POST /auth/logout; GET /auth/me; PATCH /auth/me {name,version}; POST /auth/change-password {currentPassword,newPassword}.

### P02-03 profile, password and logout

Use a single Authorization header with `Bearer <accessToken>` for the three protected operations. The signed JWT subject selects the user. A cookie alone cannot authorize them. Missing or invalid access tokens return 401 INVALID_ACCESS_TOKEN. Invalid JSON returns 400 and validation errors return 422.

| Method and path under /api/v1 | Input | Success |
|---|---|---|
| GET /auth/me | None | 200 id (string), name, email, version, hasPassword, authProviders |
| PATCH /auth/me | `{"name":"Ada Updated","version":0}` | 200 updated profile. Use the latest nonnegative integer version and registration name rules. Reload on 409 STALE_PROFILE. |
| POST /auth/change-password | currentPassword and newPassword as JSON strings, each 8–72 UTF-8 bytes | 204, all refresh sessions for this account revoked and cookie expired. Incorrect current password returns 422 CURRENT_PASSWORD_INVALID. |
| POST /auth/logout | Empty body, Origin as for refresh and current cookie. No bearer required. | 204 even when already signed out. Expires the cookie and revokes only the presented refresh session. Invalid Origin returns 403. |

Password change uses the two-field command in the auth contract. The server locks the account, checks the current password and increments the profile version. Both logout and password change leave issued JWTs valid until expiry. Discard access tokens on success and serialize logout with refresh.

Run the [Postman collection](Planova-Auth.postman_collection.json) with a fresh synthetic email each time. The runner uses a temporary accessToken variable. For individual sends supply the latest token locally in the Authorization header. The sample rename expects version 0 and the duplicate edit intentionally expects 409.

### P02-04 login throttling

POST `/api/v1/auth/login` admits up to 10 attempts per normalized email and 60 per direct peer IP over a rolling five minutes. Both successful and failed attempts count after binding and Origin checks. Empty or oversized email values count against the peer only. Blocked requests do not extend the window or issue a session. Login limits do not affect refresh or logout.

HTTP 429 returns application/problem+json with code `LOGIN_RATE_LIMITED`, empty fieldErrors, traceId, `Cache-Control: no-store` and `Retry-After` in whole seconds rounded up. Display a wait message and allow manual resubmission. Do not retry automatically. The response does not identify the limiting key or reveal registration status.

### P02-02 login and refresh

Send POST `/api/v1/auth/login` with JSON string fields email and password. Send POST `/api/v1/auth/refresh` with an empty body and the current planova_refresh cookie. Both require one Origin header. For Postman use `Origin: http://127.0.0.1:18082` and enable cookies. Run the collection in order. It includes a rejected origin followed by two valid rotations.

Both return 200 with accessToken (signed JWT), tokenType (Bearer) and expiresIn (900 seconds), Cache-Control no-store and a replacement HttpOnly SameSite=Strict cookie scoped to /api/v1/auth. Keep access tokens in memory. Refresh has an absolute seven-day deadline. Serialize refresh calls. Only one concurrent use can succeed. After a lost rotation response, log in again.

Invalid credentials or missing, expired, consumed or invalid refresh cookie return 401 INVALID_CREDENTIALS. Malformed login JSON returns 400 MALFORMED_REQUEST. Disallowed transport or missing, multiple or untrusted origins return 403 ORIGIN_DENIED.

Login, refresh and logout allow HTTP only with exactly one active profile (dev, local or test), a loopback peer and a localhost or 127.0.0.1 host. Allowed HTTP origins are 127.0.0.1:18082 and localhost ports 5173, 5174 and 8080. HTTP omits Secure. HTTPS allows https://localhost:5173 and sets Secure. No production origin is configured.

### P02-01 registration

For manual testing, select JDK 21 and run `.\scripts\Run-BackendTests.ps1 -Serve` from the repository root. Import [the Postman collection](Planova-Auth.postman_collection.json) and send requests in order against 127.0.0.1:18082. Keep the synthetic credentials local. The isolated test database persists, so change the collection email before another run. Stop the server with Ctrl+C before automated testing.

Public POST `/api/v1/auth/register` consumes application/json. Supply three strings. The server strips outer whitespace from name (2–100 Unicode code points) and email (valid address up to 254 UTF-16 units, lowercased with Locale.ROOT). Passwords retain whitespace and must occupy 8–72 UTF-8 bytes. NUL and malformed Unicode are rejected.

201 returns only `{"id":"42","name":"Ada","email":"ada@example.invalid","version":0}`. No session, tokens, invitations or delivery. Malformed requests return 400 MALFORMED_REQUEST. Invalid fields return 422 VALIDATION_FAILED. A normalized duplicate returns 409 EMAIL_EXISTS. Problems include fieldErrors (field to message map) and a generated traceId. Registration exposes whether an address is taken. Plan abuse controls before public exposure.

Workspace: GET/POST /workspaces; GET/PATCH /workspaces/{w}; POST /workspaces/{w}/archive or /restore; GET /workspaces/{w}/members; PATCH/DELETE /workspaces/{w}/members/{u}; POST /workspaces/{w}/invites {email,role}; POST /invites/accept {token} (shared workspace/project acceptance). Workspace create {name}; member patch {role}.

Project: GET/POST /workspaces/{w}/projects; GET/PATCH /projects/{p}; POST /projects/{p}/archive or /restore; GET /projects/{p}/members; PATCH/DELETE /projects/{p}/members/{u}. Project create {name,description,startDate,targetDeadline}; new membership via invitation only (see Invitations.md).

Task: GET/POST /projects/{p}/tasks; GET/PATCH/DELETE /projects/{p}/tasks/{t}; POST /projects/{p}/tasks/{t}/status {status,version}; GET/POST /projects/{p}/tasks/{t}/subtasks; GET/PATCH/DELETE /projects/{p}/tasks/{t}/subtasks/{s}; POST same subtask path /status. Task create {title,description,ownerId,priority,status,estimatedDuration,startDate,dueDate}; subtask uses assignedTo instead of ownerId. DELETE archives per rules. Conversion confirmation and replacement fields included when applicable. Return derived summary fields, child counts and versions.

Graph: GET /projects/{p}/dependencies; POST same {predecessor:{type,id},successor:{type,id},graphVersion}; DELETE /projects/{p}/dependencies/{d}?graphVersion=...; GET /projects/{p}/schedule returns graphVersion, forecastFinish, targetDeadline, varianceDays, items[{type,id,earlyStart,earlyFinish,slackDays,critical}], edges and assumptions. POST /projects/{p}/schedule/simulate {item:{type,id},additionalDays,graphVersion} returns baseline/after/shifted/reachable; manager only, no mutation.

Planner: POST /projects/{p}/plans {brief,teamSize,startDate,targetDeadline,constraints}; GET /projects/{p}/plans/{proposal}; PATCH same {payload,version}; POST same /approve {version,graphVersion,idempotencyKey}; POST same /reject {version}. Return proposal status, editable payload, validation issues, schedule preview.

Progress: GET/POST /projects/{p}/updates {item:{type,id},body}; POST /projects/{p}/updates/{u}/analyze; GET /projects/{p}/updates/{u}. Save before analysis; analyze returns extraction and risk ID or clarification. Risk: GET/POST /projects/{p}/risks; GET/PATCH /projects/{p}/risks/{r}; POST same /simulate, /approve, /reject, /resolve. Manual create {item,reason,additionalDays}; approval {version,graphVersion,confirmIncremental}. Review payload includes baseline and proposed duration and forecast.

Documents: GET/POST /projects/{p}/documents (multipart file); GET /projects/{p}/documents/{d}; GET same /download; POST same /retry; DELETE same. Assistant: POST /projects/{p}/assistant/questions {question}; response {answer,sources:[{type,id,label,page}],insufficientEvidence}. Analytics: GET /projects/{p}/analytics; audit: GET /projects/{p}/audit (manager/admin). List endpoints support applicable filters; document download streams authorized bytes with attachment disposition.

## Roles and access control

Workspace ADMIN manages workspace settings, members and projects; project MANAGER manages project membership, work items, dependencies, documents and approvals; project MEMBER views project content, updates status of assigned work and submits progress. A workspace admin can administer projects in that workspace; ordinary workspace members only access explicitly joined projects. Project creator becomes manager. A user can belong to multiple workspaces and projects. Role is contextual, never a global client-provided flag. Managers may assign only active project members. Members can read all project tasks and documents, not other projects. Managers/admins may edit all project work; members cannot change assignments, durations or dependencies. Members can use the assistant; only managers/admins upload/delete documents and generate/approve plans. Prevent removal of the last workspace admin or project manager unless another is appointed. Removing membership revokes access immediately; clear active assignments transactionally and preserve historical author references. Check authorization on every endpoint including downloads, graph and RAG. Return 404 for inaccessible resource IDs to avoid disclosure; 403 for disallowed actions within accessible projects.


## v2.1 — Email invitations
Invitations.md defines additional normative endpoints and replaces direct member creation.
