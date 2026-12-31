# Development loops: results, 2026-12-31 UTC

All 18 solutions passed independent acceptance, full tests, lint and format.
No runs were excluded. **C had the shortest median tool time for both tasks.
It did not consistently cost less.** All six C agents used `bb verify` and
reported the correct suite size. None of the nine fix agents reproduced the
failure before editing.

[Plan](plan.md) · [Pre-run amendment](amendment.md) · [Run data](runs.csv)

- **A:** original skill, separate verification commands.
- **B:** revised skill and `bb verify` with full tool output.
- **C:** B with next steps on inner checks and a shorter verification report.

## Price and requests

Medians [minimum–maximum], three observations per cell except for warm
addition prices in A and B (two each). The two cold starts cost $0.13613
in A and $0.13342 in B. All other starts had cache reads. Total recorded
child cost was $1.426626. Normalised USD counts every input token at the
same rate, including those read from cache. It is not the actual price.

| Task | Condition | Actual warm USD | Normalised USD, all starts | Requests |
|---|---|---|---|---|
| Add | A | .07633 [.07395–.07871] | .3220 [.3158–.3224] | 5 [5–5] |
| Add | B | .07522 [.07344–.07701] | .3221 [.3175–.3773] | 5 [5–6] |
| Add | C | .07424 [.07253–.07773] | .3646 [.3152–.3688] | 6 [5–6] |
| Fix | A | .06993 [.05741–.08043] | .3441 [.3329–.4016] | 5 [5–6] |
| Fix | B | .06332 [.06099–.08143] | .4609 [.2630–.5281] | 7 [4–8] |
| Fix | C | .06951 [.06932–.07714] | .3323 [.3198–.3907] | 5 [5–6] |

Within-round differences in USD, later condition minus earlier, rounds 1–3.
Negative means cheaper. A dash excludes a cold/warm mismatch. Warm starts
still differed in how much of each request was cached.

| Task | Change | Actual | Normalised |
|---|---|---|---|
| Add | A → B | −.00271, −.00528, +.00306 | −.00033, −.00458, +.06151 |
| Add | B → C | —, +.00081, +.00072 | −.00688, +.04714, −.00850 |
| Add | A → C | —, −.00447, +.00378 | −.00721, +.04256, +.05300 |
| Fix | A → B | +.01149, +.00591, −.01945 | +.19520, +.05931, −.08103 |
| Fix | B → C | −.01211, +.01383, +.00852 | −.20836, −.07025, +.06923 |
| Fix | A → C | −.00061, +.01974, −.01092 | −.01316, −.01094, −.01180 |

## What the agents did

Medians for the whole task, not just the last command. Tool time counts
concurrent intervals once. Tool tokens count the text returned to the agent
with `o200k_base`, not the output of the underlying command before filtering.

| Task | Condition | Elapsed s | Tool s | Tool tokens |
|---|---|---:|---:|---:|
| Add | A | 28.55 | 11.39 | 1,756 |
| Add | B | 27.76 | 10.24 | 1,558 |
| Add | C | 24.25 | 7.51 | 1,421 |
| Fix | A | 25.07 | 9.69 | 3,216 |
| Fix | B | 27.59 | 11.67 | 3,141 |
| Fix | C | 21.24 | 7.29 | 2,885 |

| Condition | Runs with inner tests | Writes checked before next write or suite | Runs using verify after last edit | Discovery requests | Inspection requests |
|---|---:|---:|---:|---:|---:|
| A | 4/6 | 5/22 | unavailable | 6 | 1 |
| B | 3/6 | 3/21 | 4/6 | 5 | 3 |
| C | 5/6 | 5/21 | 6/6 | 4 | 0 |

Agents often wrote three files in one command before checking. Count each
file write separately. Run 05B tried `check` outside the project; no tests
ran. Discovery counts requests that ran `bb tasks`, even in a compound
command. Inspection counts reruns without edits to filter results. Four
`verify` runs stopped at lint. All four agents fixed the code and retried.

**Additional observation:** Agents piped results through `tail` or `grep`.
The last namespace had 24 passing assertions. Run 06A called that 24 tests;
07B presented 24 passes as the suite result. All independent suites ran 73
tests. A short final line can help even when the agent filters the output.

## Execution and limits

One machine, psi `9723fdf20`, `claude-opus-5-5` low, 15:11:57–15:24:21 UTC
including setup and independent checks. Confirmed two system prompts (A and
B/C), three Git trees and the exact task texts. The runner used the planned
RPC command and waited for each child. A clean reset removed the previous
lint cache rather than running lint to refresh it. No retries or replacements
of experimental units. Some pipelines hid the underlying exit status. We
used visible results and independent checks, not the pipeline status, and
cannot certify every individual command's exit code.

The small sample cannot distinguish the effects of the skill from task
availability or of the two feedback changes from each other. Agents chose
their commands. They did not all see the same output. Do not extrapolate
the [single-report token reduction](../verify-feedback.md) to task cost.
