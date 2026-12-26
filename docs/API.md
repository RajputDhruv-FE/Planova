# Planova — API

## REST API contract

Base /api/v1. JSON camelCase, ISO dates, IDs serialized as strings to avoid JS integer precision loss, pagination page=0,size=20 max100, stable sort. Success 200/201/204; errors application/problem+json with status, title, detail, code, fieldErrors, traceId. 400 malformed, 401 unauthenticated, 403 forbidden, 404 inaccessible/not found, 409 conflict/cycle/stale, 413 upload limit, 422 invalid semantic input, 429 rate limit, 503 provider unavailable. All update requests include version for optimistic locking; graph mutations include graphVersion. Never trust project ID in body over route. Define OpenAPI schemas and generate examples before frontend integration.

Auth: POST /auth/register {name,email,password}; POST /auth/login {email,password}; POST /auth/refresh; POST /auth/logout; GET /auth/me; PATCH /auth/me {name,version}; POST /auth/change-password {currentPassword,newPassword}.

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
