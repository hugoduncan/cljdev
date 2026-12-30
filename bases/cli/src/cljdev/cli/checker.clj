(ns cljdev.cli.checker
  "Sends the checker to a REPL, and asks it for checks.

   The namespaces get other names on the way. Without that, a project that uses
   clj-reload would share its state with the checker, and cljdev could not check
   itself."
  (:require [cljdev.nrepl-client.interface :as nrepl]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]))

(def ^:private resources
  "The sources of the checker, in the sequence in which they must load."
  ["clj_reload/util.clj"
   "clj_reload/parse.clj"
   "clj_reload/keep.clj"
   "clj_reload/core.clj"
   "cljdev/graph/analysis.clj"
   "cljdev/graph/interface.clj"
   "cljdev/checker/text.clj"
   "cljdev/checker/source.clj"
   "cljdev/checker/selection.clj"
   "cljdev/checker/reload.clj"
   "cljdev/checker/test_run.clj"
   "cljdev/checker/core.clj"
   "cljdev/checker/interface.clj"])

(defn rename
  "Returns source with the checker's namespaces moved below cljdev.injected.
   Keeps keywords that projects use, such as :clj-reload/keep."
  [source]
  (str/replace source #"\b(clj-reload|cljdev\.checker|cljdev\.graph)\." "cljdev.injected.$1."))

(defn- sources
  []
  (mapv (fn [path]
          [path (rename (slurp (or (io/resource path)
                                   (throw (ex-info (str "Missing resource " path)
                                                   {:path path})))))])
        resources))

(defn- evaluate
  "Evaluates code and returns the string of its value. Throws when there is none."
  [connection timeout-ms code]
  (let [{:keys [value err]} (nrepl/request connection timeout-ms
                                           {"op" "eval" "code" code})]
    (or value
        (throw (ex-info (str "The REPL could not evaluate a request.\n" err)
                        {:code code})))))

(defn- load-source
  [connection path source]
  (let [{:keys [status err]} (nrepl/request connection 30000
                                            {"op"        "load-file"
                                             "file"      source
                                             "file-path" (str "cljdev/injected/" path)
                                             "file-name" (.getName (io/file path))})]
    (when (some #{"eval-error" "unknown-op" "error"} status)
      (throw (ex-info (str "The REPL could not load the checker.\n" err)
                      {:path path})))))

(defn- send-checker
  "Loads the checker in the REPL, unless this version of it is there."
  [connection]
  (let [files   (sources)
        version (str (hash files))
        current (evaluate connection 5000
                          "(some-> (resolve 'cljdev.injected/version) deref)")]
    (when-not (= version (edn/read-string current))
      ;; Without this, clj-reload scans the classpath when it loads.
      (evaluate connection 5000
                (rename "(System/setProperty \"clj-reload.auto-init\" \"false\")"))
      (doseq [[path source] files]
        (load-source connection path source))
      ;; clj-reload defaults to :clj alone. Change only the injected reader.
      (when (:bb? connection)
        (evaluate connection 5000
                  (rename "(alter-var-root #'clj-reload.util/reader-opts update :features conj :bb)")))
      (evaluate connection 5000
                (str "(do (intern (create-ns 'cljdev.injected) 'version "
                     (pr-str version) ") nil)")))))

(defn check
  "Runs a check in the REPL and returns its result."
  [connection {:keys [timeout-ms] :as options}]
  (send-checker connection)
  (let [form (rename (str "(binding [*print-length* nil *print-level* nil]"
                          " (pr-str (cljdev.checker.interface/check! "
                          (binding [*print-length* nil] (pr-str options)) ")))"))]
    ;; The checker keeps its own time limit, so silence after it is a fault.
    (edn/read-string {:default tagged-literal}
                     (edn/read-string (evaluate connection (+ timeout-ms 5000) form)))))
