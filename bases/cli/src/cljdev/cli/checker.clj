(ns cljdev.cli.checker
  "Sends the checker to a REPL, and asks it for checks.

   The namespaces get other names on the way. Without that, a project that uses
   clj-reload would share its state with the checker, and cljdev could not check
   itself."
  (:require [cljdev.cli.deadline :as time]
            [cljdev.nrepl-client.interface :as nrepl]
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
  [connection deadline path source]
  (let [{:keys [status err]} (nrepl/request connection (time/remaining deadline 30000)
                                            {"op"        "load-file"
                                             "file"      source
                                             "file-path" (str "cljdev/injected/" path)
                                             "file-name" (.getName (io/file path))})]
    (when (some #{"eval-error" "unknown-op" "error"} status)
      (throw (ex-info (str "The REPL could not load the checker.\n" err)
                      {:path path})))))

(defn- send-checker
  "Loads the checker in the REPL, unless this version of it is there."
  [connection deadline]
  (let [files   (sources)
        version (str (hash files))
        current (evaluate connection (time/remaining deadline 5000)
                          "(some-> (resolve 'cljdev.injected/version) deref)")]
    (when-not (= version (edn/read-string current))
      ;; Without this, clj-reload scans the classpath when it loads.
      (evaluate connection (time/remaining deadline 5000)
                (rename "(System/setProperty \"clj-reload.auto-init\" \"false\")"))
      (doseq [[path source] files]
        (load-source connection deadline path source))
      ;; clj-reload defaults to :clj alone. Change only the injected reader.
      (when (:bb? connection)
        (evaluate connection (time/remaining deadline 5000)
                  (rename "(alter-var-root #'clj-reload.util/reader-opts update :features conj :bb)")))
      (evaluate connection (time/remaining deadline 5000)
                (str "(do (intern (create-ns 'cljdev.injected) 'version "
                     (pr-str version) ") nil)")))))

(def ^:private response-grace-ms
  "Allow the checker to return progress after its own wait expires."
  5000)

(defn check
  "Runs a check with the time left after loading the checker."
  [connection deadline options]
  (send-checker connection deadline)
  (let [wait-ms (time/remaining deadline)
        request (assoc options :timeout-ms wait-ms)
        form (str "(binding [*print-length* nil *print-level* nil]"
                  " (pr-str (cljdev.injected.cljdev.checker.interface/check! "
                  (binding [*print-length* nil *print-level* nil] (pr-str request)) ")))")]
    ;; The checker keeps its own time limit, so silence after it is a fault.
    (edn/read-string {:default tagged-literal}
                     (edn/read-string (evaluate connection (min Integer/MAX_VALUE (+ wait-ms response-grace-ms)) form)))))
