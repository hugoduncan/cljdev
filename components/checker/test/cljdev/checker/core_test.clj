(ns cljdev.checker.core-test
  (:require [cljdev.checker.core :as core]
            [clojure.test :refer [deftest is]]))

(deftest load-retry-test
  ;; A failed load needs a retry even when there are no tests to prompt one.
  (doseq [blocked ['[] '[app-test]]]
    (let [state (#'core/next-state {} {:result :load-failed :files {}
                                       :retry '#{app} :blocked blocked})]
      (is (= '#{app} (:retry state)))
      (is (= (if (seq blocked) '{app-test :waiting} {}) (:pending state))))))

(deftest failed-tests-test
  ;; A fixture failure requires a whole namespace, not just its failed vars.
  (let [failures '[{:test app-test/example} {:test other-test}
                   {:test other-test/one} {:test app-test/another}]
        failed (#'core/next-state {} {:result :tests-failed :files {} :failures failures})]
    (is (= '{app-test #{example another} other-test :failed} (:pending failed)))
    (is (empty? (:pending (#'core/next-state failed {:result :passed :files {}}))))))

(deftest unreadable-scan-test
  ;; Keep the valid scan and pending work until the user fixes the reader error.
  (let [state {:files {"app.clj" {:content "(ns app)"}} :pending '{app-test :waiting}}]
    (is (= state (#'core/next-state state {:result :unreadable})))))

(deftest cancelled-check-test
  ;; Only the namespaces that finished successfully may be skipped next time.
  (let [progress {:files {} :selected '[done failed running later]
                  :finished '#{done failed} :failures '[{:test failed/example}]}]
    (is (= '{failed #{example} running :waiting later :waiting}
           (:pending (#'core/cancelled-state {} progress))))))

(deftest baseline-source-test
  ;; A previous scan, even an empty one, removes the need for a Git diff.
  (let [source #'core/baseline-source]
    (is (= :git (source nil {:git? true})))
    (is (= :none (source nil {:git? true :all? true})))
    (is (= :scan (source {} {:git? true})))
    (is (= :supplied (source nil {:git? true :git-changed #{}})))))

(deftest check-action-test
  ;; Never serve a stale result or return a selective result for a full run.
  (let [action #'core/check-action]
    (is (= :start (action nil false true)))
    (is (= :await (action {} false false)))
    (is (= :await (action {:all? true} false true)))
    (is (= :await (action {:all? true} false false)))
    (is (= :finish-selective (action {} false true)))
    (is (= :cancel (action {} true true)))
    (is (= :cancel (action {:all? true} true false)))))
