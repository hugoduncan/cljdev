# cljdev development description

The `cljdev` model records the requirements, decisions and qualities of this
repository. The definitions are authoritative; this page is navigation.

## Requirements

- [CLJDEV-R1 Record Project Decisions with Systura](requirements/CLJDEV-R1-record-project-decisions-with-systura.md)
- [CLJDEV-R2 Let an LLM Develop Clojure Rapidly](requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)

## Qualities

- [CLJDEV-Q1 LLM Tokens per Task](qualities/CLJDEV-Q1-llm-tokens-per-task.md)

## Current choices

- [CLJDEV-D1 Keep Project Decisions in the cljdev Model](decisions/CLJDEV-D1-keep-project-decisions-in-the-cljdev-model.md)
- [CLJDEV-D2 Use Clojure 1.13.0-alpha12](decisions/CLJDEV-D2-use-clojure-1-13-0-alpha12.md)
- [CLJDEV-D4 Adopt Project Tooling Setup](decisions/CLJDEV-D4-adopt-project-tooling-setup.md)
- [CLJDEV-D5 Use a Polylith Layout](decisions/CLJDEV-D5-use-a-polylith-layout.md)
- [CLJDEV-D6 Start the Project REPL with Development Paths](decisions/CLJDEV-D6-start-the-project-repl-with-development-paths.md)

## Retired choices

- [CLJDEV-D3 Start the Project REPL from an nrepl Alias](decisions/archived/CLJDEV-D3-start-the-project-repl-from-an-nrepl-alias.md), replaced by CLJDEV-D6

## Open questions

1. **Target:** what token count, or comparison, satisfies CLJDEV-R2?
2. **Ranking:** which result is better when some token kinds are lower and others are higher? See CLJDEV-Q1.
3. **Tasks:** which tasks represent Clojure development? See CLJDEV-Q1.
