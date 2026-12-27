# CLJDEV-Q1 LLM Tokens per Task

Revision: 1

## Subject

Clojure development tasks that an LLM does with cljdev.

## Characteristic

Rapidity: the number of LLM tokens used to complete a task. Fewer tokens is more rapid.

Source: the user, 2026-12-27.

## Assessment method

Give an LLM a defined Clojure development task. Count the tokens that it uses from the request until the task is complete and its result is verified. The unit is tokens per completed task. Report a task that is not completed as a failure, not as a low count.

Compare counts only for the same task and the same model, because both change the count. The agent added this condition and the rule for failed tasks.

Unknown: which tokens count. Open question: are input, output and cached input tokens added equally, weighted, or reported separately?

Unknown: the tasks. Open question: which tasks represent Clojure development?
