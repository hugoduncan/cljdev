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
[the skill](../skills/clojure-repl-feedback/SKILL.md).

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
