# Cache amendment, 2026-12-31 UTC, before collection

To reduce elapsed time, run the [18 planned assignments](plan.md) in the
same order without waiting for the cache to expire. Reuse the same temporary
clone path for cache locality, resetting the working copy between sessions.
Start a fresh psi process and private REPL each time. No unmeasured warm-up
request. Classify the first request of each run from its actual cache reads.

Report actual USD and all four token counts. Compare actual prices only
within the same starting cache class. Warm runs can still differ in the
amount of reuse. Also compare the following hypothetical cost for successful
runs of each task, including across cache classes, in matched rounds:

    (4 × (input + cache read + cache write) + 20 × output) / 1,000,000

These are the model's ordinary input and output rates in USD. This calculation
removes cache discounts and write premiums, not repeat requests. Do not use
it to rank actual expenditure or as an estimate of a cold-cache run.
All other sampling, exclusion and analysis rules stay unchanged.
