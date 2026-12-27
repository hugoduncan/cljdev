(ns cljdev.benchmark-inventory.interface-test
  (:require [clojure.test :refer [deftest is testing]]
            [cljdev.benchmark-inventory.interface :as inventory]))

(def ^:private pens
  {:sku "pen" :quantity 10 :price-cents 150 :reorder-level 5})

(def ^:private books
  {:sku "book" :quantity 2 :price-cents 1200})

(defn- inventory-of
  [& items]
  (reduce inventory/add-item {} items))

(deftest add-item-test
  ;; A new SKU gives a new item, and a known SKU gives more stock.
  (testing "add-item"
    (testing "adds an item with a new SKU"
      (is (= {"pen" pens} (inventory/add-item {} pens))))
    (testing "adds to the quantity of a known SKU"
      (is (= 13 (-> (inventory-of pens (assoc pens :quantity 3))
                    (get-in ["pen" :quantity])))))))

(deftest remove-stock-test
  ;; Stock can go down to zero, but not below it.
  (testing "remove-stock"
    (testing "reduces the quantity"
      (is (= 0 (-> (inventory-of pens)
                   (inventory/remove-stock "pen" 10)
                   (get-in ["pen" :quantity])))))
    (testing "refuses an unknown SKU"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unknown SKU"
                            (inventory/remove-stock {} "pen" 1))))
    (testing "refuses to remove more than the stock"
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Not enough stock"
                            (inventory/remove-stock (inventory-of pens) "pen" 11))))))

(deftest total-value-test
  ;; The value covers every item, and is zero without items.
  (testing "total-value"
    (testing "adds the value of all the items"
      (is (= 3900 (inventory/total-value (inventory-of pens books)))))
    (testing "is zero for an empty inventory"
      (is (= 0 (inventory/total-value {}))))))
