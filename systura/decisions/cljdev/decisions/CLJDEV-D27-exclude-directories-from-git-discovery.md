# CLJDEV-D27 Exclude Directories from Git Discovery

Revision: 1

## Subject

Source discovery for `test-gaps` and warnings about tests outside the classpath.

## Alternatives

- Include all files that Git lists.
- Exclude project-relative directories from these two searches.
- Also exclude the directories from test execution.

## Chosen alternative

Read `:exclude-paths` as a vector of project-relative directory names in
`cljdev.edn`. Match whole directory names. Do not filter the checker scan,
changed files or test execution on the REPL classpath.

## Rationale

Example projects can contain test data that must not run. The user reported
28 such files in `corpus/`. A discovery exclusion must not turn a failing
classpath test into a pass.

## Consequences

Observed: the integration test excluded `corpus/` from the warning and the
gap report but still reported `corpus-other/`. Tests on the classpath ran
even when the test directory was excluded from discovery.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D19 — Count Direct Calls Through a Test Helper](CLJDEV-D19-count-direct-calls-through-a-test-helper.md)
- Related to: [CLJDEV-D23 — Run All Tests in the Project REPL](CLJDEV-D23-run-all-tests-in-the-project-repl.md)
