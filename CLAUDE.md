# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What This Is

MVU Platform is a web application for Musikverein Harmonie Urdorf (a Swiss music society). It manages concerts, repertoire, members, music scores, events, absences, documents, and supporter relations.

## Tech Stack

- **Backend**: Spring Boot 4 / Java 25
- **Frontend**: Vaadin Flow 25 with React components
- **Database**: PostgreSQL via jOOQ (code generation) + Flyway migrations
- **Build**: Maven (use `./mvnw`)

## Development Setup

**Start the database:**

```
docker compose -p mvu -f src/main/docker/postgres.yml down && docker compose -p mvu -f src/main/docker/postgres.yml up --build
```

**Run the app** (uses `local` Spring profile):

```
./mvnw spring-boot:run
```

Or use the IntelliJ run configuration `Application`.

**Agentic development (Claude Code):** use the Vaadin Dev Loop instead of `spring-boot:run` /
`mvn compile` to run the app and verify edits — see the `vaadin-devloop` skill (`.claude/skills/vaadin-devloop/`). `.vaadin/vaadin-dev start` launches the app, and
`.vaadin/vaadin-dev apply` hot-swaps saved edits. `VAADIN_DEV_DAEMON_OPTS` in `.claude/settings.json`
makes the daemon start with the `local` profile. Don't run it alongside IntelliJ/`spring-boot:run`
(port conflict). After a Vaadin upgrade, re-run `./mvnw vaadin:install-dev-cli` and commit the
regenerated `.vaadin/`, `.agents/` and `.claude/skills/` files. Vaadin API questions go to the
`vaadin` MCP server (from the `vaadin-skills` plugin), and add-on lookups go to `vaadin-directory` (`.mcp.json`).

**Regenerate jOOQ code** (run after DB schema changes, requires Docker):

```
mvn clean test-compile -Djooq-codegen-skip=false
```

## Build & Test Commands

| Task                     | Command                                    |
|--------------------------|--------------------------------------------|
| Production build         | `mvn clean package`                        |
| Run all tests            | `./mvnw clean verify`                      |
| Check dependency updates | `mvn -U versions:display-property-updates` |

## Architecture

### Package Structure

Code lives under `src/main/java/ch/mvurdorf/platform/`. It is organized **by feature**, not by layer:

```
absenzen/     – absence & attendance tracking
ai/           – OpenAI integration
common/       – shared domain types
config/       – Spring @Configuration classes (cloud storage, MJML, etc.)
documents/    – document management
events/       – event views and services
home/         – public-facing home/concert/repertoire views
kontakte/     – contact management
konzerte/     – concert management
messaging/    – push notifications
noten/        – music scores management
repertoire/   – repertoire management
reminder/     – scheduled reminders
security/     – Firebase auth, OAuth2, AuthenticatedUser
service/      – cross-cutting services (mail, Firebase, storage, QR)
supporter/    – supporter management
ui/           – shared Vaadin components, MainLayout, LoginView
users/        – user management
utils/        – FormatUtil, DateUtil, BigDecimalUtil, DurationUtil
jooq/         – **auto-generated** jOOQ classes (do not edit manually)
```

### Within Each Feature Module

Each feature package typically contains:

- `*View.java` — Vaadin `@Route`-annotated view (the UI)
- `*Service.java` — business logic, uses jOOQ DSLContext directly
- `*Dto.java` / `*Endpoint.java` — data transfer and REST endpoints where needed

### Key Conventions (enforced by ArchUnit tests)

- **Constructor injection only** — no `@Autowired` field injection
- **Use `DateUtil.now()`** instead of `LocalDate.now()` (for testability)
- **Close jOOQ streams** — never use jOOQ `.stream()` without explicit closing
- **No deprecated API usage**

### Code Style

- **Method references over lambdas** when a lambda only calls one method: `dataProvider::refreshAll`, not
  `() -> dataProvider.refreshAll()` (Sonar S1612). A method reference evaluates its receiver right away, so keep
  the lambda when the receiver is a field that is reassigned or not yet set at that point.
