(ns cljdev.cli.main
  "The cljdev command."
  (:require [cljdev.cli.checker :as checker]
            [cljdev.cli.gaps :as gaps]
            [cljdev.cli.project :as project]
            [cljdev.cli.render :as render]
            [cljdev.cli.repl :as repl]
            [cljdev.nrepl-client.interface :as nrepl]
            [clojure.string :as str]))

(def ^:private usage
  "Usage: cljdev COMMAND [OPTIONS]

  check      Reload changes and run the nearest tests.
  test       Reload changes and run all tests on the REPL classpath.
  test-gaps  List public functions without a direct test in a namespace.
  start      Start or reuse the project's private cljdev REPL.
  status     Show the REPL state.
  stop       Stop the REPL.
  restart    Start a fresh REPL.

Use cljdev COMMAND --help or cljdev help COMMAND for details.")

(defn- test-help
  [command description success]
  (str "Usage: cljdev " command " [--timeout SECONDS]\n\n"
       description "\n\n"
       "  --timeout SECONDS   Time limit in positive whole seconds (default: 20).
                      Use a shorter limit than the tool that runs cljdev.

Exit codes:
  0  " success "
  1  A file was unreadable, a load or test failed, or time ran out.
  2  No tests ran.
  3  The command could not run."))

(def ^:private command-help
  {"check"
   (test-help "check"
              "Reload changes in the private cljdev REPL. Start it if necessary.
Use clj-kondo to find the nearest tests for each changed var. If analysis
is unavailable or inconclusive, run tests in the affected namespaces."
              "Tests passed or nothing changed.")

   "test"
   (test-help "test"
              "Reload changes and run all clojure.test tests on the private cljdev REPL's
classpath, even if nothing changed. Start the REPL if necessary."
              "Tests passed.")

   "test-gaps"
   "Usage: cljdev test-gaps NAMESPACE

List public functions without a direct test in NAMESPACE (for example, app.core).
A call through one helper in the test namespace counts as a direct test.
Requires clj-kondo. Does not start a REPL or run tests.

Exit codes:
  0  Scan completed, even if there are gaps.
  3  The scan could not run."

   "start"
   "Usage: cljdev start

Start the project's private cljdev REPL. Reuse a running REPL unless its
startup settings changed."

   "status"
   "Usage: cljdev status

Show whether the private cljdev REPL is stopped, starting or running.
Show the runtime, PID and log path if available. Never start a REPL."

   "stop"
   "Usage: cljdev stop

Stop the project's private cljdev REPL if it is running.
Leave the developer's REPL alone."

   "restart"
   "Usage: cljdev restart

Discard any existing private cljdev REPL and start a fresh one for this project."})

(def ^:private help-args #{"--help" "-h" "help"})

(defn parse-args
  "Returns a command with its options for args, or {:error message}."
  [args]
  (let [[command & options] args
        [option seconds & more] options
        timeout (some-> seconds parse-long)]
    (cond
      (or (empty? args) (some help-args args))
      (let [topic (if (help-args command) option command)]
        (cond-> {:command :help}
          topic (assoc :topic topic)))

      (= "test-gaps" command)
      (if (and (= 1 (count options)) (not (str/blank? option))
               (not (re-find #"^-|[\s/:]" option)))
        {:command :test-gaps :namespace (symbol option)}
        {:error "Expected test-gaps NAMESPACE"})
      (and (empty? options) (#{"start" "status" "stop" "restart"} command))
      {:command (keyword command) :timeout-ms 20000}
      (not (#{"check" "test"} command)) {:error (str "Unknown command: " command)}
      (empty? options)        {:command (keyword command) :timeout-ms 20000}
      (and (= "--timeout" option) timeout (pos? timeout) (empty? more))
      {:command (keyword command) :timeout-ms (* 1000 timeout)}
      :else {:error (str "Invalid options: " (str/join " " options))})))

(defn- cannot-run
  [message]
  {:text message :exit 3})

(defn- outside-classpath
  "Warns about test files outside the classpath on full runs or when no tests ran."
  [{:keys [dir bb?]} {:keys [result dirs selection]}]
  (when (or (= :all selection) (= :no-tests result))
    (when-let [paths (seq (project/tests-outside dir dirs bb?))]
      (str "The REPL cannot see " (count paths) " test files, such as " (first paths)
           (if bb?
             ". Add the test directories to :paths in bb.edn."
             ". Add the test directories to the :test or :dev alias in deps.edn.")))))

(defn- check-with
  [connection {:keys [all?] :as options}]
  (try
    (let [result (checker/check connection
                                (cond-> (assoc options :cancel-ms 2000)
                                  (not all?) (assoc :git-changed (project/git-changed (:dir connection)))))]
      (if-let [warning (outside-classpath connection result)]
        (update result :warnings conj warning)
        result))
    (finally
      (nrepl/close connection))))

(defn- run-in-repl
  [dir {:keys [timeout-ms command] :as options}]
  (let [deadline (+ (System/currentTimeMillis) timeout-ms)
        root (project/root dir)]
    (cond
      (not root) (cannot-run "No deps.edn or bb.edn found for this project.")
      (#{:status :stop :start :restart} command)
      (assoc (repl/manage root command (when (#{:start :restart} command) (project/startup root))
                          deadline nil) :exit 0)
      :else
      (let [settings (project/startup root)]
        (loop [stuck nil]
          (let [{:keys [connection note token]} (repl/manage root :check settings deadline stuck)
                remaining (max 1 (- deadline (System/currentTimeMillis)))
                result (check-with connection (assoc options :timeout-ms remaining))]
            (if (and (= :stuck (:result result)) (not stuck))
              (recur token)
              {:text (str note (render/render dir result))
               :exit (render/exit-code result)})))))))

(defn check
  "Checks the project that contains dir. Returns the :text to print and the :exit code."
  [dir timeout-ms]
  (run-in-repl dir {:timeout-ms timeout-ms}))

(defn run
  "Runs a command from dir, returning the text and exit code."
  [dir args]
  (let [{:keys [command timeout-ms error topic] sym :namespace} (parse-args args)]
    (try
      (case command
        :help {:text (get command-help topic usage) :exit 0}
        :test-gaps {:text (gaps/render (gaps/report (project/source-paths dir) sym)) :exit 0}
        (:start :stop :status :restart) (run-in-repl dir {:command command :timeout-ms timeout-ms})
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
