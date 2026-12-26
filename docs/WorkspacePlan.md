# P02-05 workspace management

**Implementation plan approved.** Implemented locally from develop 38b230e. See [contract](Workspace.openapi.json) and [verification](TechnicalVerification.md). V5 was applied on local and isolated test PostgreSQL. The owner confirmed the local manual checklist passed.

## Scope and sequence

1. Extend [OpenAPI](Planova.openapi.json) and its CI checks. Keep the authentication controller comparison scoped to auth routes. Add workspace schemas, synthetic examples, error cases and contract tests.
2. Coordinate the next Flyway version (V5 if still free). Follow [Database](Database.md) for workspaces and workspace_members. Use a composite workspace/user membership key, foreign keys, ADMIN/MEMBER role constraint and an index for listing a user's workspaces. Verify migration from V4 on isolated test PostgreSQL only.
3. Implement creation and member-scoped reads first. Derive the actor from the authenticated session. Insert the workspace and creator's ADMIN membership in one transaction. Test rollback if either insert fails.
4. Add version-checked edits, archive and restore. Resolve permissions from current database membership on every request. Serialize changes to administrators by locking the workspace before rechecking actor permissions and counting remaining admins. Reject the last admin's demotion or removal, including competing requests.
5. Verify with MockMvc and PostgreSQL, publish contract examples for review, then integrate the React client after backend review. Invalidate workspace and membership queries after mutations and clear inaccessible selections on removal.

## API under /api/v1

| Method | Route | Behavior |
|---|---|---|
| GET, POST | /workspaces | List accessible workspaces or create one |
| GET, PATCH | /workspaces/{w} | Read details or rename as admin |
| POST | /workspaces/{w}/archive or /workspaces/{w}/restore | Admin changes archive status |
| GET | /workspaces/{w}/members | List memberships |
| PATCH, DELETE | /workspaces/{w}/members/{u} | Admin changes an existing role or removes membership |

Use string IDs, paginated lists and the existing problem response format. Hide inaccessible IDs with 404. Workspace membership grants no automatic project membership. Follow [Invitations](Invitations.md) for all subsequent joins in P02-06. No direct member-add endpoint. Preserve historical author references and revoke access immediately. Revisit assignment cleanup when project and work item tables exist.

## Confirmed workspace naming rule

Workspace names must be unique per creator, ignoring case. Archived workspaces reserve their names so they can be restored without a naming conflict. Different creators may use the same name. On rename, use the workspace's original `created_by` even when another administrator performs the edit. Enforce uniqueness in PostgreSQL across active and archived rows so concurrent writes cannot bypass the rule.

## Approved workspace decisions

- Allow any authenticated user to create a workspace and become its first admin. Allow members to read the roster. Return 403 for admin-only actions by a member.
- Trim workspace names and require 2–100 Unicode code points. For duplicate creates or renames, return 409 `WORKSPACE_NAME_EXISTS` without exposing another workspace's details.
- Hide archived workspaces from default lists and allow admins to view and restore them. Block other writes while archived.
- Use the workspace version for conditional writes, including membership changes. Return 409 for stale versions or attempts to remove the last admin. For membership DELETE, use the workspace version in the required `?version=...` query parameter, following the [invitation DELETE convention](Invitations.md).

## Acceptance checks

For one creator, create `Planova` and reject both `Planova` and `PLANOVA` on a second workspace, including a rename by another admin. Archive the original, verify that `planova` remains reserved on create and rename, then restore the original successfully. Allow identical names for different creators and edits that keep the current name. Race two creates differing only in case for one creator and verify that only one workspace and its initial membership persist.

Test unauthenticated access, cross-workspace isolation, role escalation attempts, invalid input, pagination, stale edits, archive restrictions, rollback, concurrent last-admin changes and immediate revocation using an existing session. Verify the client against the isolated server including empty lists, permission denial and conflict recovery. Track frontend acceptance independently. Shared migration, invitations and project CRUD require separate work.
