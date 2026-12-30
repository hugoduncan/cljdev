# CLJDEV-D29 Show Help for One Command

Revision: 1

## Subject

How a developer or agent gets instructions for a cljdev command.

## Alternatives

- Show all instructions for every help request.
- List commands in the overview and show details for one command on request.

## Chosen alternative

Show the overview for `cljdev --help` or no arguments. For each command,
accept `COMMAND --help`, `COMMAND -h` and `help COMMAND`. Show its usage
and description without running it. Help needs no project and exits with 0.

## Rationale

The user requested command-specific help. An agent that needs one command's
options can read them without processing instructions for other commands.

## Consequences

Expected: a new command needs an overview entry and its own help text.
A reader who starts with the overview needs a second call for details.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
