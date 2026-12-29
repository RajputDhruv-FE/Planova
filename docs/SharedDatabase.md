# Shared development database · Phase 8A

## Acceptance checks

The [development HTTP exception](Decisions.md) covers loopback session requests only. It does not change Supabase TLS verify-full, shared access approvals, migration controls or test isolation.

Run ` .\scripts\Start-Database.ps1 -Isolated -ProvisionProbe ` with loopback 15434 free. This creates a uniquely named temporary container with the pinned test image, an ephemeral password and memory-backed data. It checks TCP readiness and SQL identity and stops only that probe. Docker automatically removes it. Existing 5433 and 5434 services remain in place. Normal test creation uses persistent storage. Laptop two verified fresh persistent provisioning and restart.

The loader temporarily masks unrelated inherited database and provider credentials. Inspection sets JDBC readOnlyMode to always and requires PostgreSQL transaction_read_only to be on. Review the reported pending count. The application rejects conflicting profile sources even if a higher priority source masks them.

These instructions supersede the 13-key loader, manual Compose and previous backend test launch procedures. Keep one checkout per developer. Use Docker Desktop and Java 21 with JAVA_HOME and PATH aligned. Run backend commands in PowerShell at the Git root. Keep browser and frontend terminals free of backend secrets.

## Configure each laptop privately

Copy .env.example to .env only on first setup. Preserve all original integration values. Rename DB_URL, DB_USERNAME and DB_PASSWORD to LOCAL_DB_URL, LOCAL_DB_USERNAME and LOCAL_DB_PASSWORD together. The loader maps old names to local only and rejects duplicates. Use the exact loopback URLs and usernames in the example. Preserve the current local password. Set TEST_DB_PASSWORD to the existing compatibility container password or choose a separate strong password before first creation. Changing a file cannot rotate a volume password.

Use the exact CLOUD_DB_URL and CLOUD_DB_USERNAME from the example for planova-dev session pooling. Enter the separate administrator password privately. Verify the CA from the project dashboard, then set CLOUD_DB_SSL_ROOT_CERT to the absolute path of prod-ca-2021.crt. Use Resolve-Path "$HOME/Downloads/prod-ca-2021.crt" locally and quote the resulting path. Do not include literal shell expressions. No credentials in JDBC parameters. Only the exact cloud URL or that URL with ?sslmode=verify-full is accepted. TLS properties are set directly on the pool.

Do not paste a password, private key or account address into chat or a tracked file. The loader accepts UTF-8 uppercase NAME=value lines, literal matching outer single or double quotes, full-line comments, spaces, backslashes and embedded equals signs. No expansion. Only selected keys are exported temporarily. Backend startup also needs the existing Groq, embedding and SMTP groups except SMTP_TEST_RECIPIENT. Preserve openai/gpt-oss-120b, gemini-embedding-001 and 768. Database scripts need only the corresponding password on first creation. Never run Compose over the existing containers.

## Private environment inventory

Use [the root example](../.env.example) for public connection coordinates. Supply secrets privately. Do not put the same key in both legacy and current forms. The loader requires the file and validates the selected group. Preserve existing values on upgrade. Add four cloud keys and three test keys to the renamed local group and ten existing integration keys.

| Name | Purpose and source |
|---|---|
| `CLOUD_DB_URL` | Exact Supabase session pooler JDBC URL from the template, port 5432 |
| `CLOUD_DB_USERNAME` | Project-specific administrator identifier in the template |
| `CLOUD_DB_PASSWORD` | Shared development administrator secret obtained through the approved private channel |
| `CLOUD_DB_SSL_ROOT_CERT` | Quoted absolute path to the verified local CA file |
| `LOCAL_DB_URL` | JDBC loopback 127.0.0.1 port 5433, database planova |
| `LOCAL_DB_USERNAME` | Role planova |
| `LOCAL_DB_PASSWORD` | Preserve the existing volume password or choose a private value for a new volume |
| `TEST_DB_URL` | JDBC loopback 127.0.0.1 port 5434, database planova_test |
| `TEST_DB_USERNAME` | Role planova_test |
| `TEST_DB_PASSWORD` | Independent persistent test password |
| `GROQ_API_KEY` | Private Groq credential |
| `GROQ_CHAT_MODEL` | `openai/gpt-oss-120b` |
| `GEMINI_API_KEY` | Private direct Gemini SDK credential |
| `EMBEDDING_MODEL` | `gemini-embedding-001` |
| `EMBEDDING_DIMENSIONS` | `768` |
| `SMTP_HOST` | `smtp.gmail.com` for development |
| `SMTP_PORT` | `587` with required STARTTLS |
| `SMTP_USERNAME` | Authorized sender account |
| `SMTP_PASSWORD` | Private app password for that sender |
| `SMTP_TEST_RECIPIENT` | Single approved mailbox for explicitly authorized delivery tests only |

