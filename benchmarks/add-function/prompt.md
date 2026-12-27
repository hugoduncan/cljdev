Add a function `reorder-list` to the interface of the `benchmark-inventory` component, with tests.

`(reorder-list inventory)` returns a vector with one map for each item whose `:quantity` is less than its `:reorder-level`. Each map has exactly these keys:

- `:sku`: the SKU of the item
- `:shortage`: the `:reorder-level` less the `:quantity`

Put the largest shortage first. Order equal shortages by SKU, ascending. Leave out items that have no `:reorder-level`. Return an empty vector when there is nothing to reorder.

Follow the conventions of the component. The task is complete when the function and its tests are written, and all the tests, the lint and the format check pass. Do not commit.
