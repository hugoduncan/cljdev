# CLJDEV-Q1 LLM Tokens per Task

Revision: 3

## Subject

Clojure development tasks that an LLM does with cljdev.

## Characteristic

Rapidity: the number of LLM tokens used to complete a task. Fewer tokens is more rapid.

Source: the user, 2026-12-27.

## Assessment method

Give an LLM a defined Clojure development task. Count the tokens that it uses from the request until the task is complete and its result is verified. The unit is tokens per completed task. Report a task that is not completed as a failure, not as a low count.

Compare counts only for the same task and the same model, because both change the count. The agent added this condition and the rule for failed tasks.

Report input, output, cache read and cache write tokens separately, with the number of requests. Do not report only a total: the state of the prompt cache moves tokens between cache read and cache write.

Isolate the count by model:

1. Do the task with the psi `sub-agent` workflow. The `sub-agent` profile in `.psi/project.edn` sets its model. That model must differ from the model of the session that measures.
2. Do one task at a time. Use the sub-agent's model for nothing else in this worktree during the task.
3. Read `.psi/metrics.edn` before the task starts and after the `delegate` call returns. The result is the difference in the row for the sub-agent's model, under `:tokens` for tokens and under `:providers` for requests. Rows accumulate across runs, and psi adds tokens to a row only when a turn finishes.
4. Check the result from the measuring session. The sub-agent's own verification counts; this check does not.

Do not use the tool counts in `.psi/metrics.edn` for a task, because they are not separated by model.

Source: the user proposed isolation by model on 2026-12-27. The agent added the procedure and the separate token kinds, and the user accepted them. A trial on that date with one shell command changed only the sub-agent model's token row: 6 input, 67 output, 10,198 cache read and 10,271 cache write tokens in 2 requests. Almost all of that is the prompt sent with each request, so the number of requests has a large effect on small tasks.

Rank results by price: the lower total price in USD is the better result. Price gives each token kind a weight, so it decides when some kinds are lower and others are higher. psi records the price of each request in the sub-agent's session entries, under `:usage :cost :total`. Add the prices of all the task's requests.

Compare prices only when both of these are the same:

- The state of the prompt cache at the start. It is cold when the first request reads no tokens from the cache. In the first trial of the `add-function` benchmark, writing the starting prompt to a cold cache was about 44% of the price.
- The prices per token. If they change, calculate both results again from the token counts with one set of prices.

Source: the user chose price on 2026-12-27. The agent added the two conditions.

Unknown: the tasks. Open question: which tasks represent Clojure development?
