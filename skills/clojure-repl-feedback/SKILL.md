---
name: clojure-repl-feedback
description: Implement, debug, and refactor Clojure code using short edit/evaluate/test cycles in a persistent REPL. Use when changing Clojure source or tests, investigating failures, or validating behaviour in a project with a REPL or nREPL available.
---

# Clojure REPL Feedback

Minimize time from a source change to a reliable, actionable verdict.

## Setup

- Use the project's nREPL, evaluation tools, test runner, aliases, and reload conventions. Verify the REPL is connected to the intended project and has the required test dependencies.
- Keep the nREPL JVM running across iterations. If no connection is available, start a project REPL if practical; otherwise use the smallest available command-line check.
- Identify the observable behaviour to verify. For a bug, reproduce it with a failing test or expression before fixing it when feasible.

## Inner loop

Repeat until the intended behaviour is verified:

1. Make one small, coherent source or test change.
2. Evaluate the changed forms or reload their namespace from disk using the project's reload mechanism. Prefer evaluating saved source to copying implementations into the REPL.
3. Obtain the cheapest relevant verdict: compilation/evaluation errors first, a focused expression or assertion next, then the smallest relevant automated test.
4. Inspect actual values, exceptions, and test failures. Fix the cause and repeat before making unrelated changes.
5. Expand the test scope only when a change affects additional contracts or dependents.

For a simple, side-effect-free namespace, a typical focused cycle is:

```clojure
(require 'example.core :reload)
(require 'example.core-test :reload)
(clojure.test/run-tests 'example.core-test)
```

Individual `deftest` forms can be run by calling them as zero arg functions.

Prefer a project-supported single-test invocation when it is cheaper and preserves fixtures and reliable reporting. Use an expression or REPL assertion for exploration; persist important regression checks as tests.

`(source some/function)` shows the currently defined source of the function (may differ to the on-disk definition).

`(doc som/function)` shows a function's doc.

## REPL integrity

- Treat source files as authoritative. Persist every intended change; do not depend on REPL-only definitions, patches, or state.
- Reload affected dependents when macros, protocols, types, records, inlined code, or namespace contracts change. Refresh affected namespaces or restart the REPL when incremental evaluation cannot reproduce clean loading.
- Reset stateful components through project lifecycle functions. Avoid repeating top-level effects, retaining stale instances, or evaluating against live production resources.
- Do not suppress failures or weaken tests to obtain a passing verdict. Confirm that the intended tests actually ran and passed.

## Completion gate

After the inner loop succeeds:

1. Verify that all intended changes are on disk.
2. Run the project's relevant lint and automated test commands in a fresh process without REPL state. Run broader tests when required by the change or project policy.
3. Run production build, AOT compilation, or other configured checks when applicable.
4. Report exactly what passed, what failed, and what could not be verified.

Do not run the full suite, restart the JVM, or perform a production build after every small change unless the focused verdict is insufficient. Never substitute a successful REPL evaluation for the completion gate.
