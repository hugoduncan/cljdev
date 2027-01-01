# cljdev

cljdev helps coding agents check Clojure edits in one command. `bb cljdev check`
reloads saved changes, runs the nearest `clojure.test` tests and reports
failures with source locations. By automating test selection and reloads,
cljdev aims to reduce the number of LLM tokens per completed and verified task.

cljdev starts a private REPL for each project worktree and reuses it between
checks to avoid repeated startup costs. It tests the code you saved to disk,
not definitions you evaluated only in your interactive REPL. cljdev can reload
code or restart its REPL without disturbing your session.

**Experimental.** You can use cljdev for day-to-day edits. Test selection can
miss dynamic calls, and the REPL can retain state. Before committing, run
your project's full test suite in a fresh process.

## Installation

You need a Git project and [Babashka](https://babashka.org/) (`bb`), even for
JVM Clojure projects. From your project root, clone cljdev alongside your
project:

```sh
git clone https://github.com/hugoduncan/cljdev.git ../cljdev
```

Create `bb.edn` with this task. If you already have a `:tasks` map, add only
the `cljdev` entry.

```clojure
{:tasks
 {cljdev
  {:extra-deps {cljdev/cljdev {:local/root "../cljdev/projects/cljdev"}}
   :task cljdev.cli.main/-main}}}
```

The task does not add cljdev to your project's `deps.edn`. To share the task
without a sibling checkout, [pin it to a Git commit](skills/cljdev/references/install-bb-task.md).

Make sure the REPL can find your source and tests:

- **JVM Clojure:** Use the Clojure CLI and Clojure 1.11 or later. cljdev uses
  the `:dev` and `:test` aliases in `deps.edn` when present.
- **Babashka:** Set `:paths ["src" "test"]` at the top level of `bb.edn`.
  Adjust the paths for your project. If you also have `deps.edn`, cljdev
  defaults to the JVM. To use Babashka instead, put `{:runtime :bb}` in
  `cljdev.edn` at the project root.

Run `bb cljdev config` to verify the task and see the settings for the next
run. This does not start a REPL.

## Check an edit

Save a change to a function or test. From the project root, run:

```sh
bb cljdev check
```

The first check compares files with Git `HEAD`. Later checks compare files
with the previous scan and retry failed tests. With `clj-kondo` on `PATH`,
cljdev follows references from each changed var to the nearest tests. If
`clj-kondo` is missing or cannot trace a change, cljdev runs the tests in
the affected namespaces.

For example, a change to `total` might give this result:

```text
FAILED 1 failure, 1 test in 1 namespace (var selection) ran
my.app.core-test/total-test  test/my/app/core_test.clj:6
  expected: (= 5 (total [2 3]))
  actual:   (not (= 5 6))
Fix the failure and repeat the command.
```

Fix the failure, save and run `bb cljdev check` again.

- **`PASSED`** means the selected tests passed. Check for warnings about
  changes that no test reached.
- **`NOTHING CHANGED`** or **`NO TESTS REACHED`** means no test verified the
  edit in this run. [Run a focused test](skills/cljdev/references/focused-checks-and-fallback.md) or add one.
- **`TIMED OUT`** means the check continues in the REPL. Repeat the command
  to wait for the result.

Use `bb cljdev test` to run all tests on the same REPL classpath, even
without an edit. See [how a check works](ramora/inner-loop-design.md) for
test selection rules and limitations.

cljdev uses [clj-reload](https://github.com/tonsky/clj-reload) to reload code.
It respects `:clj-reload/no-reload`, `:clj-reload/no-unload` and
`:clj-reload/keep` metadata in your source. It also calls `before-ns-unload`
and `after-ns-reload` hooks if you define them. cljdev uses its own copy of
clj-reload, so options you pass to `clj-reload.core/init` do not apply to it.

## Verify before a commit

When the change is ready, run `bb verify` from the project root. Your
project defines this task, not cljdev. If the task is absent, follow your
project's verification instructions.

To adopt the convention, add `verify` to `:tasks` in `bb.edn`. For example,
if your project already has `lint` and `test` tasks:

```clojure
verify
{:doc  "Check that the project is ready to commit"
 :task (do
         (shell "bb lint")
         (shell "bb test"))}
```

Use your project's commands for formatting, lint, the full test suite in a
fresh process and any required builds. Report failures and exit with a
non-zero status if any check fails. Do not commit. The task can also run
in CI without cljdev.

### Recommended feedback

Use the output format that suits your project. The skill does not parse it.

- On success, summarise what ran. Omit routine progress, not warnings.
- List files that tools changed. If a check stopped early, name the checks
  that did not run.
- On failure, name the check, show the location and cause, and say what to
  do next. Keep the expected and actual values for a failed assertion.

For example: `VERIFIED: lint passed; 42 tests passed in a fresh process.`
No cljdev library or special output format is required.

## Manage the cljdev REPL

`check` and `test` start the private REPL when needed. They restart it if the
runtime or classpath settings change. cljdev never uses your `.nrepl-port`.

```sh
bb cljdev status   # Show the current state, PID and log path.
bb cljdev start    # Start or reuse the REPL without running tests.
bb cljdev restart  # Discard the current state and start again.
bb cljdev stop     # Stop only this project's cljdev REPL.
```

## Find public functions without a direct test

```sh
bb cljdev test-gaps my.app.core
```

Replace `my.app.core` with your namespace. A direct test calls the function
itself or through one helper in the test namespace. The report distinguishes
indirect calls from functions with no known test call path.

This command requires `clj-kondo` on `PATH`. It scans source files without
running tests, so the report does not measure runtime coverage.

## Use with a coding agent

The optional [cljdev skill](skills/cljdev/SKILL.md) tells an agent when to
check an edit and how to act on the result. Copy `skills/cljdev/`, including
`references/`, into your agent's project skills directory (`.psi/skills/`
for ψ). If you installed `clojure-repl-feedback`, replace it with `cljdev`.
Start a new agent process to load the skill.

## More help

```sh
bb cljdev --help          # List commands.
bb cljdev check --help    # Show options and exit codes for a command.
bb cljdev help workflow   # Interpret results and verify before committing.
bb cljdev help config     # Set the runtime and exclude directories from scans.
```

## AI use

AI assistants helped write the code and documentation. Review generated changes
and verify that the tests exercise the behaviour you intended.
