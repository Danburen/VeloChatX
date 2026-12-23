# VeloChatX AI Development Conventions

Baseline conventions for AI assistants and developers working in this repository: code, comments, method decomposition and database design. See `.ai/PROJECT.md` for project structure and startup flow.

## 1. General

- Java 25 + Gradle. After changes, run `gradle test` and `gradle build` (includes `validatePluginVersion` and `shadowJar`).
- Keep core domain code platform-neutral. Velocity / BungeeCord / Bukkit differences go through `waterapi` SPIs and platform adapters.
- When behavior, configuration or platform capabilities change, update the Chinese and English docs under `D:\Project\nitrowater-plugin-docs`.
- Do not commit unless explicitly requested; leave changes in the working tree for review.

## 2. Comments and Methods

- Comments explain why, constraints or intent, not what the code already says. Keep inline comments concise, usually one line; complex logic may use a short multiline explanation when needed.
- Use Javadoc for public APIs and for background, boundaries or usage notes; Javadoc may be detailed.
- Inline a private helper when it is used only once, is short and simple, will not be reused, and inlining does not hurt readability. Keep named methods for public APIs, reused logic, validation/important semantics or complex processes.

## 3. Database Conventions

Applies to new tables, new columns and new migrations. Do not rewrite released migrations; use a new migration when changing existing schemas.

### 3.1 Time Fields

- Use `TIMESTAMP(3)` for new time columns so precision matches Java milliseconds and SQL range queries/indexes work naturally.
- Store and read time in UTC. In application code use `java.time` (`Instant` preferred); new JDBC code should go through the shared UTC helpers (such as `JdbcTime`) instead of relying on the JVM default timezone in `getTimestamp()`/`setTimestamp()`.
- Do not mix timestamps and epoch milliseconds for the same concept. `BIGINT` epoch milliseconds remain acceptable for protocols or pure duration/expiry calculations when kept consistent within that model.
- Before targeting another database, review its time type semantics (for example MySQL `TIMESTAMP` range/timezone behavior and PostgreSQL `TIMESTAMPTZ`) instead of assuming `TIMESTAMP(3)` is identical everywhere.
- Released migrations (such as V001 `TIMESTAMP` without precision and `INTEGER` booleans) stay untouched; new columns follow this convention.

### 3.2 Enum Fields

- Persist enums as `TINYINT` with application-layer mapping. Document the stable numeric codes in the enum, never use `ordinal()`.
- Validate codes on write and handle unknown codes explicitly on read (fail fast or log a warning per module convention); never silently map them to an arbitrary constant.
- `TINYINT` is signed 8-bit (-128..127). Use `SMALLINT` when values may exceed that range or grow significantly; avoid MySQL-specific `TINYINT UNSIGNED`.
- Do not use `VARCHAR` for new enum columns. Existing string status columns remain compatible and convert through a new migration if needed.
- Adding or removing enum values requires a migration and tests.

### 3.3 Boolean Fields

- Use `BOOLEAN` for new boolean columns.
- Existing legacy boolean columns stored as `INTEGER` 0/1 (such as V001) remain untouched; new tables and columns use `BOOLEAN`.
