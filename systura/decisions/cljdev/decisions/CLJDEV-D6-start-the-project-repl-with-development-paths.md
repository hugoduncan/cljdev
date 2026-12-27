# CLJDEV-D6 Start the Project REPL with Development Paths

Revision: 1

## Subject

How psi starts the managed project REPL for this repository.

## Alternatives

- `clojure -M:nrepl`, the choice in CLJDEV-D3.
- `clojure -M:dev:test:nrepl`.

## Chosen alternative

The psi project configuration starts the REPL with `clojure -M:dev:test:nrepl`. As before, the `:nrepl` alias in `deps.edn` adds `nrepl/nrepl` 1.8.0 and runs `nrepl.cmdline`, and Git ignores the generated `.nrepl-port` file.

## Rationale

In the Polylith layout, only the `:dev` and `:test` aliases put components and their tests on the classpath. With `:nrepl` alone, the REPL could not load them.

## Consequences

Expected: the REPL can load all components and tests that the aliases list. nREPL stays out of the default dependencies.

## Relationships

- Depends on: [CLJDEV-D5@1 — Use a Polylith Layout](CLJDEV-D5-use-a-polylith-layout.md)
- Replaces: [CLJDEV-D3 — Start the Project REPL from an nrepl Alias](archived/CLJDEV-D3-start-the-project-repl-from-an-nrepl-alias.md)
