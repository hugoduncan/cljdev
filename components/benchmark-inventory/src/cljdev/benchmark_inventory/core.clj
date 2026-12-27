(ns cljdev.benchmark-inventory.core)

(defn add-item
  [inventory {:keys [sku quantity] :as item}]
  (if (contains? inventory sku)
    (update-in inventory [sku :quantity] + quantity)
    (assoc inventory sku item)))

(defn remove-stock
  [inventory sku quantity]
  (let [in-stock (get-in inventory [sku :quantity])]
    (cond
      (nil? in-stock)
      (throw (ex-info "Unknown SKU" {:sku sku}))

      (< in-stock quantity)
      (throw (ex-info "Not enough stock"
                      {:sku sku :in-stock in-stock :requested quantity}))

      :else
      (assoc-in inventory [sku :quantity] (- in-stock quantity)))))

(defn total-value
  [inventory]
  (transduce (map (fn [{:keys [quantity price-cents]}]
                    (* quantity price-cents)))
             +
             (vals inventory)))
