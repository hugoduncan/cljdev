# CLJDEV-D15 Separate the Dependency Graph from Test Selection

Revision: 1

## Subject

Ownership of static dependency analysis and traversal in cljdev.

## Alternatives

- Keep the graph private to the checker.
- Make the graph a component that the checker and other tools can query.

## Chosen alternative

The `graph` component builds immutable graphs of var references from `clj-kondo` analysis and can also traverse namespace dependencies supplied by a caller. It indexes both directions. The checker decides which files to analyze, which tests to run and when to fall back to namespace selection.

## Rationale

The user asked for a graph independent of test selection. An agent can query one snapshot for callers, dependencies and likely impact while investigating a failure, instead of repeatedly reading source. This could reduce tokens per task; the effect has not been measured.

## Consequences

Expected: queries need neither loaded project namespaces nor a running checker. Keeping both directions costs memory. Callers must invalidate changed files, and static references do not establish runtime coverage.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D14 — Select the Nearest Tests for Each Changed Var](CLJDEV-D14-select-the-nearest-tests-for-each-changed-var.md)
