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

(defn run-kondo
  "Returns clj-kondo analysis for a batch.
   With --skip-lint malformed source can return partial definitions."
  [paths check-syntax?]
  (let [config {:output {:format :edn :analysis true :canonical-paths true}}
        args (cond-> ["clj-kondo" "--parallel" "--cache" "false"]
               (not check-syntax?) (conj "--skip-lint")
               true (conj "--config" (pr-str config) "--lint"))
        {:keys [exit out err]} (apply shell/sh (into args paths))
        ;; Lint warnings and errors have nonzero exits even with complete analysis.
        {:keys [analysis findings summary]} (when (seq out) (edn/read-string out))
        {:keys [var-definitions var-usages namespace-definitions]} analysis]
    (when-let [problem (some #(when (= :syntax (:type %)) %) findings)]
      (throw (ex-info (str (:filename problem) ":" (:row problem) " " (:message problem)) problem)))
    (when-not (and (if check-syntax? (#{0 2 3} exit) (zero? exit))
                   (vector? var-usages) (vector? var-definitions) (vector? namespace-definitions)
                   (or (not check-syntax?) (= (count paths) (:files summary))))
      (throw (ex-info (str "Incomplete clj-kondo analysis. " err) {:exit exit})))
    analysis))

(defn- analyze
  [paths]
  (let [{:keys [var-definitions var-usages namespace-definitions]} (run-kondo paths false)
        missing (set/difference (set paths) (into #{} (map :filename) namespace-definitions))]
    ;; An incomplete batch must never masquerade as a graph with no references.
    (when (seq missing)
      (throw (ex-info "Incomplete clj-kondo analysis" {:missing missing})))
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
