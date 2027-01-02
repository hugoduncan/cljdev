# CLJDEV-D38 State When and Why to Use cljdev

Revision: 1

## Subject

What agents see before they open the cljdev skill.

## Alternatives

- Start the description with the sequence of commands.
- Start with the tasks and the reason to use cljdev, then give the commands.

## Chosen alternative

Tell agents to use cljdev when they write, debug or refactor Clojure or
Babashka code or tests. Explain that a reused REPL runs the nearest tests
without a full suite. Keep the commands and say when to run each one.

## Rationale

The user asked for explicit instructions that explain when and why to use
cljdev. In the [description trial](../../../../benchmarks/skill-use.md),
no agent opened the skill. Agents need this information in the skill list.

## Consequences

The longer description adds input tokens. We have not measured its effect
on command use or cost per completed task.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D31 — Put the Check Command in the Skill Description](CLJDEV-D31-put-the-check-command-in-the-skill-description.md)
