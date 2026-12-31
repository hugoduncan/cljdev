---
name: clojure-repl-feedback
description: After each Clojure or Babashka code or test change, run `bb cljdev check` from the project root before the full test suite. Use `cljdev check` if installed instead. For a failing test, run the check before and after the fix.
---

# Clojure REPL Feedback

## Inner loop

1. Save one change. For a bug, start with a failing test when practical.
2. From the project root, run `bb cljdev check` (project task) or `cljdev check` (installed command). It reloads changes and runs relevant tests in the project REPL.
3. Read the verdict and warnings. Fix failures and repeat. Confirm the tests exercised the intended behaviour.

For Babashka projects, put source and test directories in `:paths` in `bb.edn`. The same command checks `.bb`, `.clj` and `.cljc` namespaces. If both `deps.edn` and `bb.edn` exist, startup defaults to JVM Clojure. For a Babashka library, keep `deps.edn` and set `:runtime :bb` in the project’s `cljdev.edn`.

`check` and `test` share a private REPL. Use `bb cljdev status` to see its PID and log path. Use `bb cljdev restart` to discard state or `bb cljdev stop` to release it. Leave the developer’s REPL alone.

`NOTHING CHANGED` and `NO TESTS REACHED` don't verify the change. Run or add a focused test. For `TIMED OUT`, rerun the command to wait.

Run `bb cljdev test` to run all project tests on the REPL classpath, even without an edit. This does not replace the fresh-process run.

Run `bb cljdev test-gaps NAMESPACE` to find public functions without a direct test.

If `cljdev` is unavailable or you need to run a specific test, see [Focused checks and fallback](references/focused-checks-and-fallback.md).

Only for setup: [Install cljdev as a project-local bb task](references/install-bb-task.md).

## Outer loop

When the task looks complete, verify the saved files with the project's format, lint and commit checks and its full test suite in a fresh process. Run required builds or AOT checks. Static references can miss dynamic calls; an inner pass never replaces this gate. Report what passed, failed or could not be verified.
