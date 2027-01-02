# CLJDEV-D37 Name the Skill cljdev

Revision: 1

## Subject

The name agents see in the skill list.

## Alternatives

- Keep the descriptive name `clojure-repl-feedback`.
- Use the command name `cljdev`.

## Chosen alternative

Use `cljdev` for the skill name, its directory and the ψ project link.
Keep the description and the commands unchanged for the rename.

## Rationale

The user identified the difference in names as a possible reason for low
use. An agent can now match a skill to the task in `bb tasks` by name.
The description still identifies Clojure and Babashka tasks.

## Consequences

Existing installations need to replace the old skill. The [earlier
trials](../../../../benchmarks/skill-use.md) did not compare names. We do
not know if the new name increases use or reduces the cost per task.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D31 — Put the Check Command in the Skill Description](CLJDEV-D31-put-the-check-command-in-the-skill-description.md)
