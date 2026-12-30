# CLJDEV-D18 Enforce the Outer Loop with Pre-commit Checks

Revision: 1

## Subject

When a project using cljdev must pass the outer development loop.

## Alternatives

- Require the outer loop to pass before commit.
- Leave it to the developer to run the outer loop.

## Chosen alternative

Pre-commit checks block the commit if the outer loop fails. Passing the selected tests in the REPL is not enough. The outer loop includes formatting and lint checks and runs the full test suite in a fresh process.

## Rationale

The inner loop can miss a dependency or retain state between checks. Enforcing the outer loop at commit time catches failures without running the full suite after every edit.

Source: the user chose pre-commit enforcement on 2026-12-29.

## Consequences

Expected: commits take longer, but a developer cannot accidentally skip the full test run when the hooks are installed and enabled.

Observed on 2026-12-29: this repository's pre-commit hooks check formatting, lint, links and basic file properties. They do not yet run the full test suite.

## Relationships

- Related to: [CLJDEV-D4 — Adopt Project Tooling Setup](CLJDEV-D4-adopt-project-tooling-setup.md)
- Related to: [CLJDEV-D8 — Fix Formatting and Lint in the Outer Loop](CLJDEV-D8-fix-formatting-and-lint-in-the-outer-loop.md)
- Related to: [CLJDEV-D9 — Warn When No Tests Reach a Change](CLJDEV-D9-warn-when-no-tests-reach-a-change.md)
- Related to: [CLJDEV-D17 — Reuse the Project REPL for Fast Test Runs](CLJDEV-D17-reuse-the-project-repl-for-fast-test-runs.md)
