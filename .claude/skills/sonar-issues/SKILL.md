---
name: sonar-issues
description: List and fix the SonarQube Cloud findings (open issues, quality gate, security hotspots) of one mvu-platform pull request. Takes the pull request number as its argument, e.g. `/sonar-issues 15`. Use when asked to look at, analyse or address Sonar/SonarCloud issues of a PR or branch.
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
rule, message) and the security hotspots to review. **Check the analysed commit against the local `HEAD`**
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

Coverage below the gate (`new_coverage`) is not fixed by code changes to the flagged lines; mention it
rather than writing tests nobody asked for.

## 3. Verify

- `./mvnw -q compile` — NullAway must pass (the Vaadin dev loop does not run it).
- `./mvnw -q test -Dtest=ArchUnitTest -Dsurefire.failIfNoSpecifiedTests=false`, and the full
  `./mvnw verify` once at the end when many files changed.
- Sonar re-analyses only after a push; re-run the script then to confirm the issues are gone.

Report what was fixed, what was left and why — and that the result is unconfirmed by Sonar until the next analysis.
