# CLJDEV-Q2 Elapsed Time per Task

Revision: 1

## Subject

Clojure development tasks that an LLM does with cljdev.

## Characteristic

The elapsed time from the request until the task is complete and its result is verified. Less time is better.

This quality does not rank results. CLJDEV-Q1 ranks them by price. Elapsed time is reported with the price, so that a slow development loop is visible.

Source: the agent proposed the measure and its limited role, and the user agreed on 2026-12-27.

## Assessment method

Measure the same runs as CLJDEV-Q1, with the same tasks and the same isolation. For the sub-agent's session, report two values in seconds:

- **Total time:** from the timestamp of the first `:message` entry to the timestamp of the last one, in `:psi.agent-session/session-entries`.
- **Tool time:** the part of the total time in which at least one tool call was running. For each call, use `:psi.tool-lifecycle.summary/started-at` and `:psi.tool-lifecycle.summary/last-updated-at` in `:psi.agent-session/tool-lifecycle-summaries`. Count time once when calls overlap.

The rest of the total time is mostly the model's. It changes with the load on the provider, so use tool time to compare development loops. Compare times only for the same task, model and computer. Report a task that is not completed as a failure, not as a short time.

The agent chose this procedure. On 2026-12-27 it confirmed that psi returns these timestamps for a session. It has not yet been used for a benchmark run.

## Relationships

- Related to: [CLJDEV-Q1 — LLM Tokens per Task](CLJDEV-Q1-llm-tokens-per-task.md)
