---
name: clojure-repl-feedback
description: Use cljdev check and a persistent REPL for short edit/test cycles when implementing, debugging, or refactoring Clojure code and tests.
---

# Clojure REPL Feedback

## Inner loop

1. Identify the behaviour to verify. For a bug, reproduce it with a failing test or expression when feasible.
2. Save one coherent change to disk. Files are authoritative; REPL-only definitions can disappear.
3. From the project root, run `cljdev check` after the edit, in the same shell request when practical. In the cljdev checkout, run this without installing it:

   ```sh
   bb --config projects/cljdev/bb.edn -m cljdev.cli.main check
   ```

4. Read the verdict and warnings. Fix the cause and repeat. Don't manually reload or run the full suite before each check.

The command reuses the project's nREPL or starts one. It reloads changed namespaces and dependents. With `clj-kondo`, it follows references back from **each changed var** to the nearest layer of `deftest` vars and runs their union. An edited test selects itself. If analysis is unavailable or inconclusive, it runs affected test namespaces instead. Failed and blocked tests are retried.

| Verdict | Next step |
|---|---|
| `PASSED` (0) | Only the selected tests passed. Check that they exercised the intended behaviour. |
| `NOTHING CHANGED` (0) | No new tests ran. To reproduce a failure on a clean checkout, run the target test explicitly. |
| `UNREADABLE`, `LOAD FAILED`, `FAILED` (1) | Start with the reported location, cause or assertion. Don't rely on old REPL values after a load failure. |
| `TIMED OUT` (1) | The check continues. Run the command again to wait. For slow checks use `cljdev check --timeout 60` (default 20 seconds) with a longer shell timeout. |
| `NO TESTS REACHED` (2) | Not a pass. Check the test classpath, then run or add a relevant test if needed. |
| Cannot check (3) | Follow the diagnostic. If the checker is unavailable, use the fallback below. |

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
