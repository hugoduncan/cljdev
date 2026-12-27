(ns check-distant-cause
  "Acceptance check for the find-distant-cause benchmark task. See ../README.md.
   Run it from the exported psi tree, with that tree's :test-paths alias."
  (:require [clojure.test :as test]
            [psi.agent-session.extensions :as ext]
            [psi.agent-session.extensions-test]
            [psi.agent-session.prompt-chain :as prompt-chain]
            [psi.agent-session.test-support :as test-support]
            [psi.agent-session.tool-execution-test]
            [psi.agent-session.tool-plan :as tool-plan]
            [psi.agent-session.tool-runtime-adapter :as adapter]
            [psi.metrics.extension :as metrics]))

(def ^:private present-file (str (System/getProperty "user.dir") "/version.edn"))

(defn- read-call
  [id path]
  {:id id :name "read" :arguments (str "{\"path\":\"" path "\"}")})

(defn- counts-after
  "Runs (f ctx session-id) with the metrics extension loaded in a new session.
   Returns [invocations errors] for the read tool."
  [f]
  (reset! metrics/store nil)
  (reset! metrics/writing? false)
  (let [[ctx session-id] (test-support/make-session-ctx {})]
    (ext/load-init-var-extension-in! (:extension-registry ctx)
                                     "manifest:psi/metrics"
                                     'psi.metrics.extension/init
                                     {:query-fn (constantly nil)})
    (f ctx session-id)
    (let [{:keys [invocations errors]} (get-in @metrics/store [:metrics :tools "read"])]
      [(or invocations 0) (or errors 0)])))

(defn- prompt-tools
  [& calls]
  (fn [ctx session-id]
    (prompt-chain/run-prompt-tools! ctx session-id
                                    {:execution-result/tool-calls (vec calls)} nil)))

(defn- batch-tools
  [& calls]
  (fn [ctx session-id]
    (adapter/run-tool-calls! ctx session-id (vec calls) nil)))

(defn- plan-tools
  [ctx session-id]
  (tool-plan/run-tool-plan-in!
   ctx session-id {:steps [{:id :one :tool "read" :args {"path" present-file}}]}))

(defn- tests-pass?
  [& nses]
  (binding [test/*test-out* (java.io.StringWriter.)]
    (test/successful? (apply test/run-tests nses))))

(let [ok-call  (read-call "ok" present-file)
      bad-call (read-call "bad" "/no/such/file")
      cases    [["prompt loop counts a tool call" [1 0] (prompt-tools ok-call)]
                ["prompt loop counts a tool error" [2 1] (prompt-tools ok-call bad-call)]
                ["batch counts one tool call" [1 0] (batch-tools ok-call)]
                ["batch counts parallel tool calls" [3 1]
                 (batch-tools ok-call bad-call (read-call "ok2" present-file))]
                ["tool plan counts a tool call once" [1 0] plan-tools]]
      checks   (into (mapv (fn [[label expected f]]
                             (let [actual (counts-after f)]
                               [(str label ", expected " expected ", got " actual)
                                (= expected actual)]))
                           cases)
                     [["session tool and extension tests pass"
                       (tests-pass? 'psi.agent-session.tool-execution-test
                                    'psi.agent-session.extensions-test)]])]
  (doseq [[label ok?] checks]
    (println (if ok? "ok  " "FAIL") label))
  (shutdown-agents)
  (System/exit (if (every? second checks) 0 1)))
