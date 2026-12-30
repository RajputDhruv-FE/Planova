# Planova — Email invitations (v2.1)

## P02-07 project backend

[Project API](Projects.openapi.json) shares validation, mail transport, token protection, preview limits and explicit acceptance with workspace links. Only project managers and workspace admins can manage project invitations. Use 10 sends per inviter per rolling hour across both scopes and three sends per recipient per project per hour including resends. Reject ambiguous digests. See [overlap and authority rules](ProjectPlan.md). The React invitation page shows the project role and parent workspace before explicit acceptance. It preserves the link in memory through authentication, explains pending administrator offers and routes successful project joins to the project overview.

## P02-06 workspace implementation sequence

Steps 1-4 implemented. The owner reported successful manual API and frontend checks.

1. Store invitation metadata separately from membership. Revoke pending links transactionally on issuer demotion or removal. Verify upgrades and isolation with PostgreSQL. See the [backend API](WorkspaceInvitations.openapi.json).

2. Implement authorized creation, listing, resend and revocation with version checks, normalized addresses, the approved limits, token-free audit events and fake-provider tests. Use a trusted frontend URL. Commit before delivery, update in a separate transaction guarded against a delayed result from an older token generation, and never retry automatically.

3. Add throttled preview and explicit acceptance. Resolve workspace identity from the token digest, lock workspace then invitation, revalidate digest, email, scope, authority, expiration and membership, and atomically record acceptance and increment the workspace version. Test racing requests, stale links, rollback and non-disclosure.

4. Wire the admin dialog, pending list and recipient screen after the API is verified. Retain in-memory link handling across registration, password and Google sign-in. Confirm browser behavior with fake delivery. Real email and shared migrations require separate approval.

## P02-GAUTH-R · 2026-12-26

[Google sign-in](GoogleAuthentication.md) uses a popup for a pending invitation. The original tab captures the fragment before router creation, strips it from history, and keeps it solely in memory. The popup sends an origin-, window- and attempt-checked result. Only the opener restores the session. Blocked or disconnected windows leave the invitation in the original tab. Continue to /invite and require explicit acceptance when available. Authentication never grants membership.


## Approved change
Workspace and project invitations are sent by email. No direct addition of project members except project creator bootstrap. Local development uses Gmail SMTP with Spring Boot Mail; production uses an HTTPS email API (provider deferred until deployment). No domain purchase assumed. Keep shared templates and provider interface; implement SMTP first, no automatic fallback. General notifications remain out of scope.

## Workflow and authorization
Workspace ADMIN invites workspace members; project MANAGER or workspace ADMIN invites project members. Select email and contextual role. Existing members cannot be invited again. Pending invitations do not confer access or permit assignment. Recipient opens `/invite#token=...`, logs in or registers, then explicitly accepts; GET or link preview never consumes token. Preserve token in memory across authentication, not logs or persistent browser storage. Match normalized authenticated email to invitation email. Possession of emailed token establishes mailbox control for this invitation; no separate general email verification feature is required. If not a workspace member, atomically grant workspace MEMBER and requested project role; never downgrade existing roles or grant unrelated project access. Reject archived scopes, revoked/expired tokens, removed inviter authority, mismatched email and duplicate membership. Accept transaction locks invitation, creates membership and marks accepted; concurrent acceptance cannot duplicate membership. Workspace removal revokes project access and pending invitations as appropriate.

## Schema (Flyway)
`workspace_invites` and `project_invites`: id, scope FK (workspace_id or project_id), normalized email, contextual role, token_hash UNIQUE, invited_by FK, created_at, expires_at, accepted_at nullable, accepted_by FK nullable, revoked_at nullable, status PENDING/ACCEPTED/EXPIRED/REVOKED, delivery_status PENDING/SENT/FAILED, last_attempt_at, attempt_count, version. Partial unique index on scope/email for PENDING; expire stale rows before new invite. Project roles MANAGER/MEMBER; workspace ADMIN/MEMBER. Generate 32 random bytes using SecureRandom, base64url encode, SHA-256 hash at rest. Seven-day validity (168 hours). Resend rotates token and expiry, invalidating old link. Never store raw token in database or logs. Audit create/resend/revoke/accept without token. Delivery SENT means provider accepted message, not guaranteed inbox delivery.

## REST contract (base /api/v1)
For each scope `/workspaces/{w}` or `/projects/{p}`: POST `/invites` {email,role}, GET `/invites`, POST `/invites/{id}/resend` {version}, DELETE `/invites/{id}?version=...`. Shared POST `/invites/preview` {token} returns minimal scope label, role and validity; POST `/invites/accept` {token} authenticated. Never expose token in list responses. Return 409 for duplicates/stale version, generic invalid/expired response, 429 for throttling. Existing member role PATCH and removal DELETE remain. No POST members bypass. Public preview rate limited; no email enumeration. Use HTTPS production, Referrer-Policy no-referrer on invite page, no third-party scripts there.

## Delivery and UI
EmailProvider interface accepts recipient, subject and rendered HTML/plain text; SmtpEmailProvider uses JavaMailSender, Gmail STARTTLS port 587, authenticated dedicated account App Password. Future API adapter shares interface. Build links from trusted APP_FRONTEND_URL, never request Host. Escape all user-supplied labels. Send after invitation transaction commits, with bounded connection/read/write timeouts; persist delivery result in separate transaction. On failure or crash, manager can resend (rotate token); do not retry indefinitely or store raw token. Approved workspace limits include resends. Enforce 10 sends per inviter per hour, 3 per recipient per workspace per hour and 60 preview requests per IP per five minutes. UI: Invite Member dialog email + role, pending invites table with expiry/delivery status and resend/revoke, explicit acceptance screen, success/error states; existing member list only shows accepted members. Local links work on developer machine; use same machine or explicitly configured reachable dev URL for test recipient.

## Verification gates
Week 1: enable 2-step verification on dedicated Gmail, check App Password eligibility, configure secret locally, verify port 587 connectivity and send one opt-in test to a second controlled mailbox; inspect inbox/spam and link. Weeks 2–3: fake provider tests, SMTP integration smoke test, existing/new user acceptance, wrong email, expired/revoked/rotated token, concurrent acceptance, duplicate invites, archived scopes, failed delivery, permission boundaries, no token logging. Week 11: select HTTPS API with arbitrary-recipient sending and acceptable sender verification without assumed domain; verify quotas, privacy, cost and real delivery from deployed backend. Production must fail closed if email adapter/config missing; no SMTP on Render free. Local credential, network and delivery checks completed in Phase 6; invitation link and production checks remain pending.

## v2.4 update — 2026-12-16
Local SMTP provider and regression verified by developer report. See EmailIntegration.md for actual configuration, test evidence and limitations. Preserve the existing corrected backend; no automatic retries or fallback. Workspace invitation business logic is implemented. The production HTTPS email API remains pending.
