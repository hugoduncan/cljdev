# CLJDEV-D2 Use Clojure 1.13.0-alpha12

Revision: 1

## Subject

The Clojure version that this project depends on.

## Alternatives

Unknown. Open question: was a stable Clojure release considered?

## Chosen alternative

`org.clojure/clojure` 1.13.0-alpha12, as a top-level dependency in `deps.edn`.

## Rationale

Unknown. Commit 54e19d4 records the choice but no reason. Open question: does the project need a 1.13 feature?

## Consequences

Expected: 1.13 features are available. An alpha release can change before the final release, so an upgrade can require source changes.
