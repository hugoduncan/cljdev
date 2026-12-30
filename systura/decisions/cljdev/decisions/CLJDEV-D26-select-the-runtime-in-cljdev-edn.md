# CLJDEV-D26 Select the Runtime in cljdev.edn

Revision: 1

## Subject

Runtime selection for the cljdev REPL and for `test-gaps`.

## Alternatives

- Infer the runtime from the project files alone.
- Pass a command option on each run.
- Set the runtime once per project.

## Chosen alternative

Read optional `:runtime :bb` or `:runtime :jvm` from `cljdev.edn` at the
project root. Require `bb.edn` to start Babashka and `deps.edn` to start
JVM Clojure. Keep the existing search for the outermost `deps.edn`, then
`bb.edn`. By default, prefer the JVM when both exist. Include `.bb` files
in Git discovery for Babashka only. Replace the managed REPL if the selected
runtime changes.

## Rationale

Babashka libraries need `deps.edn` for installation. JVM projects also use
`bb.edn` to install the command. The user requested an explicit setting so
an agent need not infer or specify the runtime on every invocation.

## Consequences

Observed: the library test kept both manifests, found a `.bb` test without a
REPL and ran it on Babashka. Expected: projects that need the override must
maintain an additional file.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Depends on: [CLJDEV-D25@1 — Manage a Private REPL per Project](CLJDEV-D25-manage-a-private-repl-per-project.md)
- Replaces: [CLJDEV-D20 — Use Babashka for bb-only Projects](archived/CLJDEV-D20-use-babashka-for-bb-only-projects.md)
