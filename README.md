# cljdev

`bb cljdev check` answers a question after each Clojure edit: did the tests
closest to the change pass? It reloads saved changes in a persistent project
REPL, runs selected `clojure.test` tests and reports failures with source
locations. The goal is to help coding agents spend fewer tokens per task by
getting the feedback they need in one command.

**Status:** Experimental. You can use it for day-to-day edits, but static
analysis can miss dynamic calls and the REPL can retain state between checks.
Run the full test suite in a fresh process before committing.

## Installation

Use a Git project and [Babashka](https://babashka.org/) (`bb`). Choose the setup
for your project:

- **Babashka:** Put your source and test directories in `bb.edn`, for example
  `{:paths ["src" "test"]}`. A library must keep its `deps.edn` for installation.
  To run it on Babashka, put `{:runtime :bb}` in `cljdev.edn` at the project root.
- **JVM Clojure:** Use `deps.edn`, Clojure 1.11 or later and the Clojure CLI.
  When both files exist, the default is `:jvm`.

With `clj-kondo` on the REPL's `PATH`,
cljdev follows references from each changed var to the nearest tests. Otherwise
it runs the tests in affected namespaces.

Run the examples from **your project's root** with this repository checked out
at `../cljdev`. Adjust both paths if your checkout is elsewhere.

### Install the Babashka task

Create `bb.edn` with the following contents. If you already have a `:tasks` map,
add just the `cljdev` entry to it.

```clojure
{:tasks
 {cljdev
  {:extra-deps {cljdev/cljdev {:local/root "../cljdev/projects/cljdev"}}
   :task cljdev.cli.main/-main}}}
```

Verify the task without starting a REPL:

```sh
bb cljdev --help
```

For help with one command, use `bb cljdev check --help`, `bb cljdev check -h`
or `bb cljdev help check`. Replace `check` with any command name.
Use `bb cljdev help workflow` to learn how to verify an edit and interpret the result.

The dependency belongs to the task, not your project's `deps.edn`. To share
this setup without requiring a sibling checkout, [pin the task to a Git commit](skills/clojure-repl-feedback/references/install-bb-task.md).

### Install the agent skill

The optional [clojure-repl-feedback skill](skills/clojure-repl-feedback/SKILL.md)
tells an agent when to run the task and how to act on the result. For ψ, copy
the entire skill directory, including its references:

```sh
mkdir -p .psi/skills
cp -R ../cljdev/skills/clojure-repl-feedback .psi/skills/
```

For another agent, use its project skills directory instead. You can run the
task yourself without installing the skill.

## Project settings

Run `bb cljdev help config` for all settings and defaults. Run `bb cljdev config`
to see the project root, runtime, manifest, exclusions and `clj-kondo` availability
for the next run. This does not start or change a REPL. Use `bb cljdev status`
to inspect the current process.

Both keys in `cljdev.edn` are optional. For a Babashka library with example
projects under `corpus/`, use:

```clojure
{:runtime :bb
 :exclude-paths ["corpus"]}
```

Use project-relative directories, not patterns. `test-gaps` and warnings
about tests outside the classpath skip these directories. Exclusions do not
prevent `check` or `test` from running tests on the REPL classpath.

## Check an edit

Save a change to a function or test, then run:

```sh
bb cljdev check
```

cljdev starts its own REPL in the project directory. It never uses your
`.nrepl-port` or reloads your interactive REPL. For JVM Clojure, it uses the
project's `:dev` and `:test` aliases when available. Babashka checks `.bb`,
`.clj` and `.cljc` namespaces with `clojure.test`. It doesn't run tasks or standalone scripts as tests.

The first check looks for changes against Git
`HEAD`. Later checks compare files with the previous scan and retry failed tests.

- **`FAILED`**: fix the reported failure, save and run the command again.
- **`NOTHING CHANGED`** or **`NO TESTS REACHED`**: no test verified the edit in
  this run. [Run a focused test](skills/clojure-repl-feedback/references/focused-checks-and-fallback.md) or add one.
- **`TIMED OUT`**: the check continues in the REPL. Run the command again to wait.

See [how a check works](ramora/inner-loop-design.md) for test selection, exit
codes and limitations.

## Manage the cljdev REPL

```sh
bb cljdev status   # Show state, runtime, PID and log path. Do not start it.
bb cljdev start    # Start or reuse the process without running tests.
bb cljdev restart  # Discard REPL state and start a new process.
bb cljdev stop     # Stop only this project's cljdev process.
```

Each worktree has a separate process. `check` and `test` start it on demand.
`start`, `check` and `test` restart it if the runtime, parsed `deps.edn` (JVM)
or classpath settings in `bb.edn` (Babashka) change. Comments do not trigger a
restart. Use `restart` after recompiling Java or changing the environment.

Use `status` after a startup timeout. Retry if it is still starting, or use
`stop` to cancel. Stop or restart interrupts a running check. The process
exits after an hour of inactivity. Logs and process records are under
`~/.cache/cljdev`, not in the project.

## Run all tests in the REPL

```sh
bb cljdev test
```

This command starts or reuses the same REPL as `check`. It reloads saved
changes and runs all `clojure.test` tests in the project classpath directories,
even if nothing changed. The next `check` retries any failures.

Use `bb cljdev test --timeout 60` to wait up to 60 seconds instead of 20.
If the run times out, repeat the command to wait for it. The REPL can retain
state, so still run the full suite in a fresh process before committing.

## Find public functions without a direct test

```sh
bb cljdev test-gaps my.app.core
```

The report lists functions with **no test call path** and those reached
**indirectly only**, with the shortest distance in calls from a `deftest`.
A direct test calls the function itself or through one helper in the test's
namespace. Passing a function as a value or calling a replacement under
`with-redefs` doesn't count. Replacing an unrelated dependency is fine.

This command requires `clj-kondo` on `PATH`. It scans tracked and non-ignored
untracked `.clj` and `.cljc` files in the Git project, plus `.bb` files in
projects that use the Babashka runtime. `clj-kondo` can miss calls in `:bb` reader conditionals.
It neither loads the project nor runs tests. Dynamic calls and computed
redefinitions can escape analysis. Use the report to investigate gaps, not as
runtime coverage. It exits 0 even with gaps, or 3 if it cannot produce a report.

## AI use

AI assistants helped write the code and documentation. Review generated changes
and verify that the tests exercise the behaviour you intended.
