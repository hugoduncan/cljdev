# CLJDEV-D30 Make Project Setup Discoverable from the CLI

Revision: 1

## Subject

How an agent learns to use cljdev when it has the executable but no skill or README.

## Alternatives

- Refer the agent to external documentation.
- Include all instructions in the overview.
- Link to short help topics and report the settings for the next run separately.

## Chosen alternative

List `help workflow` and `help config` in the overview. Both work without a
project. Report an unknown topic as an error. Direct configuration errors to
`help config`.

Use `config` to show the resolved settings for the next run without starting
or changing a REPL. Use the same rules as startup. Do not print the manifest
contents. Keep `status` for the current process.

## Rationale

The user wants agents to discover configuration and workflow from the command.
An agent can request just the instructions it needs. It can check the effect
of an edit before it runs tests, even when a REPL still uses the old settings.

## Consequences

Observed: in a project with both manifests, `config` showed the JVM default,
then the explicit Babashka selection and the excluded directory. The REPL
remained stopped. This does not establish how many tokens an agent will use.

Expected: changes to settings and test results also require help updates.
`config` does not check whether dependencies resolve or tests load.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D29 — Show Help for One Command](CLJDEV-D29-show-help-for-one-command.md)
