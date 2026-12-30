# Planova — Database

## P02-07 Projects

V8 adds projects and project_members with case-insensitive workspace-scoped name reservation across archives and separate project and graph versions. Membership changes share a workspace lock with workspace removal, then acquire project locks in ascending order. The service checks current workspace membership and prevents loss of the last explicit manager. V9 adds project_invites and project_invite_events. The sender row lock covers both audit streams. A PostgreSQL UPDATE RETURNING statement revokes links and inserts audit records atomically on authority loss. Shared development remains at V7 until separately approved after integration.

## P02-06 invitation persistence

V6__create_workspace_invites.sql adds workspace_invites with user and workspace foreign keys, independent invitation and delivery states, a unique lowercase hexadecimal SHA-256 digest, and one PENDING row per workspace and normalized email. Terminal records remain available. The issuing transaction must expire elapsed rows before inserting a replacement. The application must normalize addresses and enforce the 168-hour window, caller permissions and email match. See [invitations](Invitations.md).

V7 adds workspace_invite_events. Creation, resend, revoke and acceptance append an event with invitation ID, actor, action and timestamp in the same transaction. No link or digest is copied to audit records. Native PostgreSQL queries use the database clock and rolling event history. The workspace lock serializes recipient limits and a sender row lock serializes inviter limits across workspaces. Failed sends count. Preview throttling is in memory per backend process.

When an admin loses authority, one PostgreSQL UPDATE RETURNING statement under the workspace write lock revokes pending links and records their audit events. Acceptance resolves the workspace from the digest, locks workspace then invitation and rechecks authorization and eligibility. A successful acceptance increments the parent version. Delivery runs after commit and records its outcome under a separate invitation lock only if the same digest and version remain pending. V6 and V7 passed isolated verification and were applied to shared development after PR #15.

## P02-05 workspace storage

V5__create_workspaces.sql adds workspaces and workspace_members. The unique PostgreSQL expression index on created_by and lower(name) reserves archived names. The composite membership key prevents double joins. Membership writes lock the parent before checking current roles, count and version. A timestamp change advances the Hibernate workspace version even when only a membership changes. Shared reads hold a parent lock for the roster. PostgreSQL requires a writable transaction for SELECT FOR SHARE.

V5 was applied on isolated test PostgreSQL and, with approval, local PostgreSQL on 5433. Shared V5 was approved and verified after PR #14. See [migration controls](SharedDatabase.md).

## P02-GAUTH-R · 2026-12-26

P02-GAUTH-R preserves V1–V4 byte-for-byte relative to checkpoint 00b0b4c. No schema migration is needed for OAuth. Resolve existing GOOGLE identities by the same subject and preserve the original user ID, email, edited name and refresh-session model. The isolated compatibility test signs in through the new callback against a previously populated identity. Shared migration state was not queried.

## P02-GAUTH · 2026-12-25

V4 introduces user_identities(id, user_id, provider, provider_subject, created_at). The user reference restricts deletion. Both (provider, provider_subject) and (user_id, provider) are unique. Provider is constrained to GOOGLE until a future migration. Subject comparison is case sensitive. Password hashes become nullable, with BCrypt format validation for non-null values. A deferred users trigger checks final identity presence for passwordless accounts. Identity deletion updates the parent so removal serializes with password changes and rechecks the invariant. Identity mutation and truncation are blocked. Application registration inserts both rows and a refresh session in one transaction. V1–V3 are unchanged. Check existing hash compatibility before authorizing shared V4. Rollback requires planning because an older binary assumes passwords are mandatory.

V1–V3 are applied on shared dev and immutable. See [verification](TechnicalVerification.md). Only local and test migrate on startup. Shared cloud migrations use a standalone Flyway entry point. See [Phase 8A setup](SharedDatabase.md).


## Database schema contract

P02-03 reuses V2 and V3 without a migration. Rename compares the signed user's id and supplied version in one UPDATE. Password change locks the user FOR UPDATE before replacing the hash and revoking all refresh sessions in one transaction. Login and rotation take FOR SHARE on that user before issuing sessions. Both profile mutations increment version and update updated_at.

Use BIGINT identity PKs, timestamptz UTC, DATE for calendar dates, varchar enums with CHECK constraints, text for descriptions, JSONB only for variable proposal/snapshot payloads. Use Flyway migrations; Hibernate ddl-auto=validate. All mutable core rows include created_at, updated_at and version where relevant. FK delete RESTRICT for history; explicit service-level archive/delete rules. Index foreign keys and common project/status filters. Never expose password/token hashes.

