(ns cljdev.checker.core
  "One inner loop check: find what changed, reload it, and run selected tests or all tests.

   The state atom holds, between checks:
     :files      the scan of the last check
     :retry      namespaces not yet loaded, even if no tests depend on them
     :pending    test namespace to failed test names, :failed for namespace failures,
                 or :waiting when blocked or not run
     :last       the last result that had tests
     :running    {:thread :progress :outcome :all?} of a check that ran out of time

   A check that runs out of time continues, and the next check waits for it. It is not
   interrupted: an interrupted test can leave its with-redefs in place, and then many
   other tests fail for no reason."
  (:require [cljdev.checker.reload :as reload]
            [cljdev.checker.selection :as selection]
            [cljdev.checker.source :as source]
            [cljdev.checker.test-run :as test-run]
            [cljdev.checker.text :as text]
            [cljdev.graph.interface :as graph]
            [clojure.main :as main]
            [clojure.set :as set]
            [clojure.string :as str]))

(defn- select
  "Returns the reload and test plan for the changes.
     :changed      the namespaces that changed
     :syms         the namespaces to load
     :tests        those of them that can have tests, in the sequence to run them
     :unreached    the changed namespaces that no tests reach
     :pinned       the changed namespaces that this process must not reload"
  [before files paths {:keys [retry pending]} all? loaded]
  (let [namespaces (source/namespaces files)
        existing   #(into #{} (filter namespaces) %)
        changed    (set/union (set retry) (source/defined-in before paths)
                              (source/defined-in files paths))
        requires   (graph/from-dependencies (update-vals namespaces :requires))
        impact     #(graph/distances requires :callers %)
        distance   (impact changed)
        ;; Deleted namespaces are still roots, but cannot themselves be loaded.
        affected   (existing (keys distance))
        blocked    (existing (keys pending))
        testing    (existing (keys (impact '#{clojure.test})))
        tests      (if all? testing (set/union blocked (set/intersection affected testing)))
        ;; A selective check may never have loaded an unchanged test namespace.
        needed     (if all?
                     (set/difference (existing (keys (graph/distances requires :dependencies tests)))
                                     loaded)
                     blocked)
        reloadable (reload/reloadable namespaces (set/union affected needed))
        reached?   #(seq (graph/nearest requires :callers [%] tests))
        ;; Run the tests that are most likely to fail first.
        priority   (fn [sym]
                     [(if (and (contains? pending sym) (not= :waiting (get pending sym))) 0 1)
                      (get distance sym 0)
                      (str sym)])]
    {:namespaces namespaces
     :changed    (existing changed)
     :syms       reloadable
     :tests      (vec (sort-by priority tests))
     :unreached  (when-not all? (into [] (remove reached?) (sort (existing changed))))
     :pinned     (vec (sort (set/difference (existing changed) reloadable)))}))

(defn- compiler-data
  [throwable]
  (some (fn [cause]
          (let [data (ex-data cause)]
            (cond
              (:clojure.error/line data) data
              (= :sci/error (:type data)) {:clojure.error/source (:file data)
                                           :clojure.error/line (:line data)})))
        (take-while some? (iterate ex-cause throwable))))

(defn- load-failure
  [files tests {:keys [failed exception]}]
  (let [{:clojure.error/keys [source line]} (compiler-data exception)]
    {:result    :load-failed
     :namespace failed
     :path      (source/path-of-source files source)
     :line      line
     :message   (text/limit 1500
                            (if-let [format-error (resolve 'clojure.main/ex-str)]
                              (format-error (main/ex-triage (Throwable->map exception)))
                              (ex-message exception)))
     :blocked   (vec (sort tests))}))

(defn- failed-tests
  [failures]
  (reduce (fn [pending {test-name :test}]
            (if-let [n (namespace test-name)]
              (update pending (symbol n)
                      #(if (= :failed %) % (conj (or % #{}) (symbol (name test-name)))))
              (assoc pending test-name :failed)))
          {} failures))

(defn- add-paths
  "Adds to each failure the path of the file that defines its test."
  [namespaces failures]
  (mapv (fn [{test-name :test :as failure}]
          (let [sym (symbol (or (namespace test-name) (name test-name)))]
            (assoc failure :path (first (get-in namespaces [sym :paths])))))
        failures))

(defn- run-tests!
  [progress
   {:keys [namespaces tests unreached changed pinned selection only]}
   {:keys [loaded warnings]}]
  (let [runnable (filterv test-run/has-tests? tests)]
    (swap! progress assoc :phase :test)
    (doseq [sym runnable
            :while (not (:cancelled? @progress))]
      (test-run/run-namespace! progress #(contains? namespaces %) sym (get only sym))
      (swap! progress update :finished conj sym))
    (let [{:keys [failures] test-count :tests} @progress]
      {:result          (cond
                          (seq failures)     :tests-failed
                          (zero? test-count) :no-tests
                          :else              :passed)
       :selection       selection
       :tests           test-count
       :test-namespaces (count runnable)
       :reloaded        (count loaded)
       :failures        (add-paths namespaces failures)
       :changed         (vec (sort changed))
       :unreached       unreached
       :warnings        (into warnings
                              (map #(str "Restart the REPL to load the change to " %))
                              pinned)})))

(defn- load-and-test!
  [progress first? files {:keys [namespaces syms tests] :as selection}]
  (swap! progress assoc :phase :load :files files :selected tests
         :namespaces namespaces)
  ;; Reload even when there are no syms, because a deleted namespace must be unloaded.
  (let [outcome (reload/reload! {:namespaces  namespaces
                                 :syms        syms
                                 :everything? first?
                                 :on-load     #(swap! progress assoc :current %)})]
    (if (:failed outcome)
      (assoc (load-failure files tests outcome) :retry (conj syms (:failed outcome)) :warnings (:warnings outcome))
      (run-tests! progress selection outcome))))

(defn- unreadable
  [files paths]
  (for [path  (sort paths)
        :let  [error (get-in files [path :error])]
        :when error]
    (assoc error :path path)))

(defn- index-files!
  [files paths]
  (try
    (graph/index-files files paths)
    ;; Missing executable or incomplete analysis. Selection errors must propagate.
    (catch Exception _ nil)))

(defn- test-plan!
  [baseline files paths {:keys [pending retry]} all? plan]
  (cond
    all? [files (assoc plan :selection :all)]
    (seq retry) [files (assoc plan :selection :namespaces)]
    :else
    (let [request (selection/analysis-request baseline files paths plan
                                              (System/getProperty "babashka.version"))
          indexed (when request (index-files! files (:paths request)))]
      [(or indexed files) (selection/narrow plan pending paths request indexed)])))

(defn- baseline-source
  [before {:keys [all? git? git-changed]}]
  (cond
    before :scan
    all? :none
    git-changed :supplied
    git? :git
    :else :none))

(defn- run-check!
  "Does one check on the current thread. Does not change state."
  [progress {before :files previous :last :keys [pending retry] :as state} {:keys [dirs all?] :as options}]
  (let [first? (nil? before)
        changes (case (baseline-source before options)
                  :git (source/git-changed)
                  :supplied (:git-changed options)
                  nil)
        files  (source/scan before dirs)
        paths  (if changes
                 (source/git-paths dirs changes)
                 (source/changed-paths before files))
        errors (unreadable files (if all? (keys files) paths))]
    (if (seq errors)
      {:result :unreadable :errors (vec errors)}
      (do
        (when first?
          (reload/init! dirs))
        (if (and (not all?) (empty? paths) (empty? pending) (empty? retry))
          {:result :unchanged :last previous :files files}
          (let [baseline (if changes (source/committed-files paths) before)
                plan (select baseline files paths state all? (when all? (loaded-libs)))
                _ (swap! progress assoc :phase :select :files files :selected (:tests plan))
                [indexed narrowed] (test-plan! baseline files paths state all? plan)]
            (assoc (load-and-test! progress first? indexed narrowed) :files indexed)))))))

(defn- next-state
  "Returns the state after a check that ended with result."
  [state {:keys [result files failures blocked] :as outcome}]
  (cond-> state
    files                      (assoc :files files :retry (:retry outcome))
    (= :load-failed result)    (assoc :pending (zipmap blocked (repeat :waiting)))
    (#{:tests-failed :passed :no-tests} result)
    (assoc :pending (failed-tests failures)
           :last (select-keys outcome [:result :tests :test-namespaces :selection]))))

(defn- cancelled-state
  "Returns the state after a cancelled check.
   Rerun tests except in namespaces that finished without a failure."
  [state {:keys [files selected finished failures]}]
  (cond-> state
    files (assoc :files files
                 :pending (merge (failed-tests failures)
                                 (zipmap (into [] (remove finished) selected) (repeat :waiting))))))

(defn- checker-namespace?
  [sym]
  (str/includes? (str sym) "cljdev.checker"))

(defn- start-check!
  "Starts a check on a new thread, and records it in state as the running one."
  [state options]
  (let [before   @state
        progress (atom {:phase :scan :tests 0 :failures [] :finished #{}})
        outcome  (promise)
        run      #(deliver outcome
                           (try
                             (run-check! progress before options)
                             (catch Throwable t
                               {:result  :error
                                :message (text/describe-throwable t)
                                :stack   (text/throwable-frames checker-namespace?
                                                                t)})))
        thread   (doto (Thread. ^Runnable (bound-fn* run) "cljdev-check")
                   (.setDaemon true)
                   (.start))]
    (swap! state assoc :running {:thread   thread
                                 :progress progress
                                 :all?     (:all? options)
                                 :outcome  outcome})))

(defn- where
  "Returns what the running check does now, and how far it is."
  [{:keys [^Thread thread progress]}]
  (let [{:keys [phase current tests failures namespaces finished selected]} @progress]
    {:phase    phase
     :current  current
     :stack    (text/project-frames #(contains? namespaces %) (.getStackTrace thread))
     :tests    tests
     :finished (count finished)
     :selected (count selected)
     :failures (add-paths namespaces failures)}))

(defn- await-check!
  "Waits for the running check. Returns its result, or where it is after wait-ms."
  [state wait-ms]
  (let [{:keys [outcome] :as running} (:running @state)
        result (deref outcome (max 0 wait-ms) nil)]
    (if result
      (do (swap! state #(-> % (dissoc :running) (next-state result)))
          (dissoc result :files :retry))
      (assoc (where running) :result :timed-out))))

(defn- outdated?
  "Returns true when files changed after the running check read them."
  [{:keys [progress]} {:keys [dirs]}]
  (let [{:keys [files]} @progress]
    (boolean (and files
                  (seq (source/changed-paths files (source/scan files dirs)))))))

(defn- cancel!
  "Stops the running check after its current test namespace.
   Returns nil if it ended, or its progress if it did not end in wait-ms."
  [state wait-ms]
  (let [{:keys [progress outcome] :as running} (:running @state)]
    (swap! progress assoc :cancelled? true)
    (if (deref outcome (max 0 wait-ms) nil)
      (do (swap! state #(-> % (dissoc :running) (cancelled-state @progress)))
          nil)
      (assoc (where running) :result :stuck))))

(defn- check-action
  [running stale? all?]
  (cond
    (not running) :start
    stale? :cancel
    (and all? (not (:all? running))) :finish-selective
    :else :await))

(defn check!
  "Checks the project once.
   Returns a map of plain data with :result and the details of that result.

   Options:
     :dirs          the directories of the source and test files
     :all?          run all tests, regardless of changes or previous failures
     :git?          obtain the initial diff from Git in the project REPL
     :git-changed   the canonical paths of the files that differ from the last commit,
                    or nil when that is unknown. The first check uses it.
     :timeout-ms    the time limit
     :cancel-ms     how long to wait for an outdated check to end, by default the
                    time limit"
  [state {:keys [timeout-ms cancel-ms all?] :as options}]
  (locking state
    (let [start     (System/nanoTime)
          remaining #(- timeout-ms (quot (- (System/nanoTime) start) 1000000))
          running   (:running @state)
          stale?    (and running (or (:cancelled? @(:progress running))
                                     (outdated? running options)))
          start!    (fn []
                      (start-check! state options)
                      (await-check! state (remaining)))
          result    (case (check-action running stale? all?)
                      :start (start!)
                      :await (await-check! state (remaining))
                      :cancel (or (cancel! state (min (remaining) (or cancel-ms timeout-ms)))
                                  (start!))
                      :finish-selective
                      (let [previous (await-check! state (remaining))]
                        (if (= :timed-out (:result previous)) previous (start!))))]
      (assoc result :timeout-ms timeout-ms :dirs (:dirs options)))))
