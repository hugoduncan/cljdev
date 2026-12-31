# CLJDEV-D33 Test Decisions Without Starting a Project

Revision: 1

## Subject

Test setup for the checker and CLI.

## Alternatives

- Exercise each rule through a temporary project.
- Use one configurable fixture for all projects.
- Test rules with data and use real resources to test their execution.

## Chosen alternative

Supply facts to test selection, retry, progress and configuration rules.
Check which tests the checker selects, not just how many. Keep real projects
for checks that must read files, reload namespaces or run a process.

Keep configuration tests outside the parallel Babashka test hook. Give each
integration test its own resources. Wait for the checker worker before cleanup.
Unload only namespaces that the project introduced.

## Rationale

The user requested less setup and fewer dependencies between tests. A test
of a selection rule needs a graph, not a running REPL. A test of reload must
still show that the selected tests ran against the edited files.

## Consequences

Observed: the old cleanup removed an unrelated namespace created during a
check. The regression test now verifies that this namespace survives.
If a worker does not stop within the cleanup limit, the test fails and leaves
the project intact. Tests of private decisions can need updates when their
input data changes.

## Relationships

- Related to: [CLJDEV-D22 — Run Babashka Integration Tests in Parallel](CLJDEV-D22-run-babashka-integration-tests-in-parallel.md)
- Related to: [CLJDEV-D32 — Separate Check Decisions from Effects](CLJDEV-D32-separate-check-decisions-from-effects.md)
