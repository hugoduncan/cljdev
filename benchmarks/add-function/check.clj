(ns check
  "Acceptance check for the add-function benchmark task. See ../README.md."
  (:require [clojure.test :as test]
            [cljdev.benchmark-inventory.interface :as inventory]
            [cljdev.benchmark-inventory.interface-test]))

(def ^:private items
  {"a" {:sku "a" :quantity 4 :price-cents 1 :reorder-level 5}
   "b" {:sku "b" :quantity 0 :price-cents 1 :reorder-level 9}
   "c" {:sku "c" :quantity 5 :price-cents 1 :reorder-level 5}
   "d" {:sku "d" :quantity 0 :price-cents 1}
   "e" {:sku "e" :quantity 1 :price-cents 1 :reorder-level 2}
   "f" {:sku "f" :quantity 8 :price-cents 1 :reorder-level 5}})

(defn- run-component-tests
  "Returns the clojure.test summary, without the printed report."
  []
  (binding [test/*test-out* (java.io.StringWriter.)]
    (test/run-tests 'cljdev.benchmark-inventory.interface-test)))

(defn- tests-notice?
  "True when the component's tests fail with replacement as reorder-list."
  [reorder-list-var replacement]
  (with-redefs-fn {reorder-list-var replacement}
    #(not (test/successful? (run-component-tests)))))

(defn- results
  []
  (if-let [v (ns-resolve 'cljdev.benchmark-inventory.interface 'reorder-list)]
    (let [reorder-list @v
          result       (reorder-list items)
          empty-result (reorder-list {})]
      [["gives the expected items in order"
        (= [{:sku "b" :shortage 9} {:sku "a" :shortage 1} {:sku "e" :shortage 1}]
           result)]
       ["returns a vector" (and (vector? result) (vector? empty-result))]
       ["returns no items for an empty inventory" (= [] empty-result)]
       ["has a docstring" (string? (:doc (meta v)))]
       ["keeps the existing functions"
        (= 27 (inventory/total-value (assoc-in items ["f" :quantity] 17)))]
       ["component tests pass" (test/successful? (run-component-tests))]
       ["component tests notice an empty result"
        (tests-notice? v (constantly []))]
       ["component tests notice the wrong order"
        (tests-notice? v (comp vec rseq reorder-list))]])
    [["defines reorder-list in the interface" false]]))

(let [checks (results)]
  (doseq [[label ok?] checks]
    (println (if ok? "ok  " "FAIL") label))
  (shutdown-agents)
  (System/exit (if (every? second checks) 0 1)))
