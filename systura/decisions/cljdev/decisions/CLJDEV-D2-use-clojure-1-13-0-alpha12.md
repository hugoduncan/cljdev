# CLJDEV-D2 Use Clojure 1.13.0-alpha12

Revision: 2

## Subject

The Clojure version that this project depends on.

## Alternatives

None were weighed. The latest version was taken.

## Chosen alternative

`org.clojure/clojure` 1.13.0-alpha12, as a top-level dependency in `deps.edn`.

## Rationale

It was the latest version when the project was set up (commit 54e19d4). The choice is incidental: it was not made for a 1.13 feature or for alpha status. Source: the user, 2026-12-27.

## Consequences

Expected: the version can change without reconsidering a project goal. An alpha release can change before the final release, so an upgrade can require source changes.
