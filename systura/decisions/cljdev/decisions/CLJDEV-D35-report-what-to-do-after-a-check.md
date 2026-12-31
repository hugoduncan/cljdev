# CLJDEV-D35 Report What to Do After a Check

Revision: 1

## Subject

Feedback to developers and agents from the inner and outer loops.

## Alternatives

- Print all tool output and put the next steps in the skill.
- Require all projects to implement one output format.
- Give the next step with the verdict and recommend the same practice to projects.

## Chosen alternative

Keep a normal pass short. Distinguish tested changes from changes that no
test reached. When a check fails or cannot finish, show the cause and how
to proceed. Retain warnings, file repairs and failure details. Do not report
checks that did not run as passed.

Recommend these properties for `bb verify`. They are not a text format,
parser or library that a consuming project must adopt.

## Rationale

The user accepted this approach. A useful verdict can save a request for
instructions. Routine output adds input tokens to later requests.

## Consequences

This project must keep its summary consistent with the tools it runs.
Shorter output alone does not establish lower cost per completed task.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Related to: [CLJDEV-D34 — Let the Project Define bb verify](CLJDEV-D34-let-the-project-define-bb-verify.md)
