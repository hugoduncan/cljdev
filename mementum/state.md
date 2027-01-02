# Working state

[CLJDEV-D38](../systura/decisions/cljdev/decisions/CLJDEV-D38-state-when-and-why-to-use-cljdev.md):
The skill description now starts with when and why to use cljdev. For a
description-only trial, use `423eeec` as the control. Keep the skill name
and the availability of the installed CLI the same in both conditions.

[CLJDEV-D37](../systura/decisions/cljdev/decisions/CLJDEV-D37-name-the-skill-cljdev.md):
The rename to `cljdev` did not change the description. The [name comparison](../benchmarks/skill-use.md#test-the-skill-name)
has not run. Earlier trials used `clojure-repl-feedback`.

[Development loop experiment](../benchmarks/loops-2026-12-31/plan.md):
[18 runs](../benchmarks/loops-2026-12-31/results.md) passed. C reduced median
tool time, not consistently price. No fix run reproduced the failing test
before editing. Raw records: `~/.local/state/cljdev/loops.DB8VKH/`.

[CLJDEV-D36](../systura/decisions/cljdev/decisions/CLJDEV-D36-use-the-shared-verification-helper.md):
Use `bb-task-lib` for verification order, exit status and skipped steps.
The private `-summary` task keeps pre-commit and Polylith summaries local.
It must return non-zero if no tests are confirmed. Otherwise the shared
helper would print `Verification passed`.

[CLJDEV-D35](../systura/decisions/cljdev/decisions/CLJDEV-D35-report-what-to-do-after-a-check.md):
Give next steps with the verdict. Feedback guidelines for `bb verify` do not
require projects to implement an output format. `cljdev.verify` in
`development/src` summarises successful commands and retains failures.
`bb test` runs its tests in Babashka before the Polylith suite. The
[reporting trial](../benchmarks/verify-feedback.md) measures the output, not
the price of a completed development task.

[CLJDEV-D34](../systura/decisions/cljdev/decisions/CLJDEV-D34-let-the-project-define-bb-verify.md):
The consuming project defines `bb verify` for the outer loop. This is a task
convention, not a cljdev command or a `cljdev.edn` option. Here `bb verify`
runs `bb code-format fix`, `bb pre-commit` and `bb test` in order. Do not
call it from a hook: it already runs the hooks. Keep both loop commands
in the skill description. Use the fallback only when `verify` is absent.

[CLJDEV-D33](../systura/decisions/cljdev/decisions/CLJDEV-D33-test-decisions-without-starting-a-project.md):
Use `checker.core-test`, `selection-test` and `test-run-test` for decisions
that only need data. Keep CLI configuration tests in `cljdev.cli.project-test`
outside the Babashka test hook. Checker teardown must leave unrelated namespaces
alone, even when they loaded during a check.

[CLJDEV-D32](../systura/decisions/cljdev/decisions/CLJDEV-D32-separate-check-decisions-from-effects.md):
The checker obtains the Git diff only on the first selective scan. Selection
requests analysis. The caller runs clj-kondo. Keep the REPL transition
decision and its execution under the same lock. Capture test output and
context before updating progress.

Keep failed reloads in `:retry` even if there are no blocked tests. Read the
project configuration once per command. Pass the resolved map to `project/startup`
and pass discovery exclusions separately to the classpath warning.

For [skill-use trials](../benchmarks/skill-use.md), start a fresh psi process
for each description. Confirm the description in the child system prompt.
Check the shell calls and verdicts, not whether the agent opened `SKILL.md`.
For [both loops](../benchmarks/skill-use.md#measure-both-loops), keep `bb verify`
available in both runs. The control skill is at `e7ab4c4`.

For a new command, update `overview` and `topics` in `cljdev.cli.help`
and the cases in `cljdev.cli.main-test/help-test`. Help must work without a
project ([CLJDEV-D29](../systura/decisions/cljdev/decisions/CLJDEV-D29-show-help-for-one-command.md)).

The [README](../README.md) uses `bb cljdev config` to verify installation and
shows a real `check` failure. Keep the example in sync with `cljdev.cli.render`.

`bb cljdev config` reports the next run, not the running REPL. Keep `project/startup`
limited to the runtime, classpath fingerprint and aliases. The report must not
expose manifest contents or trigger a restart. See [CLJDEV-D30](../systura/decisions/cljdev/decisions/CLJDEV-D30-make-project-setup-discoverable-from-the-cli.md).

[CLJDEV-D25](../systura/decisions/cljdev/decisions/CLJDEV-D25-manage-a-private-repl-per-project.md)
gives cljdev its own nREPL. `bb cljdev start|status|stop|restart` manages it.
The lifecycle lock, PID, identity token and log are under `~/.cache/cljdev`,
not in the worktree. Never use `.nrepl-port` for this process.
`project/startup` supplies the settings for [automatic restart](../systura/decisions/cljdev/decisions/CLJDEV-D28-restart-on-startup-configuration-changes.md).
Keep the fingerprint independent of comments, task bodies and discovery exclusions.

[CLJDEV-D26](../systura/decisions/cljdev/decisions/CLJDEV-D26-select-the-runtime-in-cljdev-edn.md)
lets a library with both manifests select `:runtime :bb` in `cljdev.edn`.
The same injected checker must load on JVM Clojure and Babashka. `cljdev.cli.babashka-test`
exercises real Babashka nREPLs, including Git changes and `:bb` conditionals.
Test `.bb` discovery in `cljdev.cli.gaps-test` without a REPL. Test load retries
in the checker. The six remaining Babashka integration tests took 2.15 s
in sequence and 1.12 s in parallel on average over three runs per mode.
They still run in parallel. Give each test its own project and REPL
([CLJDEV-D22](../systura/decisions/cljdev/decisions/CLJDEV-D22-run-babashka-integration-tests-in-parallel.md)).

The checker uses `cljdev.graph.interface` for both namespace and var traversal.
See [query examples](../ramora/dependency-graph.md) and [CLJDEV-D15](../systura/decisions/cljdev/decisions/CLJDEV-D15-separate-the-dependency-graph-from-test-selection.md).
When adding graph namespaces, include their source in `cljdev.cli.checker` in
load order: the target project does not have cljdev on its classpath.

`bb cljdev test-gaps NAMESPACE` implements the [direct test rule](../systura/decisions/cljdev/decisions/CLJDEV-D19-count-direct-calls-through-a-test-helper.md).
`cljdev.cli.gaps` uses clj-kondo call sites and rewrite-clj binding positions,
not the checker's reference edges. The command scans Git files without a REPL.
`:exclude-paths` applies only to this scan and the outside-classpath warning
([CLJDEV-D27](../systura/decisions/cljdev/decisions/CLJDEV-D27-exclude-directories-from-git-discovery.md)).

`cljdev.graph.analysis` runs clj-kondo with a temporary copy of the nearest
`.clj-kondo` directory, without `.cache`. `--cache false` alone still lets
clj-kondo write inline configs and macro hooks. See [CLJDEV-D24](../systura/decisions/cljdev/decisions/CLJDEV-D24-isolate-clj-kondo-analysis-writes.md).

`bb code-lint` loads the shared rules from `.clj-kondo/clj-standards/config.edn`.
Keep benchmark exceptions in `.clj-kondo/config.edn`, not in the shared copy.
See [CLJDEV-D16](../systura/decisions/cljdev/decisions/CLJDEV-D16-adopt-shared-clj-kondo-standards.md).

The CLI uses a monotonic deadline. Send only the remaining milliseconds to
the REPL after checker injection. The response allowance is for transport,
not test execution.

The timeout tests in `cljdev.checker.interface-test` use `with-blocked-check`.
The first timeout can occur in any phase. Wait for the gate before checking
progress.

`bb cljdev test` runs all tests in the same project REPL as `check`
([CLJDEV-D23](../systura/decisions/cljdev/decisions/CLJDEV-D23-run-all-tests-in-the-project-repl.md)).
`:all? true` skips Git and var selection. A prior `check` can have scanned
but not loaded the tests and their dependencies.

`bb test` runs all brick tests once in the development project
([CLJDEV-D21](../systura/decisions/cljdev/decisions/CLJDEV-D21-run-all-brick-tests-once.md)).
Use `poly test :all-bricks :dev` to check both project classpaths.

The [development loops](../ramora/development-loops.md) reuse the project REPL for
inner checks (CLJDEV-D17). Pre-commit enforcement of the outer loop (CLJDEV-D18)
is still pending: the hooks do not run the full test suite.
