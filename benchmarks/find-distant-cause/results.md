# Results of find-distant-cause

Source: psi at commit `e6ee11898`, about 71,000 lines of Clojure without tests.

| Run | Date | Model | Thinking | Cache at start | Result | Requests | Input | Output | Cache read | Cache write | Price (USD) |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 2026-12-27 | claude-opus-5-5 | low | cold | pass | 24 | 50 | 6,044 | 709,153 | 43,216 | 0.479 |

## Notes

- **Run 1:** the 23 tool calls were, in sequence:
  - 10 to find the cause, all with `grep`, `sed` and `cat`
  - 4 to write the fix and the test, and to read the code for them
  - 4 to learn how the tests run, to run one namespace, and to run it without the fix
  - 5 to run the full suites. The first attempts stopped early without a summary.
- The sub-agent did not use a REPL. It made the fix in `execution-services`, a different
  place from the fix in psi.
