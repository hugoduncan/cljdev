(ns cljdev.benchmark-invoice.order
  "The lines of an order.")

(defn- check-line
  [{:keys [sku quantity] :as line}]
  (when-not (and (string? sku) (pos-int? quantity))
    (throw (ex-info "Invalid order line" {:line line})))
  line)

(defn- merge-repeats
  "Returns lines with one line for each SKU, at the place of its first line."
  [lines]
  (let [quantities (reduce (fn [m {:keys [sku quantity]}]
                             (update m sku (fnil + 0) quantity))
                           {}
                           lines)]
    (into []
          (comp (map :sku)
                (distinct)
                (map (fn [sku] {:sku sku :quantity (get quantities sku)})))
          lines)))

(defn number-lines
  "Returns the order's lines without repeats, and with :line numbers from 1."
  [lines]
  (when (empty? lines)
    (throw (ex-info "Order has no lines" {})))
  (into []
        (map-indexed (fn [i line] (assoc line :line (inc i))))
        (merge-repeats (mapv check-line lines))))
