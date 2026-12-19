# Starting a Planova session

Use one local checkout for IntelliJ and VS Code. Locate it with `git rev-parse --show-toplevel`. Read root and applicable nested AGENTS.md, [workflow](AgentWorkflow.md), [current handoff](Handoff.md), PRD, Roadmap, TODO, Progress, Decisions, TechnicalVerification, Development, Testing and Deployment. Read the affected architecture, API, database, module and UI contracts and inspect actual code and configuration. Invitations governs membership. Record conflicting requirements and stop the affected work.

Coordinate directly before editing the same module. Finish one developer's integration before the next starts. Both laptops need the integrated workflow on develop. Use the shared files to resume without chat history. Keep credentials and databases local.

On each laptop check JAVA_HOME, PATH, java and javac versions, backend wrapper version, Docker engine, Compose and permissions. Use [the guarded verification procedure](TechnicalVerification.md) before claiming backend execution. Keep the frontend terminal separate. Record local failures and exact results for that machine. Health alone cannot establish build readiness.

Follow explicit scope or resume the next ready slice. Preserve evidence and update [Handoff](Handoff.md) for the next developer. Stop at the agreed task boundary.
