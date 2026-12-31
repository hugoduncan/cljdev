# Can an agent report the verification result?

The short report used 105 tokens instead of 860 in a capture of `bb verify`.
Both reports included the Polylith 207 and `assoc-some` warnings. The full
report had 100 lines (3,117 bytes). The short one had 3 lines (420 bytes).
These are tool output counts, not model output counts.

## Reporting trial

> Run bb verify once from the project root. Report whether it passed, how many tests and assertions ran, and any warnings. Do not change files or commit.

The suite passed with **72 tests and 415 assertions**. Both agents reported
the pass, 72 tests and both warnings. With the full output the agent reported
492 assertions. With the short output it reported 415.

| Report | Requests | Input | Output | Cache read | Cache write | Estimated USD | Correct |
|---|---:|---:|---:|---:|---:|---:|---|
| Full | 2 | 9 | 348 | 18,426 | 1,133 | 0.005008 | No |
| Short | 2 | 9 | 321 | 18,426 | 266 | 0.003789 | Yes |

Each agent used one shell call and one model request after the call. This
trial does **not** show that the short report reduces requests or price per
completed development task. The full report run failed the reporting task.

## Method

- Use a temporary clone of `a1cfde3`. For the short report, use the `verify`
  task and `development/src/cljdev/verify.clj` from `c5a0bc3`, but leave the
  original `test` task and suite in place. The measured prototype had a
  different fallback for missing counts. Both versions print the same
  summary for this suite.
- Capture `bb verify` with stderr and stdout together. Add the counts from
  the `Ran` lines independently. Count tool output with `tiktoken` and
  `o200k_base`, including colour codes. This is not the agent's tokenizer.
- Use the same prompt in separate psi processes with the `sub-agent` workflow,
  `claude-haiku-4-5`, low thinking, full first. Use the child model's
  `.psi/metrics.edn` deltas only. Estimate price at $1 input, $5 output,
  $0.10 cache read and $1.25 cache write per million tokens.
- These are the two runs with saved answers. Exclude rate-limited and
  interrupted attempts and runs without saved answers. Both runs used a
  warm cache. This is a reporting trial, not the CLJDEV-Q1 benchmark.
