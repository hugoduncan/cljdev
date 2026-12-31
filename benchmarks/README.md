# Benchmarks

Tasks that measure `CLJDEV-Q1`, LLM tokens per task. That
[quality](../systura/decisions/cljdev/qualities/CLJDEV-Q1-llm-tokens-per-task.md)
defines the measure and how to isolate it by model. Each run also reports
[`CLJDEV-Q2`](../systura/decisions/cljdev/qualities/CLJDEV-Q2-elapsed-time-per-task.md),
elapsed time, which does not rank results.

| Task | Fixture | Work |
|---|---|---|
| [add-function](add-function/prompt.md) | `components/benchmark-inventory` | Add a function with tests |
| [fix-failing-test](fix-failing-test/prompt.md) | `components/benchmark-invoice` | Find and fix the cause of a failing test |
| [find-distant-cause](find-distant-cause/prompt.md) | psi, at an old commit | Find a real bug in a large project from its symptom |

The source of `benchmark-invoice` has a deliberate bug that its committed tests do not
find. Do not fix it, and do not describe it outside `benchmarks/`, because a sub-agent
could read the description.

Do not change a task or its fixture after results are recorded for it. Make a new
task instead, because the results are no longer comparable.

See [Measure both loops](skill-use.md#measure-both-loops) to compare how agents
use `bb cljdev check` and `bb verify` on the first two tasks. The
[reporting trial](verify-feedback.md) checks whether the agent can report
the test totals and warnings.

See the [18-run comparison](loops-2026-12-31/results.md) for results with
separate checks, `bb verify` and shorter feedback.

## Run a task

Do these steps from the measuring session.

1. Wait until more than 5 minutes after the last run, so that the prompt cache is
   cold. Runs that follow closely reuse cached content from each other, which makes
   the later ones cheaper. Start with a clean Git working tree. Stop and start the
   project REPL, so that it has no state from an earlier run.

   For `fix-failing-test`, then add the failing test to the fixture. The copy in
   `benchmarks/` is a `.txt` file so that lint and format checks do not find it:

   ```sh
   cp benchmarks/fix-failing-test/large_order_test.clj.txt \
     components/benchmark-invoice/test/cljdev/benchmark_invoice/large_order_test.clj
   ```

   For `find-distant-cause`, export the psi source to `/private/tmp/bench/psi`:

   ```sh
   benchmarks/find-distant-cause/setup.sh PATH-TO-PSI-REPOSITORY
   ```

2. Copy `.psi/metrics.edn` to a temporary file.
3. Give the exact text of the task's `prompt.md` to the `sub-agent` workflow, with
   `delegate` in `sync` mode. Add nothing to it.
4. Compare `.psi/metrics.edn` with the copy, for the sub-agent's model only.
5. Check the result. All of these must pass, or the run is a failure:

   ```sh
   clojure -M:dev:test benchmarks/<task>/check.clj
   bb test && bb code-lint && bb code-format check
   git status --short   # only the fixture has changed
   ```

   For `find-distant-cause`, run `benchmarks/find-distant-cause/check.sh` instead.

6. Do this before the next run, because psi drops the sub-agent's session later. Get
   the session ID from `:psi.runtime-session/list` with `psi-tool`. For that session,
   query `:psi.agent-session/usage-cost-total` for the price. For all the tool calls,
   query `:psi.tool-lifecycle.summary/parsed-args` in
   `:psi.agent-session/tool-lifecycle-summaries`. Do not use `recent-tool-calls`,
   because it has only the last 15. Get the total time and the tool time as `CLJDEV-Q2`
   defines them. Confirm that the sub-agent did not read
   `benchmarks/` or, for `find-distant-cause`, another copy of psi. If it did, discard
   the run.
7. Record the run in the task's `results.md`, with its total time and tool time. Say
   whether the prompt cache was cold: the first request then has no cache read tokens.
   Compare the price only with runs that started in the same cache state.
8. Remove the result with `git restore` and `git clean` on the fixture's directory.
   For `find-distant-cause`, run `setup.sh` again.
   Then run `bb code-lint`, because the clj-kondo cache in `.clj-kondo/.cache` keeps
   names from the result.
