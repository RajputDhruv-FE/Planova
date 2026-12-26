# Planova Backend Coding Standards

## Authority and scope

Apply these rules to new backend business modules and approved refactoring, including work resumed with Continue. Start with [AGENTS](../AGENTS.md), [workflow](AgentWorkflow.md), [handoff](Handoff.md), [PRD](PRD.md), [specification](reference/Planova_Development_Specification.md) and [decisions](Decisions.md). Approved contracts and security, transaction and isolation requirements take precedence over examples. Report conflicts and pause the affected decision.

## Architecture and packages

Keep the Java 21 Spring Boot modular monolith. Group by feature under `com.planova.backend`. Each feature owns applicable packages `controller`, `dto.request`, `dto.response`, `entity`, `repository`, `service`, `service.impl`, `mapper` and `exception`. Add validation, configuration and security packages for actual responsibilities. Avoid cycles and empty layers. Keep shared infrastructure independent of business modules.

## Java and injection

- Use readable Java, four spaces, explicit imports and variable types, descriptive names, braces and focused methods. Use private fields, explicit constructors, appropriate accessors and final dependencies. Avoid Lombok and nested business classes.
- Reserve records for justified immutable internal values such as projections. Redact sensitive values from string representations, exceptions, logs and test output.
- Use explicit constructor injection with `@Autowired` for Spring dependencies. Controllers depend on business service interfaces. Put implementations in service.impl and inject repository interfaces and supporting components.
- Use existing formatting and verification tools. No new formatting plugins. Follow approval rules for technology and dependency changes.

## HTTP, DTOs and validation

Controllers own request binding, transport checks, identity extraction, headers, cookies, status and response construction. Keep SQL, transactions, business decisions and resource authorization in services and repositories as appropriate. Never serialize entities publicly.

Use separate request and response POJOs with private fields, explicit constructors and getters and setters where appropriate. Preserve JSON types, names and serialization. Serialize public IDs as strings. Keep persistence details out of DTOs. Allow only public response fields.

Use Jakarta Validation and explicit checks. Preserve failure precedence and malformed versus semantic errors. Prevent scalar coercion. Authentication request POJOs may retain Jackson 3 JsonNode fields to distinguish input types before normalization. Check Unicode and password UTF-8 byte lengths without trimming passwords. Review all consumers before global serialization changes.

## Services and transactions

Enforce rules and permissions server-side using verified identity. Do not trust caller-supplied roles, owner IDs or resource permissions. Keep consequential writes under authorized human control. No autonomous AI business writes.

Use transactional public service methods for atomic writes and read-only transactions for queries where appropriate. Preserve optimistic versions, rollback, lock ordering and isolation through flush and commit. Coordinate schema and API changes. For authentication, follow [API](API.md) and [Database](Database.md). Password change uses the two-field command, exclusive user lock and version increment. Login and rotation acquire shared user locks before issuing sessions.

## Entities and persistence

Map Jakarta Persistence entities to the actual Flyway schema, including identity generation, column names, constraints, timestamps, foreign keys and version semantics. Provide a protected or public no-argument constructor. Avoid unsafe cascades and eager traversal. Never rewrite applied migrations.

Prefer Spring Data JPA built-ins, derived queries, JPQL, then specialized native SQL or custom repositories. Keep SQL out of services. Document PostgreSQL-specific exceptions and test their behavior. Atomic duplicate handling, conditional refresh consumption with RETURNING and precise lock modes justify specialized operations. Coordinate JPA flush and persistence-context state with any JDBC work.

Preserve PostgreSQL, pgvector, UTC, Hibernate validation, disabled open-in-view and database policy guards. Follow [Shared Database](SharedDatabase.md). Automated database tests use isolated test only. Shared access and migrations require separate approval.

## Mapping

For ordinary conversions use verified ModelMapper mappings with explicit allowlists, strict matching, implicit and field matching off, and no nested traversal. Validate type maps and actual outputs. Use manual mapping for sensitive or complex operations. Never map untrusted identifiers, versions, credentials, hashes, tokens, roles, ownership, permissions, audit fields or other server-managed state into entities. Use request versions only for comparison.

## Exceptions and security

Use descriptive business exceptions with explicit endpoint-specific missing-resource semantics. Centralize MVC errors in REST advice. Preserve [problem responses](API.md), codes, headers and field errors. Security filters, where present, need their own error handling consistent with MVC. Do not expose implementation details, SQL or rejected secrets.

Preserve approved password hashing, verified JWT subjects, expiry, rotation, cookie scope, transport and Origin protections. Keep secrets out of clients, logs, commits and reports. Preserve foundation and provider boundaries. See [Decisions](Decisions.md).

## Verification and definition of done

Characterize existing behavior before changes. Run focused tests after each task and isolated regression at stage boundaries following [Testing](Testing.md). Cover success, rejection, permissions, persistence, mapping, rollback and concurrency. Keep providers off unless explicitly authorized. Never weaken tests or protections.

Before review, confirm API equivalence or explicit contract approval, database compatibility, security and concurrency evidence, dependency and artifact review, standards compliance and documented exceptions. Record task IDs, changed files, commands, counts, skipped and untested cases, remaining integration and next action in the [workflow records](AgentWorkflow.md). Track implementation, verification, acceptance and merge separately.
