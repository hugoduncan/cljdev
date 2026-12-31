(ns cljdev.checker.test-run
  "Runs clojure.test tests and records what an LLM needs to know about failures.

   Results go into a progress atom as they occur, so that they are available when a
   test does not end:
     :current    the test that is running
     :tests      the number of tests that started
     :failures   a vector of maps, with :test and :line, and some of :context,
                 :message, :expected, :actual, :error, :stack and :output"
  (:require [cljdev.checker.text :as text]
            [clojure.string :as str]
            [clojure.test :as test])
  (:import (java.io ByteArrayOutputStream OutputStreamWriter StringWriter)))

(defn has-tests?
  "Returns true when the loaded namespace sym has tests."
  [sym]
  (let [vars (vals (ns-interns (the-ns sym)))]
    (boolean (some (fn [v]
                     (or (:test (meta v))
                         (= 'test-ns-hook (:name (meta v)))))
                   vars))))

(defn- current-var
  []
  (first test/*testing-vars*))

(defn- current-test
  [sym]
  (if-let [v (current-var)]
    (symbol (str (ns-name (:ns (meta v)))) (str (:name (meta v))))
    sym))

(defn- failure
  "Returns the parts of a failure that all kinds have."
  [sym {:keys [line message]}]
  (cond-> {:test (current-test sym)
           :line (or line (:line (meta (current-var))))}
    (seq test/*testing-contexts*) (assoc :context (test/testing-contexts-str))
    message                       (assoc :message (text/limit 1000 (str message)))))

(defn- error-failure
  [sym project-namespace? {:keys [expected actual] :as event}]
  ;; The event's line is where the exception was made, often in a library. The line in
  ;; the test is more useful, and the stack has the other lines.
  (cond-> (failure sym (assoc event :line (text/line-in-namespace sym actual)))
    (some? expected) (assoc :expected (text/printed expected))
    true             (assoc :error (text/describe-throwable actual)
                            :stack (text/throwable-frames project-namespace?
                                                          actual))))

(defn- library-failure
  "Lets the report method of a test library handle event.
   Returns a failure when the method counted one."
  [report sym event]
  (let [out    (StringWriter.)
        failed #(+ (:fail @test/*report-counters* 0)
                   (:error @test/*report-counters* 0))
        before (failed)]
    (binding [test/*test-out* out]
      (report event))
    (when (< before (failed))
      (assoc (failure sym event) :error (text/limit 2000 (str/trim (str out)))))))

(defn- add-output
  "Adds what the test printed to its failures."
  [failures test-sym output]
  (let [output (str/trim output)]
    (if (str/blank? output)
      failures
      (mapv #(cond-> %
               (= test-sym (:test %)) (assoc :output (text/limit 1000 output)))
            failures))))

(defn- record-event
  [progress {:keys [test-name output] :as event}]
  (case (:type event)
    :begin (-> progress (assoc :current test-name) (update :tests inc))
    :end (update progress :failures add-output test-name output)
    :failure (update progress :failures conj (:failure event))))

(defn- capture-event!
  [report sym project-namespace? ^OutputStreamWriter out ^ByteArrayOutputStream buffer event]
  (case (:type event)
    :begin-test-var (do (.flush out)
                        (.reset buffer)
                        {:type :begin :test-name (symbol (:var event))})
    :end-test-var (do (.flush out)
                      {:type :end :test-name (symbol (:var event)) :output (.toString buffer "UTF-8")})
    (:pass :begin-test-ns :end-test-ns :summary) nil
    (when-let [problem (case (:type event)
                         :fail (assoc (failure sym event)
                                      :expected (text/printed (:expected event))
                                      :actual (text/printed (:actual event)))
                         :error (error-failure sym project-namespace? event)
                         (library-failure report sym event))]
      {:type :failure :failure problem})))

(defn- reporter
  "Capture dynamic test context and output before updating progress."
  [progress sym project-namespace? out buffer]
  (let [report test/report]
    (fn [event]
      (when-let [captured (capture-event! report sym project-namespace? out buffer event)]
        (swap! progress record-event captured)))))

(defn run-namespace!
  "Runs tests in sym and records the results in progress.
   When only is a set of test names, run those vars unless the namespace has
   its own test hook."
  [progress project-namespace? sym only]
  (let [buffer (ByteArrayOutputStream.)
        out    (OutputStreamWriter. buffer "UTF-8")
        report (reporter progress sym project-namespace? out buffer)]
    (swap! progress assoc :current sym)
    (binding [*out*                   out
              *err*                   out
              test/*testing-vars*     ()
              test/*testing-contexts* ()
              test/report             report]
      (try
        (let [interns (ns-interns sym)
              selected (mapv interns (sort only))]
          ;; A hook owns test execution. Don't bypass it, or silently drop an
          ;; unresolved test when the compiler and analyzer disagree.
          (if (and (seq selected) (not (interns 'test-ns-hook))
                   (every? #(-> % meta :test) selected))
            (binding [test/*report-counters* (ref test/*initial-report-counters*)]
              (test/test-vars selected))
            (test/test-ns sym)))
        (catch Throwable t
          ;; clojure.test catches what a test throws, but not what a fixture throws.
          (report {:type    :error
                   :message "Exception outside a test, for example in a fixture."
                   :actual  t}))))))
