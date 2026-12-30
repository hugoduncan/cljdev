(ns cljdev.checker.reload
  "Brings the loaded namespaces into agreement with the files on disk.

   clj-reload finds changes by modification time. That misses some changes, so this
   namespace says what must be reloaded and confirms that it was."
  (:require [clj-reload.core :as clj-reload]
            [cljdev.checker.source :as source]
            [clojure.string :as str])
  (:import (java.util.regex Pattern)))

(def ^:private repl-files
  "The :file metadata of a var that was defined at a REPL."
  #{"NO_SOURCE_PATH" "NO_SOURCE_FILE"})

(defn classpath-dirs
  "Returns the directories on the classpath of this process."
  []
  ;; With no :paths, bb can report [""], which file-seq would treat as the repository.
  (let [dirs (filterv (complement str/blank?) (clj-reload/classpath-dirs))]
    (when (and (System/getProperty "babashka.version") (empty? dirs))
      (throw (ex-info "Add source and test directories to :paths in bb.edn and restart the REPL." {})))
    dirs))

(defn init!
  "Makes clj-reload record the current state of the files in dirs."
  [dirs]
  ;; REPL sessions hold the user namespace, so it must not be replaced.
  (clj-reload/init {:dirs dirs :files source/file-pattern :no-reload '#{user} :output :verbose}))

(defn reloadable
  "Returns the syms that the project permits us to reload."
  [namespaces syms]
  (into #{}
        (remove #(or (= 'user %)
                     (get-in namespaces [% :meta :clj-reload/no-reload])))
        syms))

(defn- log-fn
  [warnings on-load]
  (fn [event & details]
    (cond
      (= "Loading" event)
      (on-load (first details))

      (str/includes? (str event) "exception during unload hook")
      (swap! warnings conj (str "An unload hook failed: "
                                (ex-message (first details)))))))

(defn- names-pattern
  [syms]
  (re-pattern (str/join "|" (mapv #(Pattern/quote (str %)) syms))))

(defn- reload-steps
  "Runs clj-reload once for each value of :only, until one fails."
  [log result onlys]
  (reduce (fn [result only]
            (let [{:keys [loaded failed exception]}
                  (clj-reload/reload {:only only :throw false :log-fn log})
                  result (update result :loaded into loaded)]
              (if failed
                (reduced (assoc result :failed failed :exception exception))
                result)))
          result
          onlys))

(defn- defined-at-repl?
  [sym]
  (boolean (some-> (find-ns sym)
                   ns-interns
                   vals
                   (->> (some #(repl-files (:file (meta %))))))))

(defn- missed
  "Returns the syms that still have the state from before the reload."
  [syms loaded-before {:keys [loaded]}]
  (let [loaded-now (loaded-libs)]
    (into []
          (remove #(or (loaded %)
                       (and (loaded-now %) (not (loaded-before %)))))
          syms)))

(defn reload!
  "Loads the syms and reloads what changed.
   Returns a map:
     :loaded      the set of namespaces that were loaded
     :failed      the namespace that did not load, if any
     :exception   why it did not load
     :warnings    a vector of strings

   Reloads all the loaded namespaces when everything? is true, when a namespace has
   vars that were defined at the REPL, or when clj-reload misses a change.
   Calls on-load with each namespace before it is loaded."
  [{:keys [namespaces syms everything? on-load]}]
  (let [warnings      (atom [])
        log           (log-fn warnings on-load)
        loaded-before (loaded-libs)
        selected      (names-pattern syms)
        thorough      [:loaded selected]
        repl-defined? (some defined-at-repl?
                            (reloadable namespaces (keys namespaces)))
        thorough?     (or everything? repl-defined?)
        result        (reload-steps log
                                    {:loaded #{}}
                                    (if thorough? thorough [selected]))
        result        (if (and (not thorough?)
                               (not (:failed result))
                               (seq (missed syms loaded-before result)))
                        (reload-steps log result thorough)
                        result)
        still-missed  (when-not (:failed result)
                        (missed syms loaded-before result))]
    (assoc result
           :warnings (cond-> @warnings
                       (seq still-missed)
                       (conj (str "Not reloaded: "
                                  (str/join ", " (sort still-missed))))))))
