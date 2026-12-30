# CLJDEV-D28 Restart on Startup Configuration Changes

Revision: 1

## Subject

When to replace a cljdev process after a manifest edit.

## Alternatives

- Warn when the manifest is newer than the process.
- Compare parsed startup inputs and restart automatically.

## Chosen alternative

On `start`, `check` and `test`, compare the selected runtime and a digest
of the parsed startup configuration with the process record. For JVM
Clojure use `deps.edn`. For Babashka use top-level classpath and dependency
settings in `bb.edn`, not task bodies. Restart on a difference. `status`
and `stop` do not need a valid configuration.

## Rationale

The user reported repeated warnings after a comment edit. A timestamp cannot
show whether startup inputs changed. The private REPL can be replaced without
interrupting the user's work. The record need not contain dependency credentials.

## Consequences

Observed: a comment edit kept the JVM PID. Changing the source paths started
a different JVM. A Babashka `test` found a newly added test directory.

Expected: edits to inactive JVM aliases can cause an extra restart. Use
`restart` for changes outside these inputs, such as compiled Java classes.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Depends on: [CLJDEV-D25@1 — Manage a Private REPL per Project](CLJDEV-D25-manage-a-private-repl-per-project.md)
- Related to: [CLJDEV-D26 — Select the Runtime in cljdev.edn](CLJDEV-D26-select-the-runtime-in-cljdev-edn.md)
