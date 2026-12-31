# Results of add-function

Fixture: Git tree `df8cbbf28993` of `components/benchmark-inventory`.

| Run | Date | Model | Thinking | Cache at start | Result | Requests | Input | Output | Cache read | Cache write | Price (USD) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| trial-1 | 2026-12-27 | claude-opus-5-5 | low | cold | pass | 5 | 12 | 1,733 | 49,391 | 14,524 | 0.117 |
| 2 | 2026-12-27 | claude-opus-5-5 | low | warm | pass | 5 | 12 | 1,755 | 59,499 | 4,480 | 0.069 |
| 3 | 2026-12-27 | claude-opus-5-5 | low | warm | pass | 4 | 10 | 1,618 | 44,962 | 4,133 | 0.062 |
| 4 | 2026-12-27 | claude-opus-5-5 | low | warm | pass | 5 | 12 | 1,777 | 62,645 | 1,403 | 0.055 |

## Notes

- **trial-1:** started with a cold prompt cache. The first request had about 10,400
  tokens of prompt, and each later request sent them again. That is about 52,000 of the
  65,660 tokens. The four tool calls were: find the files, read them, write the code and
  check it, and run all the checks again. The sub-agent did not use the project REPL.
- **Runs 2 to 4:** the prices are not comparable, because each run reused cached content
  from the runs before it. In run 4, the second and third requests wrote no tokens to
  the cache. With a cold cache, run 4 would cost about 0.118, almost the same as trial-1.

## Skill description trial, 2026-12-31 UTC

[Method and descriptions A and B](../skill-use.md). All runs passed with
`claude-opus-5-5`, low thinking. Checks count actual `bb cljdev check` runs.
Times are in seconds. Cache state varied. Do not rank these runs by price.

| Run | Skill | Checks | Cache at start | Requests | Input | Output | Cache read | Cache write | USD | Total time | Tool time |
|---|---|---|---|---|---|---|---|---|---|---|---|
| S3 | A | 0 | warm | 6 | 14 | 2,439 | 79,814 | 5,203 | 0.0908 | 33.51 | 13.53 |
| S4 | B | 1 | warm | 6 | 14 | 2,400 | 79,981 | 4,871 | 0.0884 | 32.38 | 12.04 |
| S5 | B | 1 | warm | 5 | 12 | 2,070 | 64,834 | 3,985 | 0.0743 | 27.93 | 10.99 |
| S6 | A | 0 | warm | 6 | 14 | 2,258 | 76,621 | 4,170 | 0.0814 | 28.28 | 9.50 |

In S4 and S5 the check ran one test in one namespace and passed. The agent did not repeat it after later edits.

## Development loop comparison, 2026-12-31 UTC

[Method, comparisons and caveats](../loops-2026-12-31/results.md) · [Per-run data](../loops-2026-12-31/runs.csv)

All nine runs passed. Do not compare cold and warm prices. Times are in seconds.

| Run | Cache | Requests | Input | Output | Cache read | Cache write | USD | Total time | Tool time |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 01A | cold | 5 | 12 | 2191 | 53314 | 16319 | 0.1361258 | 28.549 | 10.247 |
| 02B | cold | 5 | 12 | 2132 | 53853 | 15992 | 0.1334186 | 27.758 | 10.239 |
| 03C | warm | 5 | 12 | 1970 | 64916 | 4019 | 0.0725262 | 23.46 | 7.426 |
| 07B | warm | 5 | 12 | 2061 | 65221 | 3825 | 0.0734372 | 26.023 | 9.052 |
| 08C | warm | 6 | 14 | 1978 | 77415 | 3829 | 0.074244 | 24.246 | 7.51 |
| 09A | warm | 5 | 12 | 2219 | 65149 | 4251 | 0.0787128 | 29.622 | 11.936 |
| 13C | warm | 6 | 14 | 2126 | 77621 | 3925 | 0.0777252 | 26.591 | 8.71 |
| 14A | warm | 5 | 12 | 1957 | 64781 | 4361 | 0.0739492 | 27.835 | 11.385 |
| 15B | warm | 6 | 14 | 1995 | 80121 | 4206 | 0.0770102 | 29.821 | 13.393 |