The test runner uses the test group with offline placeholders and provider flags off. The migration script requires only the cloud group. Never set Spring database overrides to bypass validation. Use [the handbook](Development.md) for daily commands.

## Commands

- Run `.\scripts\Start-Database.ps1` then `.\scripts\Start-Backend.ps1 -Profile local` for offline database work. Local uses planova-postgres on 5433. Providers and mail health may require network access.
- Run `.\scripts\Start-TestDatabase.ps1` to check or provision planova-pgvector-compat on 5434. Run `.\scripts\Run-BackendTests.ps1` for wrapper verify with live flags off. Real pgvector embedding tests require separate Gemini authorization. Run `.\scripts\Test-Environment.ps1` for parser checks.
- From frontend, `npm run test:e2e:live` launches an isolated test backend on 18082 and Vite on 5174. Leave both ports free. The test classpath requires test. Mail health is disabled in that process.
- Once shared access is authorized, `.\scripts\Start-Backend.ps1` selects dev. Check `Invoke-RestMethod http://localhost:8080/actuator/health` for UP and confirm no migration ran. Stop foreground processes with Ctrl+C. Stop unused containers with `docker stop planova-pgvector-compat` or `docker stop planova-postgres`. Keep volumes.
- IDE launches need the same real process environment and one explicit profile. Set -Duser.timezone=UTC. Spring does not load .env itself.

## Migration control

After authorization run `.\scripts\Migrate-CloudDatabase.ps1` for inspection. The packaged Java entry point uses Flyway without starting Spring. Check initialized history, checksum validation, pending scripts and the target before any write. Review SQL and coordinate a single operator. Coordinate the next unused Flyway version through develop before adding SQL. Shared dev reached V5 after PR #14. See [verification](TechnicalVerification.md). Only after separate write approval use `.\scripts\Migrate-CloudDatabase.ps1 -Apply` on clean develop equal to the live origin/develop. Review the displayed list and type APPLY followed by the full HEAD hash when prompted in an interactive console. The runner rechecks Git and the pending filenames and checksums before migrating. Never edit an applied migration. Stop on drift, validation errors or unexpected history. No clean, baseline or repair. Protect the trusted checkout, origin, JVM, classpath, Docker daemon and CA. Avoid concurrent edits and migrations.

## Boundaries

All profiles validate Hibernate mappings. Only local and test automatically migrate. A Spring factory post-processor checks active profiles and effective properties before singleton creation. A second check constructs the lazy pool from exact process coordinates. The test resource marks the test classpath. Unapproved database property names, including alternate Flyway and Hibernate settings, are denied. These checks protect the supplied application wiring. Arbitrary code, direct JDBC clients and compromised hosts can bypass them.

The shared postgres administrator can execute DDL and may bypass RLS. Limit distribution, rotate on exposure and keep all access server-side. Before production separate least-privilege runtime and migration accounts, verify authorization and RLS, secrets management, backups and restore, network controls and saved Data API disablement. No production profile or browser database access.

The existing local pg17 tag is mutable. Reuse the existing volume and image. Previously reported versions are local 17.12/vector 1.0.0, test 17.10/vector 0.8.2 and cloud 17.12/vector 0.8.2. Test creation pins the inspected 0.8.2-pg17 digest. Review patch releases and rehearse upgrades separately. Check these identities independently on any new installation.
