# Benchmarks

Tasks that measure `CLJDEV-Q1`, LLM tokens per task. That
[quality](../systura/decisions/cljdev/qualities/CLJDEV-Q1-llm-tokens-per-task.md)
defines the measure and how to isolate it by model.

| Task | Fixture | Work |
|---|---|---|
| [add-function](add-function/prompt.md) | `components/benchmark-inventory` | Add a function with tests |

Do not change a task or its fixture after results are recorded for it. Make a new
task instead, because the results are no longer comparable.

## Run a task

Do these steps from the measuring session.

1. Start with a clean Git working tree. Stop and start the project REPL, so that
   it has no state from an earlier run.
2. Copy `.psi/metrics.edn` to a temporary file.
3. Give the exact text of the task's `prompt.md` to the `sub-agent` workflow, with
   `delegate` in `sync` mode. Add nothing to it.
4. Compare `.psi/metrics.edn` with the copy, for the sub-agent's model only.
5. Check the result. All of these must pass, or the run is a failure:

   ```sh
   clojure -M:dev:test benchmarks/add-function/check.clj
   bb test && bb code-lint && bb code-format check
   git status --short   # only the fixture has changed
   ```

6. Query `:psi.agent-session/session-entries` for the sub-agent's session with
   `psi-tool`. `:psi.runtime-session/list` gives the session ID. The entries have the
   tool calls, and the tokens and price of each request. Confirm that the sub-agent
   did not read `benchmarks/`. If it did, discard the run.
7. Record the run in the task's `results.md`. Say whether the prompt cache was cold:
   the first request then has no cache read tokens. Compare the price only with runs
   that started in the same cache state.
8. Remove the result with `git restore` and `git clean` on the fixture's directory.
   Then run `bb code-lint`, because the clj-kondo cache in `.clj-kondo/.cache` keeps
   names from the result.
