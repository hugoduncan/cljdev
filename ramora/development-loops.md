# Development loops

Run `bb cljdev check` after each edit. Run `bb verify` when the task looks
complete. The project defines `verify`, not cljdev
([CLJDEV-D34](../systura/decisions/cljdev/decisions/CLJDEV-D34-let-the-project-define-bb-verify.md)).

Both loops serve the same goal: when a loop completes, the agent can take its next step
without another request. Each request sends the prompt again, so follow-up requests are
a large part of the
[tokens per task](../systura/decisions/cljdev/qualities/CLJDEV-Q1-llm-tokens-per-task.md).

## The two loops

| | Inner loop | Outer loop |
|---|---|---|
| **Question** | Did this edit work? | Is the task ready to commit? |
| **Runs** | After each edit | When the agent thinks that the task is done |
| **Where** | The running REPL | A fresh process |
| **Scope** | Changed code and selected tests | The whole workspace: the commit hook checks and all tests |
| **Optimised for** | Few requests and fast answers | Being right |
| **May miss** | Dynamic dependencies, kept state, load-order problems | Only what the tests and lint do not cover |

## Inner loop

The agent edits files, then runs a check. Checks reuse the project REPL to avoid
starting the JVM after each edit
([CLJDEV-D17](../systura/decisions/cljdev/decisions/CLJDEV-D17-reuse-the-project-repl-for-fast-test-runs.md)).
The check loads the changed code and its dependents, then runs the nearest tests
for each changed var. If it cannot trace a change, it runs the affected namespaces'
tests instead
([CLJDEV-D14](../systura/decisions/cljdev/decisions/CLJDEV-D14-select-the-nearest-tests-for-each-changed-var.md)).

The files on disk are authoritative
([CLJDEV-D7](../systura/decisions/cljdev/decisions/CLJDEV-D7-treat-files-on-disk-as-authoritative.md)).
A check gives the verdict that the files would give in a fresh process, except for state
that the code keeps deliberately. A check does not change files.

A check has a time limit, so that a test that does not end cannot block the REPL
([CLJDEV-D10](../systura/decisions/cljdev/decisions/CLJDEV-D10-limit-the-time-of-an-inner-loop-check.md)).

### Results of a check

A check has exactly one of these results:

| Result | Meaning | What it reports |
|---|---|---|
| **Unreadable** | A changed file cannot be parsed | File, line and cause. The running code is not changed |
| **Load failed** | The code does not compile or load | File, line, cause, and the tests that were blocked |
| **Tests failed** | An affected test failed | For each test: name, location, expected value, actual value, and the project's stack frames |
| **Timed out** | The check reached its time limit. It continues, and the next check waits for it | What runs now, how far the check is, and the failures up to now |
| **No tests reached** | The code loaded, but no test covers the change | The changed namespaces. This is not a pass |
| **Passed** | All the selected tests passed | One line, with the number of tests and namespaces |
| **Nothing changed** | No file changed since the last check, and no failed or blocked tests remain | The last result |

For every result:

- Failed and blocked tests are remembered, and the next check runs them again.
- The output has a size limit, and says when something was cut.
- Other problems, such as an error while code is unloaded, are reported even on a pass.

### On completion

The agent knows whether its edit passed the selected checks. If not, it has enough
information to make the next edit.

A pass starts nothing else. The agent makes the next edit or starts the outer loop,
because only the agent knows whether the task is finished.

## Outer loop

The project chooses the checks and their order. Run `bb verify` from the
project root without arguments. A zero exit status means all checks passed.
If the project does not define `verify`, use its documented checks instead.

In this repository the [shared verification helper](../systura/decisions/cljdev/decisions/CLJDEV-D36-use-the-shared-verification-helper.md)
runs these steps in order and stops at the first failure:

1. `bb code-format fix` fixes formatting. The linter can only report problems
   ([CLJDEV-D8](../systura/decisions/cljdev/decisions/CLJDEV-D8-fix-formatting-and-lint-in-the-outer-loop.md)).
2. `bb pre-commit` runs the hooks on all tracked files. If a hook changes a
   file, review the change and repeat verification.
3. `bb test` checks the report in Babashka and runs all brick tests in a
   fresh JVM.

`bb verify` reports repairs, warnings and a total for the tests and assertions.
It shows the failed command's output and names the steps that did not run.
The private `-summary` task removes routine progress from the hook and test
reports. If it cannot confirm that any tests ran, verification fails. Run
`bb test` directly for the per-namespace results.

The task does not repeat the inner check. If no tests reached an edit,
review the warning and continue to verification
([CLJDEV-D9](../systura/decisions/cljdev/decisions/CLJDEV-D9-warn-when-no-tests-reach-a-change.md)).

The hooks do not yet enforce the full suite at commit time
([CLJDEV-D18](../systura/decisions/cljdev/decisions/CLJDEV-D18-enforce-the-outer-loop-with-pre-commit-checks.md)).
Do not call `bb verify` from a hook that it runs.

### On completion

The agent can report that the project checks passed or identify a failure
to fix. The task does not commit, push or start CI.

## How the loops connect

After a failure, fix the cause, run the inner check and repeat verification.
The convention does not send failed tests back to cljdev or compare the
two runs. If the same test passes in the REPL and fails in a fresh process
on the same files, check for retained state, test order or a flaky test.

## What neither loop does

- Edit code to fix a failure, except for automatic file fixes
- Commit
- Decide whether the tests are good enough. A pass means that nothing that ran failed,
  not that the task is correct

## Elapsed time

Price ranks the results of the loops. Elapsed time is reported as a second measure, so
that a slow loop is visible
([CLJDEV-Q2](../systura/decisions/cljdev/qualities/CLJDEV-Q2-elapsed-time-per-task.md)).

## Open question

Is 20 seconds long enough for the time limit of an inner check? Reconsider it when there
are measurements of real checks.
