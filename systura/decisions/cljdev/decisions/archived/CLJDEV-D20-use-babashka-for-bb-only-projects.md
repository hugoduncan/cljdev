# CLJDEV-D20 Use Babashka for bb-only Projects

Revision: 2

## Subject

Which runtime `cljdev check` starts when there is no running project REPL.

## Alternatives

- Require JVM Clojure for every project.
- Choose the runtime from the project files.
- Require a runtime option on the command line.

## Chosen alternative

Keep the existing `deps.edn` discovery first, even when `bb.edn` defines a
Babashka task in the same project. If there is no `deps.edn` in the search,
start Babashka at the outermost `bb.edn`. Reuse a running project nREPL
before applying either startup rule.

## Rationale

The user requested native Babashka support. JVM projects already install the
command as a `bb.edn` task. They should not switch runtimes as a result.

## Consequences

Observed with Babashka 1.13.232: the same injected checker and clj-reload
can reload `.bb` namespaces and rerun just the affected `clojure.test` tests.
The injected reader needs the `:bb` feature to find conditional dependencies.

Expected: Babashka projects need source and test directories on the REPL
classpath. Starting the server does not run a project's test task.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Depends on: [CLJDEV-D12@1 — Send the Checker to the Project REPL](../CLJDEV-D12-send-the-checker-to-the-project-repl.md)
- Depends on: [CLJDEV-D17@1 — Reuse the Project REPL for Fast Test Runs](../CLJDEV-D17-reuse-the-project-repl-for-fast-test-runs.md)
