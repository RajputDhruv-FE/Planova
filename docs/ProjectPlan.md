# P02-07 Project management

Approved plan on feature/p02-07-projects from develop 3f97885. Backend automated verification passed. Owner reports manual backend checks passed. Frontend implemented. Owner reports successful manual frontend checks. The [PRD](PRD.md), [reference](reference/Planova_Development_Specification.md), [invitation contract](Invitations.md) and [backend standards](BackendCodingStandards.md) govern this work.

## Approved defaults

1. Only workspace admins create projects. The PRD grants admins project administration but does not explicitly settle creation by ordinary members.
2. Reserve trimmed, case-insensitive names within each workspace, including archived projects. Different workspaces can reuse a name. The creator-based workspace rule remains unchanged.
3. Require a 2-100 character name, optional plain-text description up to 2,000 characters, planned start and target deadline. Accept equal dates. Use calendar dates without timezone conversion.
4. Keep the existing 10 sends per inviter per rolling hour across both scopes and 60 previews per IP per five minutes. For project links, allow three sends per recipient per project per hour including resends. Workspace invitation recipient limits remain unchanged.
5. Permanently revoke pending project links when an issuer loses their last qualifying permission or the recipient is removed from the workspace. Reject invitation actions while archived. On restore, still-valid unexpired links can work again after all permission checks.

## Required access rules

| Action | Workspace admin | Project manager | Project member | Other workspace member |
| --- | --- | --- | --- | --- |
| List and read | All in workspace | Joined | Joined | No project details |
| Edit, archive, restore, manage roles and invites | Yes | Yes | No | No |
| Count toward last manager | Only explicit manager | Yes | No | No |

Require current workspace membership for every project request. Admin authority is contextual and does not insert a project membership. Compute permissions server-side and return explicit membership separately from effective capabilities. Scope search, counts and pagination before returning results. Hide inaccessible IDs with 404, reject forbidden actions on visible resources with 403 and missing authentication with 401. Public preview is limited to safe labels, role and expiry.

Archived workspaces block all project writes. An archived project permits reads and authorized restore in an active workspace. Preserve historical authors. Prevent removal or demotion of the last explicit manager even through workspace removal. Provide an actionable conflict asking for a replacement first. No hard delete or direct member addition.

## Backend first

### 1. Lifecycle and membership

Check develop and concurrent work before assigning versions. V7 is the verified baseline. Use V8 for projects and project_members. Never rewrite V1-V7. Use bigint identities, string IDs in JSON, UTC timestamps and the existing version conventions.

- projects holds workspace_id, name, description, start_date, target_deadline, created_by, archived_at, graph_version, created_at, updated_at and version. Enforce date ordering and the approved name policy in PostgreSQL. Index workspace, archive and list ordering. Keep graph_version separate from metadata edits.
- project_members holds project_id, user_id, role (MANAGER or MEMBER) and joined_at with composite primary key and a user lookup index. Verify workspace membership under lock. Create project and creator MANAGER together or roll back both.
- Follow the Spring module layout with validated request and response DTOs, thin controllers, transactional services, scoped repositories and existing problem responses. Lock workspace then projects in ascending ID order before membership checks and writes. Serialize manager changes. Compare submitted versions and increment the project version on metadata or roster mutations.
- Extend workspace removal to check every affected project, remove memberships and revoke affected links atomically. Preserve other workspaces. Workspace demotion must retain any independent project role. Add assignment cleanup when task tables exist in P03.

### 2. Invitations

Use V9 for project_invites and project_invite_events following V6/V7. Use project-scoped pending email uniqueness, unique token digest, expiry and delivery constraints, indexed audit history and no raw secrets. Count both event sources under the same inviter lock for shared quotas.

Reuse secure random 32-byte links, 168-hour validity, normalized email matching, redacted errors, after-commit delivery and guarded result updates. Resend rotates the link. Reject duplicate members and pending invites. Resolve the digest across both scopes and reject ambiguous matches. Lock workspace, project and invitation in order and recheck digest, status, dates, actor, issuer authority and archive state.

Acceptance must atomically add workspace MEMBER only when missing, preserve existing ADMIN, grant the requested project role, consume the link, update affected versions and audit. No access to unrelated projects. Under the approved overlap policy, revoke redundant pending workspace MEMBER links with an audit event in the same transaction. If a workspace ADMIN invitation is outstanding, prompt the recipient to resolve it first so project acceptance cannot silently discard an offered role or grant admin access. Preserve workspace-only acceptance behavior.

### API contract

Use /api/v1, existing bearer authentication, paged lists and problem codes. Document OpenAPI and Postman examples alongside implementation. Keep workspace invitation responses compatible.

| Method and path | Contract |
| --- | --- |
| GET /workspaces/{w}/projects | Search by name, archive filter, page and size. Default active only. Return items, page, size and total. |
| POST /workspaces/{w}/projects | name, description, startDate, targetDeadline. Return 201 and project. |
| GET or PATCH /projects/{p} | Read details or edit fields with version. Validate merged dates. Return 200. |
| POST /projects/{p}/archive or /restore | Require version. Return updated project. |
| GET /projects/{p}/members | Paged accepted roster. |
| PATCH or DELETE /projects/{p}/members/{u} | Role and project version on PATCH, version query on DELETE. Return 204. |
| GET or POST /projects/{p}/invites | Pending page or email and role. Return 200 or 201. |
| POST /projects/{p}/invites/{id}/resend | Invitation version. Return updated invitation. |
| DELETE /projects/{p}/invites/{id} | Invitation version query. Return 204. |
| POST /invites/preview or /invites/accept | Shared token body. Project preview adds projectName. Acceptance returns workspaceId and projectId. |

Use 409 for duplicates, stale versions and last-manager conflicts, 422 for invalid fields, 429 for throttling. Keep generic unavailable-link responses. Never retry writes automatically.

## Frontend after backend verification

- Link workspace navigation to /w/:w/projects with search, archive filter, pagination, empty states and permitted creation. Show planned start and committed deadline on /p/:p. Keep future board, analytics and AI features out of scope.
- Show the readable roster on overview and management controls on /p/:p/settings. Confirm removal, role changes, archive and restore. Display read-only states, delivery failures, stale edits and last-manager guidance. Refresh affected lists after changes.
- Extend /invite to distinguish workspace and project previews, explain workspace access when joining, preserve in-memory tokens through registration, password and Google login, require explicit acceptance and navigate to the project. Retain the existing workspace destination.
- Use TanStack Query for server state, existing session handling, validated forms, accessible dialogs, keyboard navigation and mobile layouts.

## Verification and release

1. Run isolated PostgreSQL migration tests from empty and populated V7, including preservation, constraints and rollback. Verify creation and acceptance rollback, duplicate races, stale writes, concurrent last-manager changes, multi-project removal and immediate access loss with existing JWTs.
2. Cover every endpoint with role, cross-workspace, cross-project and archive tests. Include forged IDs, filtered totals, invitation expiry, replay, wrong email, revoked authority, sender limits, failed delivery and overlapping workspace links. Use fake delivery and no shared test writes.
3. Verify OpenAPI and run backend tests before frontend work. Run frontend unit, lint, format, build and Playwright tests including workspace regressions, mobile, registration and Google. Verify against the isolated API. Track real email acceptance separately.
4. Keep P02-08 for an independent isolation and last-admin/manager regression review. Record evidence and update handoff before publication. Target develop only with approval. Inspect shared history after merge and obtain authorization before shared migrations.
