(ns cljdev.benchmark-invoice.allocation
  "Division of an amount into parts.")

(defn- exact-share
  [cents total [k weight]]
  (let [exact (/ (* cents weight) total)
        whole (long (quot exact 1))]
    {:key k :whole whole :fraction (- exact whole)}))

(defn allocate
  "Divides cents between the keys of weights, in proportion to their weights.
   Returns a map from key to integer cents. The parts add up to cents.

   Each key gets the whole cents of its exact share. The cents that remain go
   one each to the keys with the largest fractions. Of keys with equal
   fractions, the first ones get them."
  [cents weights]
  (let [total  (reduce + (vals weights))
        shares (mapv (partial exact-share cents total) weights)
        spare  (- cents (transduce (map :whole) + shares))
        extra  (into #{}
                     (comp (map :key) (take spare))
                     (sort-by (comp - :fraction) shares))]
    (into {}
          (map (fn [{:keys [key whole]}]
                 [key (if (extra key) (inc whole) whole)]))
          shares)))
