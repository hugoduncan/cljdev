# CLJDEV-D21 Run All Brick Tests Once

Revision: 1

## Subject

Which tests `bb test` runs in this repository.

## Alternatives

- Run `poly test`. This selects affected bricks and excludes the development project.
- Run `poly test :all-bricks :dev`. This tests shared bricks twice, once on each project classpath.
- Run `poly test :all-bricks project:dev`. This tests all bricks once.

## Chosen alternative

Run `poly test :all-bricks project:dev`.

## Rationale

The user agreed to run each test once to reduce elapsed time. The development project includes all bricks, including the two benchmark components that plain `poly test` omits.

## Consequences

Observed: `bb test` ran 37 tests in 4.56 seconds instead of 67 test executions in 7.25 seconds on the same machine.

Expected: a dependency available only in development can hide a problem with the `cljdev` classpath. Use `poly test :all-bricks :dev` to check both classpaths.

## Relationships

- Depends on: [CLJDEV-D5@1 — Use a Polylith Layout](CLJDEV-D5-use-a-polylith-layout.md)
