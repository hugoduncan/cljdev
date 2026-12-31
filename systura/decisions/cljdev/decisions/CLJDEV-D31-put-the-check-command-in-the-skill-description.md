# CLJDEV-D31 Put the Check Command in the Skill Description

Revision: 1

## Subject

How the `clojure-repl-feedback` skill tells an agent when to run the inner check.

## Alternatives

- Name the tool in the description and put the project command and sequence only in the instructions.
- Give the command and its place in the sequence in the description.

## Chosen alternative

Put `bb cljdev check` and the installed alternative in the description. Tell
agents to check saved edits before the full suite. Keep the full suite and
the fallback instructions in the skill.

## Rationale

The user asked for an experiment to increase use of cljdev. In the
[trial](../../../../benchmarks/skill-use.md), the agents could see the
description even when they did not open the skill. The project command
lets them check an edit in the same shell call.

## Consequences

Observed: more runs included a check after an edit. The experiment did not
establish a lower price per completed task. The longer description also
uses prompt space on tasks that do not need cljdev.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D11 — Run the Inner Loop as a Shell Command](CLJDEV-D11-run-the-inner-loop-as-a-shell-command.md)
