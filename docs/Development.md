# Planova developer handbook

## P02-GAUTH-R · 2026-12-26

[Google setup and live checks](GoogleAuthentication.md) use the normal PowerShell startup script. Set GOOGLE_AUTH_ENABLED=true only when authorized, with GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET in the private root .env. Missing flag defaults to disabled. No IntelliJ or frontend Google configuration is needed. The local profile serves the fixed localhost:8080 callback. Shared dev requires separate authorization and V4 verification.


For Java conventions and review criteria follow [Backend Coding Standards](BackendCodingStandards.md).

Use this chapter with [private configuration and database operations](SharedDatabase.md), [test procedures](Testing.md), [onboarding](AgentHandover_v2_5.md), [team workflow](AgentWorkflow.md) and the [report template](TaskReportTemplate.md). The [verification log](TechnicalVerification.md) is the evidence appendix.

## Evidence and prerequisites

These examples use Windows PowerShell. Run each block from the stated directory. Both laptops verified shared and local health, read-only cloud inspection, isolated backend regression, frontend verification and isolated live browser testing. The table records observed versions, not required patch upgrades.

| Tool | Laptop one | Laptop two |
|---|---|---|
| JDK | 21.0.10 | 21.0.13.1 |
| Maven Wrapper | 3.10.2 | 3.10.2 |
| Node | 24.14.1 | 24.16.0 |
| npm | 11.11.0 | 11.13.0 |

Use Git with repository access, Windows PowerShell, JDK 21, Node 24 with npm 11, Docker Desktop with the engine running, and Playwright Chromium. Use the checked-in Maven wrapper. Allow access to required registries on first use. Playwright live invokes powershell.exe. Other platforms, a completely fresh install and every literal command sequence below have not been independently exercised on both laptops. Laptop two reused installed tools and frontend dependencies. It verified fresh persistent test provisioning and restart. Provider tests ran only on laptop one under separate authorization.

## Fresh checkout

In the parent directory, clone once using your own Git credentials through the credential manager.

```powershell
git clone --branch develop https://github.com/RajputDhruv-FE/Planova.git
Set-Location Planova
git status -sb
git rev-parse --show-toplevel
```

Open this root in VS Code with Codex. For IntelliJ open `backend/pom.xml` from the same checkout. Select JDK 21 for the project and Maven runner. Set JAVA_HOME to your own JDK directory and place its bin first on PATH. Check the actual shell and wrapper.

```powershell
git --version
java -version
javac -version
node --version
npm.cmd --version
docker version
docker compose version
Push-Location backend
.\mvnw.cmd -v
Pop-Location
```

On a fresh checkout only, create the private template without replacing an existing file. Confirm ignore status and that Git lists no tracked private file before filling it in.

```powershell
if (!(Test-Path -LiteralPath .env)) { Copy-Item -LiteralPath .env.example -Destination .env }
git check-ignore .env
git ls-files -- .env
```

Follow the [20-key table and CA procedure](SharedDatabase.md). In a separate clean shell, install the locked frontend dependencies on first setup. Do not reinstall a working setup merely to check it.

```powershell
Set-Location frontend
npm.cmd ci
npx.cmd --no-install playwright install chromium
```

## Existing checkout and Git synchronization

Start at the root. Run one step at a time. Check status first and stop on unrelated edits. Continue a matching active feature in place. For a fresh assignment check the remote and fast-forward clean develop before branching.

```powershell
git status -sb
git remote
git fetch origin
git rev-list --left-right --count develop...origin/develop
```

A nonzero first count means local commits need review. Stop on divergence. With no local-only commits and a clean tree, use the following commands. Confirm both hashes match.

```powershell
git switch develop
git pull --ff-only origin develop
git rev-parse HEAD origin/develop
```

For a new task only, substitute a descriptive branch name in `git switch -c feature/short-task-name`. Coordinate shared contracts and the next unused migration version against develop and active work. Review `git status --short --untracked-files=all`, `git diff`, `git diff --check` and any staged diff. Inspect new files separately. Follow the [approval and handoff rules](AgentWorkflow.md) for each Git operation. After an approved squash merge, synchronize again. Check the merged tree against the approved change including any intervening work. Leave main and existing branches intact.