- users(id, name, email UNIQUE, password_hash, created_at, updated_at, version).
  P02-01 uses V2__create_users.sql. BIGINT identity, name up to 100 characters, lowercase email up to 254 characters, 60-character BCrypt hash, timestamptz defaults and version 0. INSERT ON CONFLICT (email) DO NOTHING RETURNING prevents replacement during duplicate registration.
- refresh_sessions(id, user_id FK, token_hash UNIQUE, expires_at, revoked_at, created_at).
  P02-02 V3 references V2 users with delete restriction. Only SHA-256 digests of random 32-byte opaque tokens are persisted. Conditional UPDATE RETURNING consumes one unexpired session. Replacement insertion preserves expires_at within the same transaction. Retention review remains open.
- workspaces(id, name, created_by FK users, archived_at, created_at, updated_at, version). P02-05 requires case-insensitive name uniqueness per created_by across both active and archived rows.
- workspace_members(workspace_id FK, user_id FK, role ADMIN/MEMBER, joined_at, PK(workspace_id,user_id)).
- workspace_invites: see Invitations.md for revised schema; project_invites follows the same lifecycle.
- projects(id, workspace_id FK, name, description, start_date, target_deadline, created_by FK, archived_at, graph_version, created_at, updated_at, version).
- project_members(project_id FK, user_id FK, role MANAGER/MEMBER, joined_at, composite PK). Validate workspace membership.
- tasks(id, project_id FK, title, description, owner_id nullable FK users, created_by FK, priority, status, estimated_duration nullable for summary, start_date nullable, due_date nullable, archived_at, created_at, updated_at, version). Summary status/dates returned as derived values; do not use stale stored values for scheduling.
- subtasks(id, task_id FK tasks, title, description, assigned_to nullable FK users, created_by FK, priority, status, estimated_duration NOT NULL, start_date nullable, due_date nullable, archived_at, created_at, updated_at, version). Project derived through task.
- dependencies(id, project_id FK, predecessor_task_id nullable FK, predecessor_subtask_id nullable FK, successor_task_id nullable FK, successor_subtask_id nullable FK, created_by FK, created_at). CHECK exactly one ID per endpoint; unique expression index on coalesced IDs (positive IDs, 0 sentinel) plus project. Validate same project and no cycles in service under lock.
- progress_updates(id, project_id FK, task_id nullable FK, subtask_id nullable FK, author_id FK, body, extraction_status, extraction_json JSONB, created_at). Exactly one target; same project validation.
- risks(id, project_id FK, task_id nullable FK, subtask_id nullable FK, progress_update_id nullable UNIQUE FK, reason, additional_days nullable, severity, status, simulation_json JSONB, graph_version, item_version, reviewed_by nullable FK, reviewed_at, resolved_at, created_at, updated_at, version). Exactly one target; manual risk has no update ID.
- ai_proposals(id, project_id FK, created_by FK, kind PLAN, payload JSONB, status, graph_version, reviewed_by nullable FK, reviewed_at, idempotency_key nullable, created_at, updated_at, version). Unique project/idempotency key when present.
- documents(id, project_id FK, uploaded_by FK, original_name, storage_provider, storage_key UNIQUE, mime_type, size_bytes, status, error_code nullable, created_at, updated_at).
- document_chunks(id, document_id FK, project_id FK, chunk_index, page_number nullable, content TEXT, embedding VECTOR(768), embedding_provider, embedding_model, embedding_model_version nullable, embedding_dimensions, embedding_version, embedded_at, UNIQUE(document_id,chunk_index)). Enforce document/project consistency with composite FK or equivalent constraint. Index project_id; exact similarity search acceptable for MVP; add HNSW only after measurement.
- audit_logs(id, workspace_id FK, project_id nullable FK, actor_id FK, action, entity_type, entity_id, before_json JSONB, after_json JSONB, created_at). Append-only; omit secrets and unnecessary document content.

## Task and subtask management

Separate tables are mandatory. Task fields: title, description, owner_id (nullable), priority, status, estimated duration, planned start, due date. Subtask fields: parent task ID, title, description, assigned_to (nullable), priority, status, duration, planned start, due date. A task without subtasks is executable by its owner. A task with subtasks is a summary; owner coordinates, while assignees execute individual subtasks. No inheritance of assignment, one person per item, no subtask nesting. Both may be unassigned. Priorities LOW, MEDIUM, HIGH, CRITICAL; statuses TODO, IN_PROGRESS, COMPLETED. Duration integer 1–365 calendar days for executable items; title 1–200 chars; description max 10000. Dates optional until scheduled; if both supplied start <= due. Parent dates/status/duration are derived when children exist; do not accept direct status or schedule edits for summary tasks. Parent priority and owner remain editable. Parent progress = completed children / total children; status TODO if all TODO, COMPLETED if all completed, otherwise IN_PROGRESS. Standalone task progress 0 or 100 based on completion. Do not treat percentage as effort completion.

