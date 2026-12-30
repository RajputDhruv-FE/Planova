# Planova — Screens

## P02-07 Project browser checks

Use a local backend with V8 and V9. Shared development is still on V7. Open a workspace and choose Projects. Use controlled accounts and an authorized mail setup for delivery checks.

1. As a workspace admin, create a project. Try a deadline before the start date, then equal dates. Confirm you appear as manager. Verify a duplicate name is rejected in the same workspace.
2. Edit in Settings. Search by a partial name in the directory. Archive, find it under Archived, check read-only access and restore. Confirm the last manager cannot be demoted.
3. Invite a second account as Member. Resend, verify the earlier link fails and open the latest link in a separate browser session. Verify project, role and workspace, then sign in as the recipient. Confirm nothing is joined until Accept invitation is clicked. Check the overview and membership, then test replay.
4. Check that the member has no settings access or visibility into unrelated projects. Promote to Manager and refresh the second session. Test a pending invite and revoke it. Demote or remove the second account and verify permission loss on reload.
5. If the same account holds a pending workspace administrator offer, resolve it first and reopen the project email. Check that the existing admin role is preserved.

The project directory uses server pagination and search. Calendar dates retain their original day. Forms use React Hook Form and Zod. Project query keys share the session-cleared workspace prefix. Mutations use the authenticated write queue without replay. Conflict responses refresh the corresponding records. Future work-item and analytics routes are outside this feature.

## P02-GAUTH-R · 2026-12-26

Both auth forms discover Google availability through GET /api/v1/auth/providers. Discovery failure preserves email access. The Google button starts backend navigation, with a popup only for pending invitations. /auth/callback reports progress and safe errors. Google-only profiles retain their sign-in method display without password controls.


## Analytics and user interface

Dashboard uses SQL/Java, not AI. Executable work = standalone active tasks plus active subtasks; exclude summary parents from totals and workload. Show total, TODO, IN_PROGRESS, COMPLETED, overdue (due date before today and not completed), completion percentage (0 for empty), unassigned count, workload by assignee (open executable count and estimated duration), separate ownership count, open risks by severity, critical executable count, forecast finish and target variance. Parent cards show child completion fraction. Do not label workload as productivity or estimated effort as actual hours. Charts: status donut, workload bar, risk list; accessible text equivalents. Filters by project and assignee where meaningful; label filtered scope. Use consistent timezone for today (proposed workspace timezone default UTC, configurable only if needed). Refresh after mutations via query invalidation.

Frontend screens: public login/register/invite acceptance; authenticated workspace list/create; workspace members/settings; project list/create; project overview; Kanban and task detail/subtask editor; AI plan form/preview; dependency graph; progress updates; risk list/detail; document list/upload/download; assistant; project settings/members; profile. Shared header, sidebar, breadcrumbs, loading skeletons, empty states, validation messages, confirmation dialogs, 401 redirect/refresh, 403/404 pages, responsive desktop-first layout. Keyboard-accessible controls and non-color-only status labels. No requirement for pixel-perfect commercial UI. Keep ordinary task creation and progress reporting short; avoid duplicate mandatory forms.

## Screen inventory
- **Login** — `/login`; access: Public. Show loading, empty, error and success states where applicable.
- **Register** — `/register`; access: Public. Show loading, empty, error and success states where applicable.
- **Accept invitation after authentication** — `/invite`; access: Public. Show loading, empty, error and success states where applicable.
- **Workspace list/create** — `/workspaces`; access: User. Show loading, empty, error and success states where applicable.
- **Members/invite** — `/w/:w/members`; access: Workspace admin. Show loading, empty, error and success states where applicable.
- **Workspace settings** — `/w/:w/settings`; access: Workspace admin. Show loading, empty, error and success states where applicable.
- **Project list/create subject to permission** — `/w/:w/projects`; access: Workspace member. Show loading, empty, error and success states where applicable.
- **Overview and analytics** — `/p/:p`; access: Project reader. Show loading, empty, error and success states where applicable.
- **Kanban and task/subtask editor** — `/p/:p/board`; access: Project reader. Show loading, empty, error and success states where applicable.
- **AI plan form and review** — `/p/:p/plan`; access: Manager. Show loading, empty, error and success states where applicable.
- **Graph and schedule** — `/p/:p/dependencies`; access: Project reader. Show loading, empty, error and success states where applicable.
- **Progress history and submit** — `/p/:p/updates`; access: Project reader. Show loading, empty, error and success states where applicable.
- **Risk list and review** — `/p/:p/risks`; access: Project reader. Show loading, empty, error and success states where applicable.
- **Documents and upload** — `/p/:p/documents`; access: Project reader. Show loading, empty, error and success states where applicable.
- **Assistant and sources** — `/p/:p/assistant`; access: Project reader. Show loading, empty, error and success states where applicable.
- **Project settings and members** — `/p/:p/settings`; access: Manager. Show loading, empty, error and success states where applicable.
- **Profile/password** — `/profile`; access: User. Show loading, empty, error and success states where applicable.

Task detail, creation, subtask editing, plan review, risk review, document upload and confirmations may use dialogs or nested views. Follow the corresponding module rules in Modules.md. No simulated backend success.


## v2.1 — Email invitations
Add invite dialog, pending invitations table, resend/revoke, delivery and acceptance states as specified in Invitations.md. Reference HTML remains a visual baseline, not updated interaction contract.
