# Notes on fix-failing-test

**Cause:** `promotion/order-amount` puts the weights of the lines into a map. A Clojure
map with more than 8 entries does not keep its insertion order. `allocation/allocate`
gives spare cents to the first of the keys with equal fractions, so with more than 8
lines some cents go to the wrong lines.

**Symptom:** a cent of discount moves between lines with different tax rates. After
rounding, the tax and the total of the invoice are wrong by one cent. The committed
tests have at most 3 lines, so they pass.

**Correct fixes:** any that give spare cents by line number, such as a sorted map of
weights, or a comparison by key after the fraction.
