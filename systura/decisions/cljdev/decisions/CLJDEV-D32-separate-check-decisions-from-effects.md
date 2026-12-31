# CLJDEV-D32 Separate Check Decisions from Effects

Revision: 1

## Subject

Where cljdev decides which work a command needs.

## Alternatives

- Collect all inputs at command entry.
- Let each rule read the files or process state it needs.
- Have callers obtain facts when needed and pass them to decision functions.

## Chosen alternative

Callers manage resources and perform operations. Functions below them decide
what to do from explicit facts. Defer each decision until those facts are
available. Do not plan recovery before the operation that can fail.

For example, the project REPL knows whether it has a scan. Only an initial
selective check needs the Git diff. Selection specifies which files need
analysis. The caller obtains that analysis before selection uses it.

## Rationale

The user requested this separation. It avoids repeated work and makes rules
such as when to retry a load independent of process management.

## Consequences

Observed: an edit to the configuration during a test could hide the test
result. Discovery now uses the configuration read for the command. The next
command sees the edit.

Expected: more explicit inputs to decision functions. The REPL needs Git for
the first diff as well as for reading committed source.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D15 — Separate the Dependency Graph from Test Selection](CLJDEV-D15-separate-the-dependency-graph-from-test-selection.md)
