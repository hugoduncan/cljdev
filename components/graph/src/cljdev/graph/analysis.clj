(ns cljdev.graph.analysis
  "Static var references, grouped by the file that makes the reference."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.set :as set])
  (:import (java.io File)
           (java.nio.file Files FileVisitOption)
           (java.nio.file.attribute FileAttribute)))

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

(defn- project-config
  []
  ;; Match clj-kondo's search from the subprocess working directory.
  (loop [dir (.getCanonicalFile (io/file (or shell/*sh-dir* ".")))]
    (when dir
      (let [config (io/file dir ".clj-kondo")]
        (if (.exists config)
          config
          (recur (.getParentFile dir)))))))

(defn- copy-config!
  [^File source target]
  ;; Copy link targets, not links through which clj-kondo could write back.
  (with-open [entries (Files/newDirectoryStream (.toPath source))]
    (doseq [entry entries
            :when (not= ".cache" (str (.getFileName entry)))]
      (with-open [paths (Files/walk entry (into-array FileVisitOption [FileVisitOption/FOLLOW_LINKS]))]
        (doseq [path (iterator-seq (.iterator paths))
                :when (.isFile (.toFile path))]
          (let [file (io/file target (str (.relativize (.toPath source) path)))]
            (io/make-parents file)
            (io/copy (.toFile path) file)))))))

(defn- invoke-kondo
  [paths check-syntax?]
  ;; --cache false does not prevent writes of inline configs and macro hooks.
  (let [dir (.toFile (Files/createTempDirectory "cljdev-kondo" (into-array FileAttribute [])))
        config {:output {:format :edn :analysis true :canonical-paths true}}
        args (cond-> ["clj-kondo" "--parallel" "--cache" "false" "--config-dir" (str dir)]
               (not check-syntax?) (conj "--skip-lint")
               true (conj "--config" (pr-str config) "--lint"))]
    (try
      (when-let [source (project-config)]
        (copy-config! source dir))
      (apply shell/sh (into args paths))
      (finally
        (run! io/delete-file (reverse (file-seq dir)))))))

(defn run-kondo
  "Returns clj-kondo analysis for a batch.
   With --skip-lint malformed source can return partial definitions."
  [paths check-syntax?]
  (let [{:keys [exit out err]} (invoke-kondo paths check-syntax?)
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
