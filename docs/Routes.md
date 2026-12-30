# Planova — Frontend routes

## P02-GAUTH-R · 2026-12-26

/auth/callback is a public completion route. Suppress ordinary session-hint restoration there. Successful full-page sign-in refreshes once and replaces history with /profile. A popup signals its opener and never rotates. /invite captures the original fragment in memory and returns to pending acceptance after login or registration. Reopen the original link after a reload.


Proposed React Router paths; API authorization is authoritative. Workspace admin counts as manager for its projects.

| Path | Access | Screen |
|---|---|---|
| /login | Public | Login |
| /register | Public | Register |
| /invite | Public | Preview workspace and role, then explicitly accept after authentication |
| /workspaces | User | Workspace list/create |
| /w/:w/members | Workspace member | Roster readable by members. Admins manage roles and removals. Active workspace admins can send, resend and revoke invitations. |
| /w/:w/settings | Workspace admin | Workspace settings |
| /w/:w/projects | Workspace member | Search accessible projects and filter by archive state. Active workspace admins can create. |
| /p/:p | Project reader | Overview and accepted members. Analytics deferred. |
| /p/:p/board | Project reader | Kanban and task/subtask editor |
| /p/:p/plan | Manager | AI plan form and review |
| /p/:p/dependencies | Project reader | Graph and schedule |
| /p/:p/updates | Project reader | Progress history and submit |
| /p/:p/risks | Project reader | Risk list and review |
| /p/:p/documents | Project reader | Documents and upload |
| /p/:p/assistant | Project reader | Assistant and sources |
| /p/:p/settings | Manager | Edit details, archive or restore, manage roles and pending invitations. Workspace admins have manager access. |
| /profile | User | Profile/password |

Unknown paths show 404; expired auth attempts refresh once then redirects to login. Archived projects are read-only.


## v2.1 — Email invitations
/invite#token=... handles both scope types; preserve token across auth in memory and accept explicitly.
