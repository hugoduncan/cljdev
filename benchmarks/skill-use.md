# Does the skill description change use of cljdev?

**The agent ran `bb cljdev check` in 3 of 4 runs with the revised
description and 0 of 4 with the original.** All eight runs passed the
acceptance checks, full suite, lint and format checks. No agent opened
`SKILL.md`. The user prompts did not mention cljdev.

| Task | Original (A) | Revised (B) |
|---|---:|---:|
| [Add a function](add-function/results.md) | 0/2 | 2/2 |
| [Fix a failing test](fix-failing-test/results.md) | 0/2 | 1/2 |

The three checks ran selected tests and passed. Neither fix with B included
a check before the edit. The agent also skipped checks after some later
edits. This is evidence for use at least once, not for use after every
edit. The sample covers one model, two tasks and one project with a `bb`
task. It does not show which part of the new description mattered.

## What counts

Count a run once if the agent runs `bb cljdev check` or `cljdev check` after
an edit and before the full test suite. Check the command and its output.
A mention, a task listing or a command from the measuring session does not
count. Check task completion separately. A selected test run is not a full
suite.

## Method

Two preliminary runs with the original skill passed both tasks without a
check. Neither agent opened the skill. Psi shows the description in its
list of skills, so the experiment changed only that line of
[the skill](../skills/cljdev/SKILL.md) (then named `clojure-repl-feedback`).

- **A** (`bcca8e6`): Use cljdev check when implementing, debugging, or refactoring Clojure or Babashka code and tests.
- **B**: After each Clojure or Babashka code or test change, run `bb cljdev check` from the project root before the full test suite. Use `cljdev check` if installed instead. For a failing test, run the check before and after the fix.

To repeat the comparison:

1. Use one temporary clone of `bcca8e6`. Set the local `sub-agent` profile
   to `anthropic/claude-opus-5-5`, thinking `low`. The checked-in model ID
   did not resolve. Do not change `AGENTS.md`, the tasks or the fixtures.
2. Use the [fix](fix-failing-test/prompt.md) task in order B, A, then the
   [addition](add-function/prompt.md) in order A, B. Repeat in reverse.
   Commit each switch of description in the clone. Restart the private
   cljdev REPL and start a new psi process for each run. A new child of
   the same process can inherit the old description.
3. Follow the [benchmark procedure](README.md) for fixture setup, exact
   prompts, synchronous delegation, verification, measurement and cleanup.
   Check the child system prompts: they must differ only in the description.
   Inspect all tool calls and check the test output before the next run.

These are tool-use trials, not a price comparison. They ran in sequence
without the five-minute cache delay. The tables show the actual cache state
on the first request. The preliminary runs used the original checkout and
are not part of the matched comparison.

## Test the skill name

Use the procedure below, but compare `clojure-repl-feedback` with `cljdev`
instead of switching descriptions. In each run, match the `name` field,
skill directory and `.psi/skills/` link. Keep the description, instructions
and project tasks identical. Check that each fresh process lists the skill
once with the expected name and path.

Report runs with at least one check separately from the fraction of edits
checked. An agent can discover the command but still batch several edits.

## Measure both loops

Use the same two tasks and the [benchmark procedure](README.md). Keep the
original prompts, fixtures and independent acceptance checks. Do not mention
either command in the prompts. Record these trials separately from A and B.

Use a temporary clone with `bb verify` available in both runs. Compare
`skills/cljdev/SKILL.md` with the control from
`e7ab4c4:skills/clojure-repl-feedback/SKILL.md`. Set `name: cljdev` in the
control and use the same path for both. Commit each switch before you
prepare the fixture. Alternate the order as above. Start a fresh psi
process and confirm the description for each run.

Inspect the agent's tool calls in order, including commands in the same shell
call. Do not count checks from the measuring session. Record for each run:

- **Reproduction:** For the fix, did the check show the expected failing
  test before the first source edit?
- **Edits checked:** Count changes to code or tests and how many had a
  `bb cljdev check` or `cljdev check` before the next edit or full suite.
  Count one file-writing operation as one edit. Record the verdicts. A
  timeout, no change or no tests reached is not evidence of a passing test.
- **Finish:** Did the agent run `bb verify` after the last edit? Record
  the exit status and any retries. Note separate full checks, but do not
  count them as use of `verify`.
- **Outcome:** Record independent acceptance, requests, token counts,
  price, cache state and elapsed time. Compare cost only for completed
  tasks under the same model, prices and starting cache conditions.

Report command use separately from correctness. An agent can solve a task
without following the loop, or follow the loop and still fail acceptance.
