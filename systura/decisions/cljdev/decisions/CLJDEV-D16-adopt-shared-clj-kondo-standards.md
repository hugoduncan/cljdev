# CLJDEV-D16 Adopt Shared clj-kondo Standards

Revision: 1

## Subject

The rules that `bb code-lint` applies to this workspace.

## Alternatives

- Use clj-kondo's defaults alone.
- Include the shared rules with `#include` and no local rules.
- Load the shared rules with `:config-paths` and keep local exceptions separate.

## Chosen alternative

Copy `clojure/clj-kondo/clj-standards.edn` from `hugoduncan/project-tooling-setup`
(at `9b4de55`) to `.clj-kondo/clj-standards/config.edn` unchanged. Load it through
`:config-paths` in `.clj-kondo/config.edn`. Keep exceptions for recorded benchmark
tasks and fixtures in the latter file.

## Rationale

The user requested the shared rules. The [benchmark instructions](../../../../benchmarks/README.md)
require recorded tasks and fixtures to stay unchanged so that results remain comparable.
The agent chose local exceptions for the rules that flagged those files rather than
editing the benchmarks or excluding them from lint.

## Consequences

Replace only the shared file to update the standards. Both warnings and errors
block commits. The local exceptions also apply to new code in the affected
benchmark namespaces, but not to the rest of the workspace.

## Relationships

- Related to: [CLJDEV-D4 — Adopt Project Tooling Setup](CLJDEV-D4-adopt-project-tooling-setup.md)
