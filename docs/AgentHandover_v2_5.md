# Onboarding and resuming work

Before backend assignments or resuming backend work, read [Backend Coding Standards](BackendCodingStandards.md).

This permanent checklist retains its original filename for existing links. Use it on either laptop and after a fresh session. No previous chat is required. For environment and team procedures, the handbook and workflow supersede legacy setup sections in the reference specification. The product requirements still apply.

1. Open one checkout for both IDEs. Locate it with `git rev-parse --show-toplevel`. Read [AGENTS.md](../AGENTS.md), applicable nested instructions, the [workflow](AgentWorkflow.md) and [handoff](Handoff.md). Check branch, status, remote and local changes before switching or editing.
2. Read [PRD](PRD.md), [roadmap](Roadmap.md), [TODO](TODO.md), [progress](Progress.md), [decisions](Decisions.md), [architecture](Architecture.md), [development](Development.md), [testing](Testing.md), [deployment](Deployment.md) and [verification](TechnicalVerification.md). Check the latest merged work and unresolved dependencies against the assignment.
3. Inspect relevant source, tests, scripts and configuration templates. Consult [API](API.md), [database](Database.md), [modules](Modules.md), [UI](UI.md), [routes](Routes.md), [design](Design.md), [navigation](Navigation.md), [AI](AI.md), [algorithms](Algorithms.md) and provider contracts as applicable. [Invitations](Invitations.md) governs membership. Report any conflicting contract and its impact.
4. Check the tools needed for this scope against the [handbook](Development.md). Keep frontend and backend shells separate. Record actual machine results. Health alone cannot establish build readiness.
5. Use the [common prompt](MasterPrompt.md) with the developer's short instruction. Agree directly on shared API or migration changes. Check [handoff fields](AgentWorkflow.md) before taking over a dependent layer.

## Onboarding check after integration

Each developer synchronizes clean develop and opens a fresh session using the same prompt. Request a read-only readiness summary. Confirm that the agent identifies the current baseline, open gates, test ports, required approvals and next bounded action. Ask it to describe backend-only and frontend-only boundaries without editing. Record results per laptop in [verification](TechnicalVerification.md). Report any difference before closing onboarding. Prior environment acceptance does not cover this exercise.
