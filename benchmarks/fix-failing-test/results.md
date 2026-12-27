# Results of fix-failing-test

Fixture: Git tree `908c6dfbae89` of `components/benchmark-invoice`.

| Run | Date | Model | Thinking | Cache at start | Result | Requests | Input | Output | Cache read | Cache write | Price (USD) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-27 | claude-opus-5-5 | low | cold | discarded | 5 | 12 | 1,637 | 56,990 | 17,170 | 0.130 |
| 2 | 2026-12-27 | claude-opus-5-5 | low | warm | pass | 5 | 12 | 1,390 | 66,339 | 6,306 | 0.073 |
| 3 | 2026-12-27 | claude-opus-5-5 | low | warm | pass | 8 | 18 | 1,889 | 110,155 | 6,564 | 0.093 |
| 4 | 2026-12-27 | claude-opus-5-5 | low | warm | pass | 5 | 12 | 1,647 | 67,656 | 7,004 | 0.082 |

## Notes

- **Run 1:** discarded. The lint found a second copy of the failing test in
  `benchmarks/`, and the sub-agent used a request to examine the warnings. The copy is
  now a `.txt` file. The fix itself was correct.
- **Runs 2 to 4:** the prices are not comparable, because each run reused cached content
  from the runs before it.
- **Runs 2 and 3:** the sessions were gone before their tool calls were checked, so it
  is not confirmed that these runs did not read `benchmarks/`.
- **Difficulty:** in runs 1 and 4 the sub-agent read the whole component with its first
  command, and then wrote the fix without a run of the failing test. It did not use the
  project REPL. All four runs found the correct cause.
