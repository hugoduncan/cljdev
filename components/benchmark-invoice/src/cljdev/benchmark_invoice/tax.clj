(ns cljdev.benchmark-invoice.tax
  "Tax on discounted lines."
  (:require [cljdev.benchmark-invoice.money :as money]))

(defn- line-tax
  [tax-rates {:keys [category net-cents]}]
  (let [rate (or (get tax-rates category)
                 (throw (ex-info "No tax rate for category"
                                 {:category category})))]
    (money/percent-of rate net-cents)))

(defn add-tax
  "Returns lines with the :tax-cents of each, rounded for each line."
  [tax-rates lines]
  (mapv (fn [line] (assoc line :tax-cents (line-tax tax-rates line)))
        lines))
