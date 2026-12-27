(ns cljdev.benchmark-invoice.promotion
  "Discounts on priced lines."
  (:require [cljdev.benchmark-invoice.allocation :as allocation]
            [cljdev.benchmark-invoice.money :as money]))

(defn- discount-line
  [line cents]
  (-> line
      (update :discount-cents + cents)
      (update :net-cents - cents)))

(defn- category-percent
  "Takes percent off the net amount of each line in category."
  [lines {:keys [category percent]}]
  (mapv (fn [line]
          (if (= category (:category line))
            (discount-line line (money/percent-of percent (:net-cents line)))
            line))
        lines))

(defn- order-amount
  "Takes cents off the order, divided between the lines by net amount.
   Takes no more than the net amount of the order."
  [lines {:keys [cents]}]
  (let [weights (into {} (map (juxt :line :net-cents)) lines)
        net     (reduce + (vals weights))]
    (if (zero? net)
      lines
      (let [shares (allocation/allocate (min cents net) weights)]
        (mapv (fn [line] (discount-line line (get shares (:line line))))
              lines)))))

(defn- apply-promotion
  [lines {:keys [type] :as promotion}]
  (case type
    :category-percent (category-percent lines promotion)
    :order-amount     (order-amount lines promotion)
    (throw (ex-info "Unknown promotion" {:promotion promotion}))))

(defn apply-promotions
  "Returns lines after all the promotions, in order."
  [promotions lines]
  (reduce apply-promotion lines promotions))
