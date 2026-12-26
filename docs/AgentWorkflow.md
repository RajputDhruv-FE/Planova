# Autonomous development workflow

When choosing or resuming backend work, including Continue, apply [Backend Coding Standards](BackendCodingStandards.md).

Use [onboarding](AgentHandover_v2_5.md) for context and [Handoff](Handoff.md) for the current boundary. Apply this workflow on both laptops. Repository evidence carries work between sessions.

## Choose one task

1. Honor the latest explicit objective and restrictions. Translate a short instruction into one ID, affected layers, dependencies, acceptance checks and exclusions. Do not require another specification when the repository supplies the answer.
2. For “Continue”, resume the unfinished assignment first. For “Implement the next pending task” or an unqualified continuation with no active work, check review holds, then use [roadmap](Roadmap.md) ordering, [TODO](TODO.md) priority and prerequisites, [progress](Progress.md), latest handoff and actual tests. Prefer the earliest ready P0 item in the current milestone over polish. Check for already implemented work and pending acceptance. Select the highest-priority ready task and bound it to one independently testable slice. If a hold blocks the next action, report it. Never treat “Continue” as publication approval or permission to start a held module.
3. State the selected task, evidence of readiness and planned checks. Ask only when missing information materially affects the outcome. If code and an approved contract disagree, record both sources, affected behavior and decision needed. Pause that part and finish safe independent checks.

## Synchronize and coordinate

Follow the [Git sequence](Development.md) before starting a branch. On a same-task branch, inspect the diff and resume it without discarding edits. If unrelated work prevents a clean start, stop before switching or editing. On divergence, report the refs and preserve both sides. Never assume a branch or historic PR is current.

Developers may work independently on separate modules or layers. Coordinate overlapping files, API shape, schema and migration versions directly. No task locks. For dependent sequential work, the first developer verifies, documents and integrates through approved review into develop. The second fast-forwards develop, confirms the merged contract and starts a separate branch. Do not depend on another laptop's unmerged files.

## Scope of short instructions

| Request | Deliverable and stopping point |
|---|---|
| Implement the authentication backend | Implement authorized Java behavior, DTOs, validation, authorization, persistence, applicable migrations and API/database contracts. Test success, errors and isolation. Hand off client needs. Leave React untouched. |
| Implement the authentication frontend | Inspect approved designs and available API contracts. Implement pages, services, accessible loading, success, empty, validation and error states. Keep client state in Redux and server state in TanStack Query. Test behavior and document missing endpoints. Leave backend business logic untouched. |
| Database or migration | Inspect schema, history, existing volumes and latest coordinated version. Add a new migration only within scope. Test against isolated local test, document compatibility and hand off consumers. Applying migrations to shared dev requires separate authorization. |
| Full-stack | Deliver the requested bounded slice across schema, services, API, UI and integration with tests. Stay inside the named behavior. |
| Complete authentication integration | Verify real contracts, wire the agreed layers and test positive and negative flows. Surface missing product functionality outside the integration assignment. |
| Verify the current implementation | Compare requirements and code, execute relevant checks and report evidence and gaps. Add tests only within assignment. Request scope expansion before product fixes. |
| Fix this issue | Reproduce, isolate the cause, fix the smallest affected behavior, add a regression case and verify adjacent paths. |
| Documentation | Check statements against implementation, scripts and evidence. Check links, examples, scope and secrets. Skip runtime suites when behavior is unchanged and explain why. |

If delivery requires crossing the assigned boundary, describe the dependency, continue independent in-scope work and obtain permission before crossing it. Clearly label mocks and missing integration.

## Implement and verify

- Map approved requirements to observable outcomes, including rejection paths. Inspect existing patterns before editing. Preserve unrelated work and [project invariants](../AGENTS.md). Use reversible local changes.
- Add meaningful tests with the implementation. Run focused tests early, diagnose from evidence, correct routine defects and rerun affected checks. Preserve failed attempts and fixes in the record. Never relax assertions, security or coverage to get green results.
- Use [Testing](Testing.md) and [database safeguards](SharedDatabase.md). Run the relevant regression and real local integration checks. Keep provider flags off unless explicitly approved. On unexpected cost, quota or authentication failures stop the affected external run. Never repeat authorized calls merely to regenerate reports.
- Record commands, working directories, profiles, exit codes, pass/fail/error/skip counts, reasons, mock versus live coverage and untested risks. Separate current execution from developer-reported or historical evidence. If blocked, give the failed step, cause if known, remaining checks and smallest unblocker.
- Inspect status, tracked diff, new files and staged content as applicable. Check whitespace, secrets, generated artifacts and dependency drift. Review the candidate before requesting publication. Keep secrets, logs and private data out of reports.

## Record the handoff

Update [TODO](TODO.md) after checking results, [Progress](Progress.md) for changed files, failures, evidence and next step, [TechnicalVerification](TechnicalVerification.md) for reproducible results and [Handoff](Handoff.md) for the next session. Update [Roadmap](Roadmap.md) for milestones, [Decisions](Decisions.md) for approved changes and affected contracts with the code. Preserve earlier evidence as history.

Use one row per active slice in TODO. Record the same ID in Progress and Handoff. Distinguish pending, in progress, implemented, verified, blocked, accepted and merged. Mark unaffected fields N/A. Track backend, frontend, database, API, integration, tests and acceptance separately. A verified layer never closes a whole module. Identify the base, branch, integration status, open dependencies and next permitted action.

- **Backend handoff** includes functionality, methods and paths, request/response DTOs, authentication, authorization, validation, error statuses, business rules, migrations, tests, limitations and frontend needs.
- **Frontend handoff** includes pages and routes, components and services, client/server state, API calls, validation and error behavior, tests, missing backend capabilities and remaining integration.
- **Receiver** checks the merged implementation against those claims and records any difference before building on it.

Finish with one [task report](TaskReportTemplate.md). Stop at the assigned boundary.

## Authority

Routine scoped edits, local feature branch creation, safe local testing, debugging and documentation are authorized. Respect tool permissions. For a consequential action explain the action, reason, risk and impact, then request the specific missing approval. Reuse explicit authorization only for its stated scope.

Get explicit authorization before expanding scope, changing approved requirements or semantics, changing architecture or technology, introducing or upgrading dependencies, changing credentials or permissions, interrupting unrelated services, destructive operations, external provider tests, real delivery, paid operations, shared cloud access or migrations and deployment. A read-only grant cannot authorize writes.

Commit, push, PR creation and merge each require explicit authorization. Inspect the proposed diff first. Never work directly on main. Do not force push. Never discard changes, delete branches or perform destructive Git operations without explicit authorization. Keep feature PRs targeted at develop and squash after approval. Review release strategy separately before any develop-to-main integration.
