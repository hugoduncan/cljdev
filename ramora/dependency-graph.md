# Querying dependencies

Use `cljdev.graph.interface` from a `clojure -M:dev` REPL. Building a var graph
runs `clj-kondo` on the given files without loading their namespaces. Keep the
result and query it without reading the files again.

```clojure
(require '[cljdev.graph.interface :as graph])

(def g (graph/build ["components/checker/src/cljdev/checker/selection.clj"
                     "components/graph/src/cljdev/graph/interface.clj"]))

(graph/callers g 'cljdev.graph.interface/definition)
;; => #{cljdev.checker.selection/nearest-tests}

(graph/dependencies g 'cljdev.checker.selection/nearest-tests)
;; => #{cljdev.graph.interface/definition cljdev.graph.interface/nearest}

;; Estimate impact: each reachable var and its shortest distance from a change.
(graph/distances g :callers '[cljdev.graph.interface/definition])

;; Trace dependencies from a failure, then locate a definition on disk.
(graph/distances g :dependencies '[cljdev.checker.selection/narrow])
(graph/definition g 'cljdev.checker.selection/nearest-tests)
```

`nearest` takes the same arguments as `distances` plus a predicate on nodes.
It returns every match at the first matching distance, including zero. For
namespace queries, use `from-dependencies` with a map of namespace symbols to
sets of required namespace symbols instead of `build`.

A caller is a static reference from a var, not necessarily a function call.
The graph excludes `clojure.core` references. It can name dependencies outside
the input files, but cannot report definitions or outgoing references from
those files. Include test files to see their references. Dynamic calls can be
missed. Missing analysis throws rather than returning an empty graph.

After edits, build a new snapshot. For incremental use, `index-files` takes a
map of canonical paths to file entries (initially `{}`) and the canonical paths
to analyze. Drop deleted entries and remove `:analysis` from changed entries
before indexing again. Pass the indexed entries of interest to `from-files`.
