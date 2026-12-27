# CLJDEV-D8 Fix Formatting and Lint in the Outer Loop

Revision: 1

## Subject

What the outer development loop does with formatting and lint problems.

## Alternatives

- Fix the problems that a tool can fix, and report the others.
- Only report the problems.

## Chosen alternative

The outer loop fixes formatting problems, and lint problems that a tool can fix automatically. It lists the files that it changed. It reports the lint problems that remain as a failure. It makes the fixes before it runs all the tests, so that the tests run on the final files.

The inner loop does not change files.

## Rationale

An automatic fix saves the LLM the requests that it would use to read the report and make the same change.

Source: the agent proposed this for formatting. The user extended it to linting on 2026-12-27. The agent added the limit to automatic fixes and the order of the stages.

## Consequences

Expected: after a fix, the LLM's view of the listed files is out of date, so a later edit to them can need another read.

Observed on 2026-12-27: `cljfmt` can fix formatting. `clj-kondo`, the linter of this repository, only reports problems. Until another tool is adopted, every lint problem is reported and none is fixed.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
