---
name: sonar-issues
description: List and fix the SonarQube Cloud findings (open issues, quality gate, security hotspots) of one mvu-platform pull request, and write tests when its new-code coverage is below the gate. Takes the pull request number as its argument, e.g. `/sonar-issues 15`. Use when asked to look at, analyse or address Sonar/SonarCloud issues of a PR or branch.
argument-hint: <pull-request-number>
---

# Sonar issues of pull request $ARGUMENTS

The project `sjucker_mvu-platform` is public on SonarQube Cloud, so its API needs no token.

## 1. Fetch the findings

Run from the project root:

```
python3 -I .claude/skills/sonar-issues/sonar_issues.py $ARGUMENTS
```

No argument given? Find the PR of the current branch with `gh pr view --json number -q .number`.

The script prints the analysed commit, the quality gate conditions, the open issues (file:line, severity,
rule, message) and the security hotspots to review. When the `new_coverage` condition fails, it also lists
the uncovered new lines and partly covered conditions per file, and how many more must be covered to pass. **Check the analysed commit against the local `HEAD`**
(the script warns when they differ): an older analysis has shifted line numbers and may list issues that are
already fixed, so read the code at each location before changing it. A rule's description is at
`https://rules.sonarsource.com/java/RSPEC-<number>` (e.g. `java:S2637` → `RSPEC-2637`).

## 2. Fix

Judge each finding against the code; do not silence it to make the count drop. Fixes follow the null safety
rules in `CLAUDE.md` — the common ones here:

| Rule | Meaning | Fix |
|---|---|---|
| S2583 / S2589 | null check on a value Sonar sees as non-null | if it can be null (request/route param, client input, nullable DB column), annotate it `@Nullable` along its path; otherwise remove the check |
| S2637 | non-null field not assigned in the constructor | initialize it in the constructor or as a final field initializer; drop the field if a method argument does |
| S4449 | possibly-null value passed to a non-null parameter | make the value non-null (`x != null ? x : y`, not `requireNonNullElse`) or annotate the parameter |
| S1117 | local variable hides a field | rename the local |
| S1068 | unused private field | remove it |
| S1612 | lambda that only calls one method | use a method reference (see Code Style in `CLAUDE.md`) |

## 3. Raise coverage when the gate fails

`new_coverage` counts only the lines and conditions the PR added or changed, measured by JaCoCo in
`./mvnw verify`. When it is below the threshold, write tests until the new code reaches it — not by deleting or
excluding code, and not by tests that only execute lines without asserting anything.

- Start with the files that have the most uncovered new lines, and with logic (services, DTO methods,
  validation, endpoints) before pure layout code. Read the code at each listed line: the analysis may be older
  than `HEAD`.
- Put tests next to the existing ones in `src/test/java/ch/mvurdorf/platform/<feature>/` and follow their style:
  - plain unit tests with Mockito for services and DTOs (e.g. `SupporterDtoTest`);
  - dialogs and views without a browser: `UI.setCurrent(new UI())`, construct the component with mocked
    services, find fields/buttons in its tree and drive them (e.g. `VouchersDialogTest`, `SupporterViewTest`);
  - code that needs the database: extend `AbstractIntegrationTest` (Testcontainers Postgres, needs Docker) and
    build the service from `jooqDsl` (e.g. `EventsServiceIntegrationTest`).
  - every test package needs a `@NullMarked` `package-info.java` (ArchUnit checks it; a package that also exists
    in `src/main/java` gets it from there).
  - name tests after the method under test, with a `@DisplayName` where the name alone does not say what is
    checked (Code Style in `CLAUDE.md`).
- Assert observable behaviour (returned values, service calls, notifications, field state) — including the
  branches behind the partly covered conditions.
- Check the result before pushing: run `./mvnw verify`, then
  `python3 -I .claude/skills/sonar-issues/sonar_issues.py --local-coverage` — it estimates the new-code coverage
  from `target/site/jacoco/jacoco.xml` for the lines added since `origin/main` (pass another base ref if the PR
  targets a different branch) and lists what is still uncovered. Stop once it is above the threshold.
- If some new code cannot sensibly be tested (e.g. it only wires Vaadin layout), say so in the report rather
  than writing hollow tests for it.

## 4. Verify

- `./mvnw -q compile` — NullAway must pass (the Vaadin dev loop does not run it).
- `./mvnw -q test -Dtest=ArchUnitTest -Dsurefire.failIfNoSpecifiedTests=false`, and the full
  `./mvnw verify` once at the end when many files changed or tests were added.
- Sonar re-analyses only after a push; re-run the script then to confirm the issues are gone.

Report what was fixed, which tests were added and the local coverage estimate, what was left and why — and that the result is unconfirmed by Sonar until the next analysis.
