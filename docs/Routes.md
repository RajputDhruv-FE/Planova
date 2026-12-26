# Planova — Frontend routes

## P02-GAUTH · 2026-12-25

/invite captures the initial token fragment in memory and removes it from history before router startup. Unauthenticated visitors continue through login or signup. Successful sign-in returns to the pending screen, with no automatic membership or acceptance request.

Proposed React Router paths; API authorization is authoritative. Workspace admin counts as manager for its projects.

| Path | Access | Screen |
|---|---|---|
| /login | Public | Login |
| /register | Public | Register |
| /invite | Public | Accept invitation after authentication |
| /workspaces | User | Workspace list/create |
| /w/:w/members | Workspace admin | Members/invite |
| /w/:w/settings | Workspace admin | Workspace settings |
| /w/:w/projects | Workspace member | Project list/create subject to permission |
| /p/:p | Project reader | Overview and analytics |
| /p/:p/board | Project reader | Kanban and task/subtask editor |
| /p/:p/plan | Manager | AI plan form and review |
| /p/:p/dependencies | Project reader | Graph and schedule |
| /p/:p/updates | Project reader | Progress history and submit |
| /p/:p/risks | Project reader | Risk list and review |
| /p/:p/documents | Project reader | Documents and upload |
| /p/:p/assistant | Project reader | Assistant and sources |
| /p/:p/settings | Manager | Project settings and members |
| /profile | User | Profile/password |

Unknown paths show 404; expired auth attempts refresh once then redirects to login. Archived projects are read-only.


## v2.1 — Email invitations
/invite#token=... handles both scope types; preserve token across auth in memory and accept explicitly.
