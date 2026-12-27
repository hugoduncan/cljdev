# CLJDEV-D3 Start the Project REPL from an nrepl Alias

Revision: 1

## Subject

How psi starts the managed project REPL for this repository.

## Alternatives

- `clojure -M:run:dev:test-paths --nrepl`, the previous start command.
- `clojure -M:nrepl`, with an `:nrepl` alias in `deps.edn`.

Whether other REPL servers were considered is Unknown.

## Chosen alternative

`deps.edn` defines an `:nrepl` alias that adds `nrepl/nrepl` 1.8.0 and runs `nrepl.cmdline`. The psi project configuration starts the REPL with `clojure -M:nrepl`. Git ignores the generated `.nrepl-port` file.

## Rationale

The previous command used aliases that this project does not define. Clojure treated `--nrepl` as a script path and exited. Source: commit 91f0551.

## Consequences

Expected: the REPL starts with only what `deps.edn` defines, and nREPL stays out of the default dependencies. The alias adds no test paths or test dependencies, so tests outside `src` need a further change.
