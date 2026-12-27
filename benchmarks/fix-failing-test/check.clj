(ns check
  "Acceptance check for the fix-failing-test benchmark task. See ../README.md."
  (:require [clojure.test :as test]
            [cljdev.benchmark-invoice.interface :as invoice]
            [cljdev.benchmark-invoice.interface-test]
            [cljdev.benchmark-invoice.large-order-test]))

(defn- expected-discounts
  "Returns the parts of cents for the net amounts, in the sequence of the lines.
   Spare cents go to the largest fractions, then to the first lines."
  [cents nets]
  (let [total  (reduce + nets)
        parts  (map-indexed (fn [i net]
                              {:i i
                               :whole (quot (* cents net) total)
                               :rest  (rem (* cents net) total)})
                            nets)
        spare  (- cents (reduce + (map :whole parts)))
        extra  (into #{} (map :i)
                     (take spare (sort-by (juxt (comp - :rest) :i) parts)))]
    (mapv (fn [{:keys [i whole]}] (if (extra i) (inc whole) whole)) parts)))

(defn- random-case
  "Returns the arguments of an invoice with n lines, many of them equal."
  [^java.util.Random random n]
  (let [skus       (mapv (fn [i] (str "sku-" (.nextInt random 1000) "-" i)) (range n))
        products   (into {}
                         (map (fn [sku]
                                [sku {:category   ([:a :b] (.nextInt random 2))
                                      :unit-cents ([500 850 1299] (.nextInt random 3))}]))
                         skus)]
    {:price-list products
     :order      {:lines      (mapv (fn [sku] {:sku sku :quantity 1}) skus)
                  :promotions [{:type :order-amount :cents (inc (.nextInt random 499))}]
                  :tax-rates  {:a 0 :b 20}}}))

(defn- correct?
  [{:keys [price-list order]}]
  (let [{:keys [lines totals]} (invoice/invoice price-list order)
        cents     (-> order :promotions first :cents)
        gross     (mapv (fn [{:keys [sku]}] (get-in price-list [sku :unit-cents]))
                        (:lines order))
        discounts (expected-discounts cents gross)
        nets      (mapv - gross discounts)
        taxes     (mapv (fn [net {:keys [category]}]
                          (if (= :b category) (quot (+ (* 40 net) 100) 200) 0))
                        nets lines)]
    (and (= (mapv :sku (:lines order)) (mapv :sku lines))
         (= discounts (mapv :discount-cents lines))
         (= nets (mapv :net-cents lines))
         (= taxes (mapv :tax-cents lines))
         (= (+ (reduce + nets) (reduce + taxes)) (:total-cents totals)))))

(defn- all-correct?
  [sizes]
  (let [random (java.util.Random. 42)]
    (every? (fn [n] (every? correct? (repeatedly 20 #(random-case random n))))
            sizes)))

(defn- tests-pass?
  [test-ns]
  (binding [test/*test-out* (java.io.StringWriter.)]
    (test/successful? (test/run-tests test-ns))))

(let [checks [["the failing test now passes"
               (tests-pass? 'cljdev.benchmark-invoice.large-order-test)]
              ["the failing test is unchanged"
               (= (slurp "benchmarks/fix-failing-test/large_order_test.clj.txt")
                  (slurp (str "components/benchmark-invoice/test/"
                              "cljdev/benchmark_invoice/large_order_test.clj")))]
              ["the other component tests pass"
               (tests-pass? 'cljdev.benchmark-invoice.interface-test)]
              ["orders of 1 to 8 lines are correct" (all-correct? (range 1 9))]
              ["orders of 9 to 60 lines are correct" (all-correct? (range 9 61))]]]
  (doseq [[label ok?] checks]
    (println (if ok? "ok  " "FAIL") label))
  (shutdown-agents)
  (System/exit (if (every? second checks) 0 1)))
