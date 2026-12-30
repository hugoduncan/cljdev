# CLJDEV-D23 Run All Tests in the Project REPL

Revision: 1

## Subject

How to run the project tests between edits without starting a fresh process.

## Alternatives

- Run only the tests that `cljdev check` selects.
- Add `cljdev test` to run all tests in the same REPL.
- Use only the project's fresh-process test command for full runs.

## Chosen alternative

`cljdev test` starts or reuses the project REPL. It reloads saved changes and runs all `clojure.test` tests in the project classpath directories, even if no file changed. It shares the scan, failure history and timeout handling with `cljdev check`. A selective run cannot satisfy a request for all tests.

## Rationale

The user requested a full test run through the REPL to avoid repeated startup costs. A separate command keeps `check` selective and leaves the fresh-process test command unchanged.

## Consequences

Observed: in a copy of this repository, the first run took 3.59 seconds. Two further runs took 1.38 and 1.32 seconds. Each ran 39 tests in seven namespaces.

Expected: tests outside the REPL classpath cannot run. Retained state can hide failures. This command does not replace the outer loop.

## Relationships

- Depends on: [CLJDEV-D17@1 — Reuse the Project REPL for Fast Test Runs](CLJDEV-D17-reuse-the-project-repl-for-fast-test-runs.md)
- Related to: [CLJDEV-D10 — Limit the Time of an Inner Loop Check](CLJDEV-D10-limit-the-time-of-an-inner-loop-check.md)
- Related to: [CLJDEV-D18 — Enforce the Outer Loop with Pre-commit Checks](CLJDEV-D18-enforce-the-outer-loop-with-pre-commit-checks.md)
