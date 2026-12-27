(ns cljdev.benchmark-invoice.summary
  "Totals of an invoice.")

(defn- sum-of
  [k lines]
  (transduce (map k) + lines))

(defn- tax-by-category
  [lines]
  (reduce (fn [m {:keys [category tax-cents]}]
            (update m category (fnil + 0) tax-cents))
          {}
          lines))

(defn summarize
  "Returns the invoice for finished lines."
  [lines]
  (let [net (sum-of :net-cents lines)
        tax (sum-of :tax-cents lines)]
    {:lines  lines
     :totals {:gross-cents     (sum-of :gross-cents lines)
              :discount-cents  (sum-of :discount-cents lines)
              :net-cents       net
              :tax-cents       tax
              :tax-by-category (tax-by-category lines)
              :total-cents     (+ net tax)}}))
