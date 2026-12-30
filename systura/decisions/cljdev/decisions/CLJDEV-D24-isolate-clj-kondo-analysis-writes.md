# CLJDEV-D24 Isolate clj-kondo Analysis Writes

Revision: 1

## Subject

The configuration directory that `check` and `test-gaps` give to clj-kondo.

## Alternatives

- Use the project directory with `--cache false`.
- Use an empty temporary directory.
- Use a temporary copy of the project configuration.

## Chosen alternative

For each analysis batch, copy the nearest `.clj-kondo` directory except for
`.cache` to a temporary directory. If there is no configuration, start with
an empty directory. Pass it as `--config-dir` and delete it after the run.

## Rationale

With `--cache false`, clj-kondo 2026.12.07 still wrote inline configuration
and macro hooks in the test project. An agent could commit these files by
mistake. An empty directory would omit project rules and hooks that change
which calls the graph contains.

## Consequences

Observed: both analysis modes used the project rules and left the original
files unchanged in the graph regression test.

Expected: copying costs more for projects with many imported rules. Relative
paths that point outside `.clj-kondo` may no longer resolve from the copy.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D15 — Separate the Dependency Graph from Test Selection](CLJDEV-D15-separate-the-dependency-graph-from-test-selection.md)
