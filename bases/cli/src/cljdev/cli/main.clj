(ns cljdev.cli.main
  "The cljdev command."
  (:require [cljdev.cli.checker :as checker]
            [cljdev.cli.gaps :as gaps]
            [cljdev.cli.project :as project]
            [cljdev.cli.render :as render]
            [cljdev.nrepl-client.interface :as nrepl]
            [clojure.java.io :as io]
            [clojure.string :as str]))

(def ^:private usage
  "Usage: cljdev check [--timeout SECONDS]
       cljdev test [--timeout SECONDS]
       cljdev test-gaps NAMESPACE

test-gaps lists public functions without a direct test. Requires clj-kondo.
No REPL or test run. Exits 0 even if there are gaps, 3 on error.

check reloads changed code in the project REPL (starting one if necessary).
Runs the nearest tests for each changed var using clj-kondo, or the affected
namespaces' tests when analysis is unavailable or inconclusive.

test reloads changes and runs all clojure.test tests on the project REPL's
classpath, even when nothing changed. It starts the REPL if necessary.

  --timeout SECONDS   time limit, 20 by default. Keep it shorter than the
                      timeout of the tool that runs this command.

check and test exit codes:
  0  passed, or nothing changed
  1  a file is unreadable, a load failed, a test failed, or time ran out
  2  no tests ran
  3  the check could not run")

(defn parse-args
  "Returns a command with its options for args, or {:error message}."
  [args]
  (let [[command & options] args
        [option seconds & more] options
        timeout (some-> seconds parse-long)]
    (cond
      (or (empty? args) (some #{"--help" "-h" "help"} args)) {:command :help}
      (= "test-gaps" command)
      (if (and (= 1 (count options)) (not (str/blank? option))
               (not (re-find #"^-|[\s/:]" option)))
        {:command :test-gaps :namespace (symbol option)}
        {:error "Expected test-gaps NAMESPACE"})
      (not (#{"check" "test"} command)) {:error (str "Unknown command: " command)}
      (empty? options)        {:command (keyword command) :timeout-ms 20000}
      (and (= "--timeout" option) timeout (pos? timeout) (empty? more))
      {:command (keyword command) :timeout-ms (* 1000 timeout)}
      :else {:error (str "Invalid options: " (str/join " " options))})))

(defn- cannot-run
  [message]
  {:text message :exit 3})

(defn- stale-classpath
  "Returns a warning when the project config is newer than the REPL."
  [{:keys [dir started bb?]}]
  (let [config (if bb? "bb.edn" "deps.edn")]
    (when (and started (< started (.lastModified (io/file dir config))))
      (str config " changed after the REPL started. Restart the REPL to use the change."))))

(defn- outside-classpath
  "Warns about test files outside the classpath on full runs or when no tests ran."
  [{:keys [dir bb?]} {:keys [result dirs selection]}]
  (when (or (= :all selection) (= :no-tests result))
    (when-let [paths (seq (project/tests-outside dir dirs bb?))]
      (str "The REPL cannot see " (count paths) " test files, such as " (first paths)
           (if bb?
             ". Add the test directories to :paths in bb.edn and restart the REPL."
             ". Start it with the aliases that add the test directories.")))))

(defn- check-with
  "Checks with the REPL of connection. Returns the result with all its warnings."
  [connection {:keys [all?] :as options}]
  (try
    (let [{:keys [dir ours?]} connection
          result (checker/check connection
                                (cond-> options
                                  (not all?) (assoc :git-changed (project/git-changed dir))
                                  ;; We can restart this REPL, so do not wait long.
                                  ours? (assoc :cancel-ms 2000)))]
      (update result :warnings concat
              (into [] (keep identity) [(stale-classpath connection)
                                        (outside-classpath connection result)])))
    (finally
      (nrepl/close connection))))

(defn- output
  [dir result note]
  {:text (str note (render/render dir result))
   :exit (render/exit-code result)})

(defn- start-and-check
  [dir root deadline-ms options note]
  (let [{:keys [connection log]} (project/start root deadline-ms)]
    (if connection
      (output dir
              (check-with connection (assoc options :timeout-ms
                                            (max 5000 (- deadline-ms (System/currentTimeMillis)))))
              note)
      (cannot-run (str "The REPL did not start in time. It can still be starting, so"
                       " try again. Its log is " log)))))

(defn- run-in-repl
  [dir {:keys [timeout-ms] :as options}]
  (let [deadline-ms (+ (System/currentTimeMillis) timeout-ms)
        root        (project/root dir)
        connection  (project/connect dir)
        result      (when connection
                      (check-with connection options))]
    (cond
      (and (= :stuck (:result result)) (:ours? connection))
      (do (some-> (project/connect dir) project/stop)
          (start-and-check dir (:dir connection) deadline-ms options
                           (str "Restarted the REPL, because " (:current result)
                                " did not end.\n")))

      result
      (output dir result nil)

      root
      (start-and-check dir root deadline-ms options "Started a REPL.\n")

      :else
      (cannot-run "There is no REPL, and no deps.edn or bb.edn to start one with."))))

(defn check
  "Checks the project that contains dir. Returns the :text to print and the :exit code."
  [dir timeout-ms]
  (run-in-repl dir {:timeout-ms timeout-ms}))

(defn run
  "Runs a command from dir, returning the text and exit code."
  [dir args]
  (let [{:keys [command timeout-ms error] sym :namespace} (parse-args args)]
    (try
      (case command
        :help {:text usage :exit 0}
        :test-gaps {:text (gaps/render (gaps/report (project/source-paths dir) sym)) :exit 0}
        :check (check dir timeout-ms)
        :test (run-in-repl dir {:timeout-ms timeout-ms :all? true})
        (cannot-run (str error "\n\n" usage)))
      (catch Exception e
        (cannot-run (str (if (= :test-gaps command) "test-gaps" "The check")
                         " could not run. " (.getName (class e)) ": " (ex-message e)))))))

(defn -main
  "Runs the command and exits with its exit code."
  [& args]
  (let [{:keys [text exit]} (run (System/getProperty "user.dir") args)]
    (println text)
    (System/exit exit)))
