(ns cljdev.graph.interface
  "Immutable dependency graphs.
   Var nodes are qualified symbols. An edge from a to b means that a refers
   to b, not necessarily that it calls b at runtime."
  (:require [cljdev.graph.analysis :as analysis]
            [clojure.java.io :as io]))

(defn from-dependencies
  "Builds a graph from node -> set of direct dependencies, e.g. namespace requires."
  [dependencies]
  {:dependencies dependencies
   :callers (reduce-kv (fn [index caller targets]
                         (reduce #(update %1 %2 (fnil conj #{}) caller) index targets))
                       {} dependencies)})

(defn reduce-analysis
  "Reduces batches of raw clj-kondo analysis for consumers that need call sites.
   Throws on syntax errors or incomplete batches. Scripts need not define a namespace."
  [f init paths]
  (reduce (fn [acc batch] (f acc (analysis/run-kondo batch true)))
          init (partition-all 100 paths)))

(defn index-files
  "Adds :analysis to the requested entries of a canonical path -> file map.
   Keep the entry for unchanged content; discard it when that file changes.
   Throws if clj-kondo cannot analyze every requested path."
  [files paths]
  (analysis/index-files files paths))

(defn from-files
  "Builds a var graph from indexed files. Throws if any entry lacks analysis."
  [files]
  (let [analyses (reduce-kv (fn [result path {:keys [analysis]}]
                              (if analysis
                                (conj result analysis)
                                (throw (ex-info "File not indexed" {:path path}))))
                            [] files)
        dependencies (reduce #(merge-with into %1 (:dependencies %2)) {} analyses)]
    (assoc (from-dependencies dependencies)
           :definitions (into {} (mapcat :definitions) analyses))))

(defn build
  "Analyzes Clojure source file paths with clj-kondo and returns a var graph.
   Throws if analysis is unavailable or a file has no namespace."
  [paths]
  (from-files (index-files {} (into #{} (map #(.getCanonicalPath (io/file %))) paths))))

(defn definition
  "Returns :defined-by, :filename, :row and :col for a known var, or nil."
  [graph sym]
  (get-in graph [:definitions sym]))

(defn callers
  "Returns the set of nodes that directly reference node."
  [graph node]
  (get-in graph [:callers node] #{}))

(defn dependencies
  "Returns the set of nodes directly referenced by node, excluding clojure.core."
  [graph node]
  (get-in graph [:dependencies node] #{}))

(defn- reduce-layers
  "Visit each node once at its shortest distance. Stop only after a complete layer."
  [edges roots f init]
  (loop [seen #{} layer (set roots) distance 0 result init]
    (if (empty? layer)
      result
      (let [step (f result layer distance)]
        (if (reduced? step)
          @step
          (let [visited (into seen layer)]
            (recur visited (into #{} (comp (mapcat edges) (remove visited)) layer)
                   (inc distance) step)))))))

(defn distances-by
  "Returns shortest distances from roots when successors depend on the traversal state."
  [successors roots]
  (reduce-layers successors roots
                 (fn [found layer distance]
                   (into found (map #(vector % distance)) layer))
                 {}))

(defn- edges
  [graph direction]
  (case direction
    :callers (:callers graph)
    :dependencies (:dependencies graph)))

(defn distances
  "Returns node -> shortest distance from any root, including roots at zero.
   Follow :callers for change impact or :dependencies for prerequisites."
  [graph direction roots]
  (distances-by (edges graph direction) roots))

(defn nearest
  "Returns all matches of pred at the first matching distance from roots.
   Returns #{} if none match. Direction is :callers or :dependencies."
  [graph direction roots pred]
  (reduce-layers (edges graph direction) roots
                 (fn [found layer _]
                   (let [matches (into #{} (filter pred) layer)]
                     (if (seq matches) (reduced matches) found)))
                 #{}))
