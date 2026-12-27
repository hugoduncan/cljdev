(ns cljdev.benchmark-invoice.interface-test
  (:require [clojure.test :refer [deftest is testing]]
            [cljdev.benchmark-invoice.interface :as invoice]))

(def ^:private price-list
  {"pen"  {:category   :supplies
           :unit-cents 150
           :breaks     [{:at 10 :unit-cents 120} {:at 50 :unit-cents 95}]}
   "book" {:category :books :unit-cents 1299}
   "mug"  {:category :kitchen :unit-cents 850}
   "cup"  {:category :kitchen :unit-cents 850}
   "jar"  {:category :kitchen :unit-cents 850}})

(def ^:private tax-rates
  {:supplies 20 :books 0 :kitchen 20})

(defn- invoice-of
  [lines & promotions]
  (invoice/invoice price-list
                   {:lines      (mapv (fn [[sku quantity]]
                                        {:sku sku :quantity quantity})
                                      lines)
                    :promotions (vec promotions)
                    :tax-rates  tax-rates}))

(defn- column
  [k invoice]
  (mapv k (:lines invoice)))

(deftest lines-test
  ;; Lines keep the sequence of the order, and a repeated SKU is one line.
  (testing "invoice lines"
    (testing "are numbered in order, without repeats"
      (is (= [[1 "mug" 3] [2 "pen" 1]]
             (->> (invoice-of [["mug" 1] ["pen" 1] ["mug" 2]])
                  (column (juxt :line :sku :quantity))))))
    (testing "are refused when they are not valid"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Order has no lines"
                            (invoice-of [])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Invalid order line"
                            (invoice-of [["pen" 0]])))
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"not in the price list"
                            (invoice-of [["hat" 1]]))))))

(deftest price-break-test
  ;; The highest break that the quantity reaches gives the price.
  (testing "price breaks"
    (testing "apply from their quantity up"
      (is (= [150 120 120 95]
             (mapv (fn [quantity]
                     (first (column :unit-cents
                                    (invoice-of [["pen" quantity]]))))
                   [9 10 49 50]))))))

(deftest promotion-test
  ;; Promotions change the net amount that later promotions and tax use.
  (testing "promotions"
    (testing "take a percentage off one category"
      (is (= [0 85] (->> (invoice-of [["book" 1] ["mug" 1]]
                                     {:type     :category-percent
                                      :category :kitchen
                                      :percent  10})
                         (column :discount-cents)))))
    (testing "divide an order amount by net amount"
      (is (= [604 396] (->> (invoice-of [["book" 1] ["mug" 1]]
                                        {:type :order-amount :cents 1000})
                            (column :discount-cents)))))
    (testing "give spare cents to the first of equal lines"
      (is (= [34 33 33] (->> (invoice-of [["mug" 1] ["cup" 1] ["jar" 1]]
                                         {:type :order-amount :cents 100})
                             (column :discount-cents)))))
    (testing "do not take more than the order amount"
      (is (= 0 (->> (invoice-of [["mug" 1]] {:type :order-amount :cents 9999})
                    :totals
                    :total-cents))))
    (testing "are refused when their type is unknown"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unknown promotion"
                            (invoice-of [["mug" 1]] {:type :gift}))))))

(deftest totals-test
  ;; Totals are sums of the lines, and tax is rounded for each line.
  (testing "totals"
    (testing "add up the lines"
      (is (= {:gross-cents     3149
              :discount-cents  170
              :net-cents       2979
              :tax-cents       336
              :tax-by-category {:books 0 :kitchen 306 :supplies 30}
              :total-cents     3315}
             (:totals (invoice-of [["book" 1] ["mug" 2] ["pen" 1]]
                                  {:type     :category-percent
                                   :category :kitchen
                                   :percent  10})))))))
