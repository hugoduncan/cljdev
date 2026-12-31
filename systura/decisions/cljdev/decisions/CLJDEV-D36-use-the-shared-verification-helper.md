# CLJDEV-D36 Use the Shared Verification Helper

Revision: 1

## Subject

How this repository runs `bb verify` and reports the result.

## Alternatives

- Keep the local loop over commands.
- Run the commands with the shared helper and print all output.
- Use the shared helper for execution and keep the summaries local.

## Chosen alternative

Use `hugoduncan.bb-task-lib.verify/run` to run formatting, commit checks
and tests in order. The helper reports failures and skipped checks. Keep
knowledge of pre-commit progress and Polylith test totals in this project.
Leave the output of the standalone commands unchanged.

## Rationale

The user requested the shared helper and concise output. The helper can
condense repeated identical lines, but cannot sum the counts from different
test namespaces. In the [development loop trial](../../../../benchmarks/loops-2026-12-31/results.md),
agents mistook the last namespace's count for the whole suite.

## Consequences

This project must still recognise the test runner's output. The helper
adds a status line per step. Other projects do not have to use this helper.

## Relationships

- Related to: [CLJDEV-D34 — Let the Project Define bb verify](CLJDEV-D34-let-the-project-define-bb-verify.md)
- Related to: [CLJDEV-D35 — Report What to Do After a Check](CLJDEV-D35-report-what-to-do-after-a-check.md)
