(ns cljdev.verify-test
  (:require [cljdev.verify :as verify]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(deftest feedback-test
  ;; Remove routine progress, not repairs, warnings or unknown diagnostics.
  (testing "a successful suite has one total"
    (let [out (str "Testing a-test\nRan 1 test containing 2 assertions.\n"
                   "Warning: stale file\nTesting b-test\nRan 2 tests containing 3 assertions.\n")
          [warning summary :as lines] (verify/report "test" {:exit 0 :out out} [])]
      (is (= 2 (count lines)))
      (is (= "Warning: stale file" warning))
      (is (str/includes? summary "3 tests, 5 assertions"))))
  (testing "a missing or empty suite is not a verified run"
    (doseq [out ["Unknown test report" "Ran 0 tests containing 0 assertions."]]
      (let [lines (verify/report "test" {:exit 0 :out out} [])]
        (is (not-any? #(str/starts-with? % "VERIFIED") lines))
        (is (some #(str/includes? % "bb test") lines)))))
  (testing "a repair is visible on success"
    (is (= ["Reformatted x.clj"]
           (verify/report "code-format fix" {:exit 0 :out "Reformatted x.clj\n"} ["test"]))))
  (testing "failed hooks retain the diagnostic and name skipped steps"
    (let [out "Fixing README.md\nlint failed"
          lines (verify/report "pre-commit" {:exit 1 :out out} ["test"])]
      (is (str/includes? (first lines) "bb pre-commit"))
      (is (some #{out} lines))
      (is (some #{"Not run: test"} lines)))))
