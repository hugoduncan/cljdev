# CLJDEV-D5 Use a Polylith Layout

Revision: 1

## Subject

The source layout of this repository.

## Alternatives

- A Polylith workspace.
- A single `src` directory, the previous layout. It contained no files.

## Chosen alternative

A Polylith workspace with the top namespace `cljdev`. Code goes in `components/`, `bases/` and `projects/`. The development project uses the `:dev` and `:test` aliases in the root `deps.edn`.

## Rationale

The guide that CLJDEV-D4 adopts prefers a Polylith layout for Clojure projects. The agent chose the top namespace and settings to match the user's other Polylith workspaces, such as `synthema`.

## Consequences

Expected: each new component or base must be added to the `:dev` and `:test` aliases. A change of top namespace is cheap only while there is no code.

## Relationships

- Depends on: [CLJDEV-D4@1 — Adopt Project Tooling Setup](CLJDEV-D4-adopt-project-tooling-setup.md)
