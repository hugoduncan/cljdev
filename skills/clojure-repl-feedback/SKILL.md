---
name: clojure-repl-feedback
description: Use cljdev check and a persistent REPL for short edit/test cycles when implementing, debugging, or refactoring Clojure code and tests.
---

# Clojure REPL Feedback

## Inner loop

1. Save one change. For a bug, start with a failing test when practical.
2. From the project root, run `bb cljdev check` (project task) or `cljdev check` (installed command). It reloads changes and runs relevant tests in the project REPL.
3. Read the verdict and warnings. Fix failures and repeat. Confirm the tests exercised the intended behaviour.

`NOTHING CHANGED` and `NO TESTS REACHED` don't verify the change. Run or add a focused test. For `TIMED OUT`, rerun the command to wait.

In the cljdev checkout itself, use `bb --config projects/cljdev/bb.edn -m cljdev.cli.main check`.

Only for setup: [Install cljdev as a project-local bb task](references/install-bb-task.md).

## Focused checks and fallback

Use the project's REPL, reload conventions and test runner when `cljdev` is unavailable or a specific test is needed. For simple, side-effect-free namespaces:

```clojure
(require 'example.core :reload)
(require 'example.core-test :reload)
(clojure.test/run-test-var #'example.core-test/g-test)
;; Or run the namespace: (clojure.test/run-tests 'example.core-test)
```

Don't call a `deftest` directly: that skips fixtures. Reload dependents after macro, protocol or type changes. Use project lifecycle functions for stateful components. Restart if stale definitions, retained instances or classpath changes prevent a reliable check.

## Outer loop

When the task looks complete, verify the saved files with the project's format, lint and commit checks and its full test suite in a fresh process. Run required builds or AOT checks. Static references can miss dynamic calls; an inner pass never replaces this gate. Report what passed, failed or could not be verified.
