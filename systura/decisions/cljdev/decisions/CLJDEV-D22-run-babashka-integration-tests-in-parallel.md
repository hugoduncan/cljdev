# CLJDEV-D22 Run Babashka Integration Tests in Parallel

Revision: 1

## Subject

How this repository runs `cljdev.cli.babashka-test`.

## Alternatives

- Run the tests in sequence.
- Run the tests in this namespace in parallel. Keep Polylith as the runner.

## Chosen alternative

Use `test-ns-hook` to run the tests in parallel. Each test owns its temporary Git project and Babashka REPL. Wait for the tests to finish before returning to the runner.

## Rationale

The user chose to overlap the independent REPL starts without changing the runner or the other tests.

## Consequences

Observed: the four tests took 0.80 to 0.85 seconds in three runs of `bb test`, down from 1.39 seconds in sequence.

Expected: peak resource use increases. New tests in this namespace must also be independent. The checker runs the whole namespace when it finds a test hook, even if it selected only one test.

## Relationships

- Related to: [CLJDEV-D21 — Run All Brick Tests Once](CLJDEV-D21-run-all-brick-tests-once.md)
