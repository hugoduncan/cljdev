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
