# CLJDEV-D14 Select the Nearest Tests for Each Changed Var

Revision: 1

## Subject

Which tests `cljdev check` runs in the inner loop. The selection does not narrow the set of namespaces to reload or the outer loop's tests.

## Alternatives

- Run every test in every dependent namespace.
- Use only the nearest test namespaces by `require` distance.
- Follow var references, stopping at the first layer with tests for each changed var, or following each branch separately until it reaches a test.

## Chosen alternative

For each changed var separately, follow references backwards. Take all tests at the first distance with any tests. An edited test has distance zero. Run the union once, including earlier failures and blocked tests. Use namespace dependencies when static analysis cannot account for a change.

## Rationale

The user proposed static analysis with namespace fallback and agreed to the nearest-layer rule. A direct test of one changed function should not hide the indirect tests of another. Following all branches through shared infrastructure can make the quick check as broad as a full run.

This addresses CLJDEV-R2 by aiming to reduce repeat requests for slow checks and the output of unrelated failures. A reduction in tokens per task has not been measured.

## Consequences

Expected: `clj-kondo` can find references through helpers and interface functions. References are not runtime coverage. An indirect test can expose a failure that a closer test misses. The outer loop still needs all the tests.

Observed in a copy of psi: editing the docstring of `psi.session-state.state/append-journal-entry-root-update` selected one test. The first check took 16.9 seconds and reverting the edit took 5.5 seconds. Both reloaded 413 namespaces. The earlier namespace-based trial on the same namespace ran 1,994 tests.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Affects: [CLJDEV-Q2 — Elapsed Time per Task](../qualities/CLJDEV-Q2-elapsed-time-per-task.md)
