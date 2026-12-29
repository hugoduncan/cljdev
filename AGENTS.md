cljdev allows an LLM to do rapid Clojure development. Rapid means fewer LLM
tokens per completed task. Quality `CLJDEV-Q1` defines this and how to measure it:
`systura/decisions/cljdev/qualities/CLJDEV-Q1-llm-tokens-per-task.md`.

Use systura to record project decisions that will affect more than the current session, in the `cljdev` model.

This is a Polylith workspace. Use `bb tasks` to list the project tasks. Commit hooks run
the format, lint and link checks; `bb code-format fix` repairs formatting.

Work independently.
