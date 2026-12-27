(ns cljdev.benchmark-invoice.interface
  "Invoices for orders. All amounts are integers, in cents.

   A price list is a map from SKU to product. A product is a map:
     :category     keyword, selects the promotions and the tax rate
     :unit-cents   the price of one
     :breaks       optional, a vector of {:at quantity :unit-cents price}.
                   The price applies from that quantity up.

   An order is a map:
     :lines        a vector of {:sku :quantity}
     :promotions   optional, a vector of promotions, applied in order:
                   {:type :category-percent :category c :percent p}
                   {:type :order-amount :cents n}
     :tax-rates    a map from category to percent"
  (:require [cljdev.benchmark-invoice.order :as order]
            [cljdev.benchmark-invoice.pricing :as pricing]
            [cljdev.benchmark-invoice.promotion :as promotion]
            [cljdev.benchmark-invoice.summary :as summary]
            [cljdev.benchmark-invoice.tax :as tax]))

(defn invoice
  "Returns the invoice for order: a map with :lines and :totals.

   Each line has :line, :sku, :category, :quantity, :unit-cents, :gross-cents,
   :discount-cents, :net-cents and :tax-cents. The lines are in the sequence of
   the order, and repeated SKUs are one line.
   Throws ExceptionInfo when the order is not valid."
  [price-list {:keys [lines promotions tax-rates]}]
  (->> (order/number-lines lines)
       (pricing/price-lines price-list)
       (promotion/apply-promotions promotions)
       (tax/add-tax tax-rates)
       summary/summarize))