- **Test names name the method under test; `@DisplayName` says what is tested.** No long descriptive method
  names. With one test for a method, the test method is named like it (`description()`); with several, append a
  short distinction after an underscore (`dispatch_missingSupporter()`, `dispatch_sendFails()`). The full
  description goes into `@DisplayName("...")`; a single test for a method needs none when its name and body
  already make clear what is checked (e.g. `formatDate()`). For views and dialogs, the method under test is the entry point
  (`show`, `create`, `edit`) or the constructor (named after the class, e.g. `usersView_activeFilter()`).

### Null Safety (JSpecify + NullAway)

- Every package under `ch.mvurdorf.platform` (except generated `jooq/`) has a `package-info.java` with
  `@NullMarked`, so types are non-null by default. **A new package needs its own `package-info.java`.**
- Mark what can be null with `org.jspecify.annotations.Nullable`, written in type-use position:
  `private @Nullable String x;`, `Function<T, @Nullable String>`, `byte @Nullable [] data`. No other
  nullness annotation is allowed (no `@NotNull`, `@NonNull`, `@Nonnull`, jakarta/javax/Spring/JetBrains/Lombok variants).
  ArchUnit enforces this and that every package (main and test) has a `@NullMarked` `package-info.java`.
- NullAway runs as an Error Prone plugin in `maven-compiler-plugin` and **fails the build** on nullness errors.
  It checks main code only, not tests. Error Prone needs the `--add-exports` lines in `.mvn/jvm.config`.
- **Running the NullAway check:** `./mvnw -q compile` (exit code `0` = clean, nullness errors are printed as
  `[ERROR]` lines with file and line). The Vaadin Dev Loop (`.vaadin/vaadin-dev apply`) compiles with plain
  javac without the Error Prone plugin, so a successful `apply` does **not** mean NullAway passes — after
  changing nullness-relevant code, run the Maven compile once before committing.
- SonarQube Cloud also reads `@NullMarked` and flags what NullAway lets pass. Write code that satisfies both
  (see the `sonar-issues` skill to list a PR's findings):
  - **Values from outside are `@Nullable`:** a `@RequestParam(required = false)`, a `@OptionalParameter` route
    parameter, a `@ClientCallable` argument sent by the browser, and a nullable DB column read through jOOQ
    (the generated code is unannotated, so NullAway trusts it as non-null). Annotate the parameter and every
    method it is passed on to.
  - **No null checks on non-null values:** a `x == null` check on a non-`@Nullable` value is "always false"
    for Sonar (S2583/S2589). Either the value can be null (annotate it) or the check goes.
  - **Initialize every non-null field in the constructor**, directly or as a final field initializer
    (`private final Grid<X> grid = new Grid<>();`). Sonar (S2637) does not follow assignments in methods
    called from the constructor, nor `@SuppressWarnings("NullAway.Init")`. For dialogs, pass what `init()`
    needed into the constructor; for a value known only later (e.g. in `setParameter`), pass it as a method
    argument instead of keeping it in a field. Use `NullAway.Init` only where none of this works.
  - **Fallbacks inline:** Sonar does not know that `Objects.requireNonNullElse(x, y)` is non-null (S4449), so
    write `x != null ? x : y` when the result goes to a non-null parameter.

### Database

- Flyway migrations in `src/main/resources/db/migration/` (V1–V33+)
- jOOQ DSL is used directly in services; no Spring Data repositories
- Local DB: `postgresql://mvu:mvu@localhost:5432/mvu`

### Frontend

- Vaadin Flow handles routing and server-side rendering
- React components are used for interactive UI pieces
- Prettier config: single quotes, 120-char print width (`.prettierrc.json`)
- TypeScript strict mode enabled

### Infrastructure

- **Deployed on**: Heroku (`mvu` app)
- **Storage**: Google Cloud Storage (`mvurdorf-notenablage` bucket)
- **Auth**: Firebase Admin SDK
- **Email**: Spring Mail + MJML API for templated HTML emails
