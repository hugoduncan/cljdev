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

## Skill description trial, 2026-12-31 UTC

[Method and descriptions A and B](../skill-use.md). All runs passed with
`claude-opus-5-5`, low thinking. Checks count actual `bb cljdev check` runs.
Times are in seconds. Cache state varied. Do not rank these runs by price.

| Run | Skill | Checks | Cache at start | Requests | Input | Output | Cache read | Cache write | USD | Total time | Tool time |
|---|---|---|---|---|---|---|---|---|---|---|---|
| S1 | B | 1 | cold | 4 | 10 | 1,375 | 43,507 | 16,841 | 0.1204 | 18.47 | 5.48 |
| S2 | A | 0 | cold | 7 | 16 | 1,721 | 90,836 | 18,330 | 0.1443 | 25.47 | 9.24 |
| S7 | A | 0 | warm | 7 | 16 | 1,982 | 100,281 | 6,524 | 0.0924 | 28.81 | 9.74 |
| S8 | B | 0 | warm | 6 | 14 | 1,608 | 87,892 | 6,459 | 0.0821 | 26.21 | 10.73 |

In S1 the check ran five tests in two namespaces and passed. In S8 the agent went straight to the full suite. Neither run reproduced the failure before the fix.
