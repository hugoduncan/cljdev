---
name: clojure-repl-feedback
description: After each Clojure or Babashka code or test change, run `bb cljdev check` from the project root (or `cljdev check` if installed). For a failing test, run the check before and after the fix. Finish with `bb verify` if the project defines it, otherwise run the project's full checks.
---

# Clojure REPL Feedback

## Development loop

- **Bug:** Start with a failing test when practical. Run `bb cljdev check` before the fix and confirm the failure.
- **Edit:** Save one change. Run `bb cljdev check` from the project root. Read the verdict and warnings. Only selected tests run. Confirm they exercised the intended behaviour.
- **Finish:** Run `bb verify` from the project root. Fix failures, check each edit and repeat verification. Report what passed, failed or could not be verified.

Use `cljdev check` instead if installed. `verify` is a project task, not a cljdev command. If the task is absent, follow the project's verification instructions. Run format, lint and commit checks, the full suite in a fresh process and any required builds or AOT checks.

## Check results

- `NOTHING CHANGED` or `NO TESTS REACHED`: no test verified the edit. Run or add a focused test.
- `TIMED OUT`: repeat the command to wait for the result.
- A pass can miss dynamic calls. Even `bb cljdev test`, which runs all tests on the private REPL classpath, does not replace a fresh process.

## Other commands

- `bb cljdev test-gaps NAMESPACE` finds public functions without a direct test.
- `bb cljdev status` shows the private REPL's PID and log path. Use `bb cljdev restart` to discard state or `bb cljdev stop` to release it. Leave the developer's REPL alone.

See [Focused checks and fallback](references/focused-checks-and-fallback.md) for a specific test or when cljdev is unavailable. For setup and Babashka runtime selection, see [Install the project task](references/install-bb-task.md).
