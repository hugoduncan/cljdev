# Inner loop design

Status: the first version is built. It implements the inner loop of
[Development loops](development-loops.md), which defines the results of a check.

It was tried on 2026-12-27 with a small project on Clojure 1.11.4, with this repository,
and with a copy of psi, which has about 215,000 lines of Clojure. JVM projects need Clojure 1.11 or later.

## Use

The agent runs one shell command in the project:

```text
$ cljdev check
FAILED 1 failure, 1 test in 1 namespace (var selection) ran
ex.b-test/g-test  test/ex/b_test.clj:12
  expected: (= 1 (b/g))
  actual:   (not (= 1 2))
```

A shell command can follow an edit in the same request, and agents already use the shell.
In the benchmark runs whose tool calls were checked, no agent used the REPL.

`cljdev` is a babashka program, so it starts quickly. The first check in the scratch
project took 0.16 s, or 1.6 s when it also had to start the REPL.

| Exit code | Results |
|---|---|
| 0 | Passed, nothing changed |
| 1 | Unreadable, load failed, tests failed, timed out |
| 2 | No tests reached |
| 3 | The check could not run, for example because there is no REPL |

## Parts

| Part | Runs in | Work |
|---|---|---|
| **Command** | babashka | Finds the REPL, sends the checker to it, prints the result |
| **Checker** | The project's REPL | Gets the initial Git diff for a selective check, reloads, selects and runs tests, returns the result as data |

The command manages a [private REPL](../README.md#manage-the-cljdev-repl) per
canonical project directory. It checks the launch token in the process arguments
before stopping a PID and in the nREPL response before sending the checker.
The user's `.nrepl-port` is not part of this protocol.

The command sends the checker, the [graph component](dependency-graph.md) and
clj-reload as source over nREPL, once for each REPL process. The project's
`deps.edn` does not change
([CLJDEV-D12](../systura/decisions/cljdev/decisions/CLJDEV-D12-send-the-checker-to-the-project-repl.md)).

The command puts the namespaces that it sends below `cljdev.injected`. A project can thus
use clj-reload itself, and cljdev can check its own source.

By default, prefer `deps.edn` and the available `:dev` and `:test` aliases.
Otherwise start Babashka at `bb.edn`. The injected reader enables `:bb`
and the reloader includes `.bb` files. Both REPLs persist across checks.

## Steps of a check

1. **Read** the content of each Clojure file in the classpath directories.
2. **Find the changed files.** Compare with the last scan. The first check
   in a process has no scan, so it uses the files that Git reports as changed, and
   reloads all the project namespaces that are already loaded.
3. **Parse** the files. If a changed file cannot be read, stop with "unreadable".
4. **Select** the changed namespaces, everything that depends on them, and the test
   namespaces among these. The graph comes from the files, so it includes test
   namespaces that are not loaded yet.
5. **Reload** with clj-reload. Name the selected namespaces in `:only`, so that it also
   loads the new ones. If loading fails, stop with "load failed".
6. **Compare** the process with the files. If clj-reload missed a changed namespace, or a
   var was defined only in the REPL, reload all the loaded namespaces.
7. **Run** the selected tests, and the tests that failed or were blocked before. Failed
   tests run first, then those that are closest to the change.
8. **Save** the scan and the failed tests in the process, and return the result.

Step 6 is necessary. clj-reload did not reload a changed file with an old modification
time, and its tests passed against the old code. They failed in a fresh process.
REPL-only definitions are found from the `:file` metadata of vars, which does not find
all of them.

A check that runs out of time continues in the REPL, and the next check waits for it
([CLJDEV-D10](../systura/decisions/cljdev/decisions/CLJDEV-D10-limit-the-time-of-an-inner-loop-check.md)).

## Test selection

Compare top-level forms with Git HEAD on the first check and the previous scan later.
For each changed var, follow `clj-kondo` references backwards until a layer contains
`deftest` vars. Run every test in that layer, including ties. Combine the selections
without duplicates. Keep per-file analysis in the REPL for unchanged files. Use
`clojure.test/test-vars` to retain fixtures. Retry failed tests and run blocked
namespaces in full.

If `clj-kondo` is missing from the REPL's PATH, a var has no path to a test, or a
change cannot be traced (including deletions, renames and namespace edits), run the
whole namespace selection. Babashka also falls back for reader conditionals:
`clj-kondo` can omit `:bb` branches. Neither strategy proves coverage.

## Why clj-reload

It already unloads and loads in dependency order, keeps `defonce` values and recovers
after a failed load. The parts that it lacks are steps 1 to 4 and 6. We send a fixed
version, so the use of its internal `parse` namespace is safe until we upgrade it.

## Limits

- **Dynamic dependencies**, such as `requiring-resolve`, are not in the graph. The outer
  loop finds the problems that they cause.
- **Compiled code** that the process still holds, such as the handler of a running
  server, stays old. Use the clj-reload hooks to restart it.
- **Java and dependency changes** need a new REPL. The next check restarts it
  if the runtime, parsed `deps.edn` (JVM) or classpath settings in `bb.edn`
  (Babashka) changed. Use `bb cljdev restart` for compiled Java changes.
- **Tests outside the classpath** cannot run. The check reports test files that it finds
  outside the classpath, because "no tests reached" would hide the cause.
- **One process:** all the tests share it, so a test that changes shared state can make
  another one fail. In psi, one test fails for this reason without cljdev too.
- **Test libraries:** the first version supports `clojure.test` only.

## Options

`--timeout SECONDS` changes the time limit, which is 20 seconds by default. The optional `cljdev.edn` at the project root can set `:runtime` to `:bb` or `:jvm`.

## Open questions

1. **Unexplained failures:** in psi, a check that continued over seven commands reported
   10 failures in `psi.agent-session.runtime-test`. Two checks of the same change in one
   command did not. The cause is unknown.