Create, view, edit, delete tasks and subtasks; confirm deletion, manager only. Proposed safe deletion: reject if dependency edges or pending proposals reference item; require explicit removal/resolution first. Archive work items with historical progress/risk references instead of hard deletion; hide archived items from active scheduling. Parent cannot be archived while active children exist. Adding first child converts task to summary; require manager confirmation, reject conversion if existing dependencies would become invalid, preserve owner, derive schedule/status. Removing last child requires explicit replacement duration/status and confirmation. Keep history through audit. Kanban displays parent cards in derived status columns, expandable child list, child status controls and filters by assignee/owner, priority, status, overdue and text. Dragging executable cards changes status; summary cards cannot be dragged to override derived status. Task detail drawer shows hierarchy, dependency links, progress history and risks. Use optimistic UI only with rollback on error. All mutations validate project membership, version and authorization server-side.

## Dependency model and scheduling engine

Dependency direction is predecessor -> successor; finish-to-start only, zero lag. Support task-task, task-subtask, subtask-task and subtask-subtask links. Hierarchy is not a dependency. Use typed IDs TASK:101 and SUBTASK:201 to avoid collisions. Common dependency table with nullable predecessor_task_id, predecessor_subtask_id, successor_task_id, successor_subtask_id; exactly one per side, no self edges, no duplicates, same project, no parent-child dependency. Validate effective graph on every edge mutation and hierarchy change; reject cycles atomically with 409 and useful cycle path. Serialize graph-changing mutations per project via row lock; increment project graph_version. Include active executable items only.

Proposed precise summary semantics: for each summary task create virtual zero-duration START and END nodes; START -> every active child and every child -> END. A dependency entering a summary targets START; a dependency leaving it originates at END. Standalone tasks and subtasks map to ordinary duration nodes. This permits cross-level edges without counting summary duration twice. Reject any dependency that creates a cycle in this expanded graph. Hide virtual nodes from UI; display parent groups and original links. Summary start = minimum child forecast start, finish = maximum child forecast finish, span = finish minus start; never sum parallel durations. Empty project forecast is null.

Algorithm: construct adjacency and indegree; Kahn topological sort; if processed count differs from node count reject cycle. Forward pass ES(v)=max(EF(predecessors), release offset, 0); EF=ES+duration. Use project start as day 0, optional planned start as release constraint; dates use half-open intervals [start, finish), so one-day task starting Jan 1 finishes at boundary Jan 2 and displays Jan 1 as inclusive completion date. Virtual nodes duration 0. Backward pass from maximum EF: LF=min(LS(successors)) or project finish for sinks; LS=LF-duration; slack=LS-ES. Critical executable items have zero slack. Return critical items and edges; multiple critical paths possible. BFS downstream returns reachable executable items; compare before/after forecasts to distinguish reachable from actually shifted items. Complexity O(V+E) on expanded graph. Forecast is a simplified baseline schedule, not a resource-constrained prediction: no weekends, holidays, resource availability or actual-start tracking; completed items retain baseline duration, and reported extra duration is applied only to unfinished executable items. Explain this limitation in UI. Deadline variance = forecast inclusive finish minus target deadline in days. No AI arithmetic.

Example test: A2 -> B3 -> D5 -> F2; A2 -> C4 -> E3 -> F2. Baseline 12 days; B +3 => 15 days; C +1 alone => 12 days. Summary with two parallel children 3 and 5 days has span 5, not 8. Test cross-summary cycle and typed ID collision. React Flow graph supports zoom/pan, selection, critical highlighting, dependency add/remove by manager and readable empty state. Show baseline and forecast dates distinctly.


## Embedding metadata and migration
Use VECTOR(768) initially. Store provider, model, model revision when available (nullable), dimensions, configuration version and embedded_at per chunk. Enforce active configuration compatibility at retrieval. Preserve chunk content; stage replacement vectors separately for migration and switch only after validation; do not overwrite the active set incrementally. Exact cosine search with mandatory project filter is the MVP baseline. Storage keys are private; add storage_provider to documents so local/cloud objects are resolved explicitly.


## v2.1 — Email invitations
Apply revised workspace_invites and new project_invites schema from Invitations.md.
