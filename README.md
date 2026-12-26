# Planova

Backend contributors should read [Backend Coding Standards](docs/BackendCodingStandards.md).

Planova is a project management and dependency risk analysis application under development. The repository contains the Java 21 Spring Boot backend, React TypeScript frontend and PostgreSQL/pgvector development foundation. Product acceptance is tracked separately.

## Start here

1. Follow the [developer handbook](docs/Development.md) for setup, upgrades, daily work and troubleshooting. The [database guide](docs/SharedDatabase.md) covers the three profiles and all 20 [template keys](.env.example).
2. Open the repository root in Codex. Both developers use [AGENTS.md](AGENTS.md), the [same master prompt](docs/MasterPrompt.md) and [onboarding checklist](docs/AgentHandover_v2_5.md).
3. Read the [current handoff](docs/Handoff.md), [workflow](docs/AgentWorkflow.md) and [report template](docs/TaskReportTemplate.md). Follow [testing](docs/Testing.md) before review.

## Project map

- [Product requirements](docs/PRD.md), [architecture](docs/Architecture.md), [decisions](docs/Decisions.md) and [deployment](docs/Deployment.md)
- [Modules](docs/Modules.md), [API](docs/API.md), [database](docs/Database.md), [invitations](docs/Invitations.md), [UI](docs/UI.md) and [routes](docs/Routes.md)
- [Roadmap](docs/Roadmap.md), [checklist](docs/TODO.md), [progress](docs/Progress.md), [verification evidence](docs/TechnicalVerification.md) and [Agent Kit changes](docs/ChangeLog_v2_6.md)

Normal development uses shared Supabase. Only the backend connects to it. Use the isolated local database for automated testing. Keep private configuration outside Git. Temporary review pages must be restricted or removed before deployment.
