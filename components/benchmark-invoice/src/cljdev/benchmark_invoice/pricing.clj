(ns cljdev.benchmark-invoice.pricing
  "Prices of lines before promotions and tax.")

(defn- unit-price
  "Returns the price of one for quantity, from the highest break it reaches."
  [{:keys [unit-cents breaks]} quantity]
  (->> breaks
       (filter (fn [{:keys [at]}] (<= at quantity)))
       (sort-by :at)
       last
       (#(get % :unit-cents unit-cents))))

(defn- price-line
  [price-list {:keys [sku quantity] :as line}]
  (let [product (or (get price-list sku)
                    (throw (ex-info "SKU is not in the price list" {:sku sku})))
        unit    (unit-price product quantity)
        gross   (* unit quantity)]
    (assoc line
           :category       (:category product)
           :unit-cents     unit
           :gross-cents    gross
           :discount-cents 0
           :net-cents      gross)))

(defn price-lines
  "Returns lines with prices from price-list."
  [price-list lines]
  (mapv (partial price-line price-list) lines))
