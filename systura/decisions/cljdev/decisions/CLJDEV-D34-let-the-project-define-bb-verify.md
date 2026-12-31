# CLJDEV-D34 Let the Project Define bb verify

Revision: 1

## Subject

How an agent starts the outer development loop.

## Alternatives

- Ask the agent to find and run each check.
- Add a cljdev command and configure it for each project.
- Use the same Babashka task name in each project.

## Chosen alternative

The project defines `verify` in `bb.edn`. Run `bb verify` without arguments
from the project root. The task runs the project's checks for a commit.
It reports failures and exits with zero only if all checks pass. It does
not commit.

The skill tells the agent to run `bb cljdev check` after edits and `bb verify`
when the task looks complete. If the project has no `verify` task, follow
its documented checks. A REPL run does not replace the full test suite in a
fresh process.

## Rationale

The user proposed a common task name. The project already knows which tools
to run and in what order. A common name lets the agent start verification in
one request without a second configuration system in cljdev.

## Consequences

Each project maintains its task and commit hooks. The convention alone does
not enforce verification at commit time or send failed tests back to the REPL.
Measure the effect on completed tasks rather than assuming a lower cost.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D18 — Enforce the Outer Loop with Pre-commit Checks](CLJDEV-D18-enforce-the-outer-loop-with-pre-commit-checks.md)
- Related to: [CLJDEV-D31 — Put the Check Command in the Skill Description](CLJDEV-D31-put-the-check-command-in-the-skill-description.md)
