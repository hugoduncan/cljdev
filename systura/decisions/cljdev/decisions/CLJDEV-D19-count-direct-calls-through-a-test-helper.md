# CLJDEV-D19 Count Direct Calls Through a Test Helper

Revision: 1

## Subject

What counts as a direct test when listing public functions in a namespace that lack one. This does not change how `cljdev check` selects tests.

## Alternatives

- Count any reference from a test.
- Require a call in the test itself.
- Also accept a direct call through a helper in the test namespace.

## Chosen alternative

Count a `deftest` that calls the function itself or directly calls a helper in the test's namespace that in turn directly calls the function. A call through another production function is indirect.

A reference alone, including a `with-redefs` binding target, does not count. Exclude a call path if it calls a replacement for the helper or the function under test. Redefining an unrelated dependency does not disqualify the path. One qualifying path is enough, even if another test replaces the function.

## Rationale

The user proposed allowing a test helper but excluding redefinition targets. For example, `lines-test` calls `invoice-of` to supply standard inputs to `invoice`. Extracting that setup should not create a test gap. Replacing `invoice` prevents the test from exercising its implementation.

## Consequences

Expected: an agent can skip investigating gaps caused solely by test setup. Static calls do not prove execution or assertion quality.

Observed: clj-kondo v2026.12.07 reported `:arity` for a direct call but not for the same var as a `with-redefs` target. A call inside the redefinition still had `:arity`. The current reference graph alone cannot distinguish these cases.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D14 — Select the Nearest Tests for Each Changed Var](CLJDEV-D14-select-the-nearest-tests-for-each-changed-var.md)
