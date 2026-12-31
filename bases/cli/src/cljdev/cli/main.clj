(ns cljdev.cli.main
  "The cljdev command."
  (:require [cljdev.cli.checker :as checker]
            [cljdev.cli.gaps :as gaps]
            [cljdev.cli.help :as help]
            [cljdev.cli.project :as project]
            [cljdev.cli.render :as render]
            [cljdev.cli.repl :as repl]
            [cljdev.nrepl-client.interface :as nrepl]
            [clojure.string :as str]))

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
        (cond
          (or (nil? topic) (help-args topic)) {:command :help}
          (contains? help/topics topic) {:command :help :topic topic}
          :else {:error (str "Unknown help topic: " topic)}))

      (= "config" command)
      (if (empty? options) {:command :config} {:error "Expected config without options"})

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

(defn- no-project
  []
  (cannot-run "No deps.edn or bb.edn found for this project. See cljdev help config."))

(defn- outside-classpath
  "Warns about test files outside the classpath on full runs or when no tests ran."
  [{:keys [dir bb?]} exclude-paths {:keys [result dirs selection]}]
  (when (or (= :all selection) (= :no-tests result))
    (when-let [paths (seq (project/tests-outside dir dirs bb? exclude-paths))]
      (str "The REPL cannot see " (count paths) " test files, such as " (first paths)
           (if bb?
             ". Add the test directories to :paths in bb.edn."
             ". Add the test directories to the :test or :dev alias in deps.edn.")))))

(defn- check-with
  [connection exclude-paths {:keys [all?] :as options}]
  (try
    (let [result (checker/check connection
                                (cond-> (assoc options :cancel-ms 2000)
                                  (not all?) (assoc :git-changed (project/git-changed (:dir connection)))))]
      (if-let [warning (outside-classpath connection exclude-paths result)]
        (update result :warnings conj warning)
        result))
    (finally
      (nrepl/close connection))))

(defn- run-in-repl
  [dir {:keys [timeout-ms command] :as options}]
  (let [deadline (+ (System/currentTimeMillis) timeout-ms)
        root (project/root dir)]
    (cond
      (not root) (no-project)
      (#{:status :stop :start :restart} command)
      (assoc (repl/manage root command (when (#{:start :restart} command) (project/startup (project/configuration root)))
                          deadline nil) :exit 0)
      :else
      (let [config (project/configuration root)
            settings (project/startup config)]
        (loop [stuck nil]
          (let [{:keys [connection note token]} (repl/manage root :check settings deadline stuck)
                remaining (max 1 (- deadline (System/currentTimeMillis)))
                result (check-with connection (:exclude-paths config) (assoc options :timeout-ms remaining))]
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
        :help {:text (get help/topics topic help/overview) :exit 0}
        :config (if-let [root (project/root dir)]
                  {:text (render/config (project/configuration root) (project/kondo-available?)) :exit 0}
                  (no-project))
        :test-gaps {:text (gaps/render (gaps/report (project/source-paths dir) sym)) :exit 0}
        (:start :stop :status :restart) (run-in-repl dir {:command command :timeout-ms timeout-ms})
        :check (check dir timeout-ms)
        :test (run-in-repl dir {:timeout-ms timeout-ms :all? true})
        (cannot-run (str error "\n\n" help/overview)))
      (catch Exception e
        (if-let [topic-name (:help (ex-data e))]
          (cannot-run (str (ex-message e) "\nSee cljdev help " topic-name "."))
          (cannot-run (str (name command) " could not run. " (.getName (class e)) ": " (ex-message e))))))))

(defn -main
  "Runs the command and exits with its exit code."
  [& args]
  (let [{:keys [text exit]} (run (System/getProperty "user.dir") args)]
    (println text)
    (System/exit exit)))
