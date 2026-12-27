(ns cljdev.benchmark-invoice.money
  "Arithmetic on amounts in cents.")

(defn round-half-up
  "Returns the integer nearest to the non-negative rational x. Rounds a half up."
  [x]
  (long (quot (+ (* 2 x) 1) 2)))

(defn percent-of
  "Returns percent of cents, as integer cents."
  [percent cents]
  (round-half-up (/ (* percent cents) 100)))
