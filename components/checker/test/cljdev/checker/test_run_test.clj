(ns cljdev.checker.test-run-test
  (:require [cljdev.checker.test-run :as test-run]
            [clojure.test :refer [deftest is]]))

(deftest progress-test
  ;; A timeout must show the current test and failures so far, even before output arrives.
  (let [started (#'test-run/record-event {:tests 1 :failures []}
                                         {:type :begin :test-name 'suite/second})]
    (is (= 2 (:tests started)))
    (is (= 'suite/second (:current started)))
    (is (= '[{:test suite/second :line 1} {:test suite/second :line 2}]
           (:failures (reduce #'test-run/record-event started
                              '[{:type :failure :failure {:test suite/second :line 1}}
                                {:type :failure :failure {:test suite/second :line 2}}]))))))

(deftest failure-output-test
  ;; Attach nonblank output to every failure of its test, and no other failure.
  (let [progress {:failures '[{:test suite/a} {:test suite/b} {:test suite/b}]}
        finish #(#'test-run/record-event progress {:type :end :test-name 'suite/b :output %})]
    (is (= progress (finish " \n")))
    (is (= '[{:test suite/a} {:test suite/b :output "seen"} {:test suite/b :output "seen"}]
           (:failures (finish "seen\n"))))))
