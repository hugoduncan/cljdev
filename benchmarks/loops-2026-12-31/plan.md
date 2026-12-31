# Development loops: exploratory plan, 2026-12-31 UTC

Does a project verification task and a shorter report change the cost of a
correctly completed task? Do agents use the two loops without prompting?

## Conditions

Start every run from `949108c` in a temporary clone. Use the same machine,
psi, `sub-agent` workflow, Anthropic `claude-opus-5-5` with low thinking,
[addition](../add-function/prompt.md) and [fix](../fix-failing-test/prompt.md).
Do not change the fixtures, task prompts or independent acceptance checks.

- A: existing skill and commands, no `verify` task.
- B: take `bb.edn` and the feedback skill from `a1cfde3`.
- C: use B with the `verify` task body, report namespace and CLI feedback
  from `eea09f1`. Keep the same test suite: update only the expected failure
  text in the existing renderer test. Do not add the new tests or change
  `bb test`. Keep other files, including project instructions, fixed.

A to B measures the skill and task together. B to C measures the two feedback
changes together. A to C measures their combined effect. No shared helper or
new failure-recovery fixture is part of this trial.

## Sample and stopping rule

One unit is one independent agent session. Use three rounds. In each round
run the addition and then the fix. Use ABC, BCA, CAB for the addition and
CBA, ACB, BAC for the fix. Stop at 18 assignments. Do not replace failures
or exclusions. Pause on infrastructure failure (including a missing model or
measurement failure). Keep partial records. Do not change the model mid-trial.

## Procedure

Follow the [benchmark procedure](../README.md#run-a-task). Start a fresh psi
process and private REPL for each run. Leave more than five minutes between
runs. Use the RPC delegate command and wait for the child before proceeding,
rather than running the workflow from the measuring session's checkout.
Check the skill description and prompt. Save child usage, request counts,
price, timestamps, tool calls, outputs, diffs and acceptance logs outside
the clone. Keep the original records private and publish per-run data.

Use [both-loop scoring](../skill-use.md#measure-both-loops). Count a command
only if executed. Record failed verification, retries and incorrect claims.
Count requests with tools that search for verification commands or examine
results separately from running checks. Count tool result text with
`o200k_base` as a proxy, not as billed tokens. Measure total and overlapping
tool time per CLJDEV-Q2. Check acceptance independently, outside agent cost.

## Analysis

Report successes, failures and exclusions by task and condition. Exclude
contamination (reading benchmark solutions or prompts), wrong treatments and
incomplete instrumentation from comparisons. Keep ordinary task failures in
the success counts. Compare price only for successful runs of the same task
with the same initial cache state, model and rates. Use first-request cache
reads to classify the cache; do not assume that a delay guarantees a cold run.
Report medians and observed ranges for cost and requests. For A–B, B–C and
A–C show within-round price differences where matched, and how many pairs
qualify. Report time and token counts separately. With at most three pairs
per comparison, show variation rather than infer significance. Do not rank
incomplete work as cheaper or attribute a difference to one part of a bundle.
