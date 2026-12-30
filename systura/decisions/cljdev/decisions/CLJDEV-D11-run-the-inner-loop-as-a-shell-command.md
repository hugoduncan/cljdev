# CLJDEV-D11 Run the Inner Loop as a Shell Command

Revision: 1

## Subject

How an LLM starts an inner development loop check.

## Alternatives

- A shell command that uses the project's REPL.
- A function that the LLM calls in the REPL.

## Chosen alternative

A babashka command, `cljdev check`, installed with `bbin`. It uses the project's running REPL. If there is none, it starts one.

## Rationale

A shell command can follow an edit in the same request. In the benchmark runs whose tool calls were checked, the LLM used only the shell and never the REPL. babashka starts quickly.

Source: the agent proposed the command, its name, its installation and the start of a REPL, and the user accepted them on 2026-12-27.

## Consequences

Expected: any LLM tool that has a shell can use the check. A user needs babashka. A REPL that the command starts continues to run after the command ends.

In this workspace, use `bb cljdev check`. The user chose the same project-local task the skill recommends for other projects. It runs the checkout's `projects/cljdev` rather than an installed version.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
