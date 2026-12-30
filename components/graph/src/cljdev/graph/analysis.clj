(ns cljdev.graph.analysis
  "Static var references, grouped by the file that makes the reference."
  (:require [clojure.edn :as edn]
            [clojure.java.shell :as shell]
            [clojure.set :as set]))

(defn- add-definition
  [index {:keys [filename] ns-sym :ns var-name :name :as definition}]
  (assoc-in index [filename :definitions (symbol (str ns-sym) (str var-name))]
            (select-keys definition [:defined-by :filename :row :col])))

(defn- add-reference
  [index {:keys [filename from from-var to] var-name :name}]
  (if (and from-var (symbol? to) (not= to 'clojure.core))
    (update-in index [filename :dependencies (symbol (str from) (str from-var))]
               (fnil conj #{}) (symbol (str to) (str var-name)))
    index))

(defn- analyze
  [paths]
  (let [config {:output {:format :edn :analysis true :canonical-paths true}}
        {:keys [exit out err]} (apply shell/sh "clj-kondo" "--parallel" "--cache" "false"
                                      "--skip-lint" "--config" (pr-str config) "--lint" paths)
        {:keys [var-definitions var-usages namespace-definitions]}
        (when (zero? exit) (:analysis (edn/read-string out)))
        missing (set/difference (set paths) (into #{} (map :filename) namespace-definitions))]
    ;; An incomplete batch must never masquerade as a graph with no references.
    (when-not (and (vector? var-usages) (vector? var-definitions) (empty? missing))
      (throw (ex-info "Incomplete clj-kondo analysis" {:missing missing :exit exit :err err})))
    (reduce add-reference (reduce add-definition {} var-definitions) var-usages)))

(defn index-files
  "Adds :analysis to entries that lack it. Paths must be canonical."
  [files paths]
  ;; Bound the size of each EDN response. The full report for psi was 80 MB.
  (let [missing (into [] (remove #(contains? (get files %) :analysis)) paths)]
    (reduce (fn [indexed batch]
              (let [fresh (analyze batch)]
                (reduce (fn [result path]
                          (assoc-in result [path :analysis] (get fresh path {})))
                        indexed batch)))
            files (partition-all 100 missing))))
