(ns cljdev.benchmark-inventory.interface
  "Stock levels of the items in a shop.

   An inventory is a map from SKU to item. An item is a map with these keys:
     :sku             string, identifies the item
     :quantity        integer, the number in stock
     :price-cents     integer, the price of one
     :reorder-level   optional integer, the least number to keep in stock"
  (:require [cljdev.benchmark-inventory.core :as core]))

(defn add-item
  "Returns inventory with item. Adds to the quantity when the SKU is present."
  [inventory item]
  (core/add-item inventory item))

(defn remove-stock
  "Returns inventory with quantity fewer of the item that has sku.
   Throws ExceptionInfo when the SKU is unknown or the stock is too low."
  [inventory sku quantity]
  (core/remove-stock inventory sku quantity))

(defn total-value
  "Returns the value in cents of all the stock."
  [inventory]
  (core/total-value inventory))
