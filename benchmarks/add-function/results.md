# Results of add-function

Fixture: Git tree `df8cbbf28993` of `components/benchmark-inventory`.

| Run | Date | Model | Thinking | Result | Requests | Input | Output | Cache read | Cache write | Price (USD) |
|---|---|---|---|---|---|---|---|---|---|---|
| trial-1 | 2026-12-27 | claude-opus-5-5 | low | pass | 5 | 12 | 1,733 | 49,391 | 14,524 | 0.117 |

## Notes

- **trial-1:** started with a cold prompt cache. The first request had about 10,400
  tokens of prompt, and each later request sent them again. That is about 52,000 of the
  65,660 tokens. The four tool calls were: find the files, read them, write the code and
  check it, and run all the checks again. The sub-agent did not use the project REPL.