For an upgrade preserve the private file, installed tools, credentials, containers and volumes. Compare key names privately with the template. Migrate the legacy three database keys and add seven cloud and test keys using [SharedDatabase](SharedDatabase.md). Check the tool versions above. Reconcile dependencies only when needed and approved. Never replay historical source imports.

## Daily operation

Choose the backend for your task. From the root, with authorized shared access, run `.\scripts\Start-Backend.ps1` for normal dev. It stays in the foreground on 8080. For an independent local database use these commands instead.

```powershell
.\scripts\Start-Database.ps1
.\scripts\Start-Backend.ps1 -Profile local
```

Use one backend on 8080 at a time. In another terminal check `Invoke-RestMethod http://localhost:8080/actuator/health` for UP. Start the frontend in a clean terminal from the root.

```powershell
Set-Location frontend
npm.cmd run dev
```

Open http://localhost:5173. Normal Vite proxies API and health to 8080. For automated browser checks, the mocked suite intercepts health and the isolated live suite starts its own backend on 18082.

For shared dev, restart the backend after updating the [Origin policy](API.md). Use the exact localhost URL above with Vite on the same machine. Do not expose the proxy over LAN or tunnels. A 403 ORIGIN_DENIED is a transport or Origin failure before credential validation.

Stop foreground processes with Ctrl+C. Stop only unused local containers you own with `docker stop planova-pgvector-compat` or `docker stop planova-postgres`. Leave volumes and the shared cloud service intact. Restart Docker if needed and rerun the matching start scripts. To check persistence after a test database restart, confirm the same named volume and rerun isolated tests. Do not reset the database.

## Checks before handoff

From the root, verify the test container and run the offline provider suite. The test database must be on loopback 5434. The runner also checks it automatically.

```powershell
.\scripts\Test-Environment.ps1
.\scripts\Start-TestDatabase.ps1
.\scripts\Run-BackendTests.ps1
```

Test-Environment checks parser fixtures and restoration. It does not authenticate your credentials. Run relevant frontend suites sequentially from a separate terminal at the root.

```powershell
Set-Location frontend
npm.cmd run verify
npm.cmd run test:e2e:live
```

See [Testing](Testing.md) for coverage, live opt-ins and targeted checks. Use [onboarding](AgentHandover_v2_5.md) and the [common prompt](MasterPrompt.md) for subsequent assignments. Record actual results and open dependencies in the [handoff](Handoff.md). Keep product acceptance separate from toolchain readiness.

## Troubleshooting

| Symptom | Safe next check |
|---|---|
| Wrong JDK or wrapper startup failure | Compare java, javac and wrapper versions. Correct JAVA_HOME and PATH for the session. Check wrapper cache permissions and approved network access. |
| Docker config or engine pipe denied | Confirm Docker Desktop is running and the shell has engine access. Use the approved permission path. Do not recreate resources. |
| Database identity, password or port mismatch | Inspect container names and ports with `docker ps -a --format "{{.Names}} {{.Ports}}"`. Match the expected volume and existing credentials. Never adopt an unrelated service. |
| Backend exits or returns 503 | Check profile, UTC JVM setting, database readiness and mail connectivity. Local mode still uses external provider settings. Do not disable health checks to claim success. |
| TLS or cloud inspection failure | Check exact host, CA path and access. Never weaken verify-full. On transient EOF during authorized inspection, confirm no apply flag and retry read-only once if appropriate. Stop on repeated failures or drift. The laptop-two cause is unknown. |
| Script execution or browser cleanup blocked | Check local policy and process permissions. Use approved access. Check listeners on 5173, 5174, 8080 and 18082. Close only your own abandoned processes. Run suites sequentially and allow cleanup before retrying. |
| Missing Chromium or frontend dependencies | Verify the lockfile and matching Playwright cache. Follow the frontend setup steps as needed. |
| Provider quota, authentication or unexpected costs | Stop affected calls. Report sanitized evidence and seek a decision before further external activity. |
