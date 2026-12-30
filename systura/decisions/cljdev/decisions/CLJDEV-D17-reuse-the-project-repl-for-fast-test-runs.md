# CLJDEV-D17 Reuse the Project REPL for Fast Test Runs

Revision: 1

## Subject

Where cljdev runs tests after each edit in the inner loop.

## Alternatives

- Reuse the project's running REPL across edits.
- Start a fresh process for each check.

## Chosen alternative

cljdev reloads changes from disk and runs the selected tests in the same project REPL across checks. The files on disk remain authoritative.

## Rationale

Reusing the REPL avoids starting the JVM and loading the whole project after each edit. This choice concerns test execution, independently of how the developer starts a check.

Source: the user chose the REPL for fast test runs on 2026-12-29.

## Consequences

Expected: less time waiting for repeated checks. The first check still pays the startup cost if no REPL is running. State retained between checks can hide failures that a fresh process would reveal.

## Relationships

- Affects: [CLJDEV-Q2 — Elapsed Time per Task](../qualities/CLJDEV-Q2-elapsed-time-per-task.md)
- Related to: [CLJDEV-D7 — Treat Files on Disk as Authoritative](CLJDEV-D7-treat-files-on-disk-as-authoritative.md)
- Related to: [CLJDEV-D11 — Run the Inner Loop as a Shell Command](CLJDEV-D11-run-the-inner-loop-as-a-shell-command.md)
