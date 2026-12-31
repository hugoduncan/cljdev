(ns cljdev.verify-test
  (:require [cljdev.verify :as verify]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(deftest feedback-test
  ;; Remove routine progress, not repairs, warnings or unknown diagnostics.
  (testing "a successful suite has one total"
    (let [out (str "Testing a-test\nRan 1 test containing 2 assertions.\n"
                   "Warning: stale file\nTesting b-test\nRan 2 tests containing 3 assertions.\n")
          {:keys [exit lines]} (verify/report "test" {:exit 0 :out out})
          [warning summary] lines]
      (is (zero? exit))
      (is (= 2 (count lines)))
      (is (= "Warning: stale file" warning))
      (is (str/includes? summary "3 tests, 5 assertions"))))
  (testing "a missing or empty suite is not a verified run"
    (doseq [out ["Unknown test report" "Ran 0 tests containing 0 assertions."]]
      (let [{:keys [exit lines]} (verify/report "test" {:exit 0 :out out})]
        (is (pos? exit))
        (is (some #(str/includes? % "bb test") lines)))))
  (testing "only routine hook successes disappear"
    (let [out "lint..........Passed\nFixing README.md\nWarning: missing config\n"]
      (is (= ["Fixing README.md" "Warning: missing config"]
             (:lines (verify/report "pre-commit" {:exit 0 :out out}))))))
  (testing "failed steps retain the full output and tell the user how to retry"
    (let [out "lint..........Passed\nFixing README.md\nlink check failed"
          {:keys [exit lines]} (verify/report "pre-commit" {:exit 7 :out out})]
      (is (= 7 exit))
      (is (= out (first lines)))
      (is (str/includes? (last lines) "bb verify")))))
