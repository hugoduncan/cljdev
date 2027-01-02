# cljdev development description

The `cljdev` model records the requirements, decisions and qualities of this
repository. The definitions are authoritative; this page is navigation.

## Requirements

- [CLJDEV-R1 Record Project Decisions with Systura](requirements/CLJDEV-R1-record-project-decisions-with-systura.md)
- [CLJDEV-R2 Let an LLM Develop Clojure Rapidly](requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)

## Qualities

- [CLJDEV-Q1 LLM Tokens per Task](qualities/CLJDEV-Q1-llm-tokens-per-task.md)
- [CLJDEV-Q2 Elapsed Time per Task](qualities/CLJDEV-Q2-elapsed-time-per-task.md)

## Current choices

- [CLJDEV-D1 Keep Project Decisions in the cljdev Model](decisions/CLJDEV-D1-keep-project-decisions-in-the-cljdev-model.md)
- [CLJDEV-D2 Use Clojure 1.13.0-alpha12](decisions/CLJDEV-D2-use-clojure-1-13-0-alpha12.md)
- [CLJDEV-D4 Adopt Project Tooling Setup](decisions/CLJDEV-D4-adopt-project-tooling-setup.md)
- [CLJDEV-D5 Use a Polylith Layout](decisions/CLJDEV-D5-use-a-polylith-layout.md)
- [CLJDEV-D6 Start the Project REPL with Development Paths](decisions/CLJDEV-D6-start-the-project-repl-with-development-paths.md)
- [CLJDEV-D7 Treat Files on Disk as Authoritative](decisions/CLJDEV-D7-treat-files-on-disk-as-authoritative.md)
- [CLJDEV-D8 Fix Formatting and Lint in the Outer Loop](decisions/CLJDEV-D8-fix-formatting-and-lint-in-the-outer-loop.md)
- [CLJDEV-D9 Warn When No Tests Reach a Change](decisions/CLJDEV-D9-warn-when-no-tests-reach-a-change.md)
- [CLJDEV-D10 Limit the Time of an Inner Loop Check](decisions/CLJDEV-D10-limit-the-time-of-an-inner-loop-check.md)
- [CLJDEV-D11 Run the Inner Loop as a Shell Command](decisions/CLJDEV-D11-run-the-inner-loop-as-a-shell-command.md)
- [CLJDEV-D12 Send the Checker to the Project REPL](decisions/CLJDEV-D12-send-the-checker-to-the-project-repl.md)
- [CLJDEV-D13 Reload with clj-reload and Verify the Result](decisions/CLJDEV-D13-reload-with-clj-reload-and-verify-the-result.md)
- [CLJDEV-D14 Select the Nearest Tests for Each Changed Var](decisions/CLJDEV-D14-select-the-nearest-tests-for-each-changed-var.md)
- [CLJDEV-D15 Separate the Dependency Graph from Test Selection](decisions/CLJDEV-D15-separate-the-dependency-graph-from-test-selection.md)
- [CLJDEV-D16 Adopt Shared clj-kondo Standards](decisions/CLJDEV-D16-adopt-shared-clj-kondo-standards.md)
- [CLJDEV-D17 Reuse the Project REPL for Fast Test Runs](decisions/CLJDEV-D17-reuse-the-project-repl-for-fast-test-runs.md)
- [CLJDEV-D18 Enforce the Outer Loop with Pre-commit Checks](decisions/CLJDEV-D18-enforce-the-outer-loop-with-pre-commit-checks.md)
- [CLJDEV-D19 Count Direct Calls Through a Test Helper](decisions/CLJDEV-D19-count-direct-calls-through-a-test-helper.md)
- [CLJDEV-D21 Run All Brick Tests Once](decisions/CLJDEV-D21-run-all-brick-tests-once.md)
- [CLJDEV-D22 Run Babashka Integration Tests in Parallel](decisions/CLJDEV-D22-run-babashka-integration-tests-in-parallel.md)
- [CLJDEV-D23 Run All Tests in the Project REPL](decisions/CLJDEV-D23-run-all-tests-in-the-project-repl.md)
- [CLJDEV-D24 Isolate clj-kondo Analysis Writes](decisions/CLJDEV-D24-isolate-clj-kondo-analysis-writes.md)
- [CLJDEV-D25 Manage a Private REPL per Project](decisions/CLJDEV-D25-manage-a-private-repl-per-project.md)
- [CLJDEV-D26 Select the Runtime in cljdev.edn](decisions/CLJDEV-D26-select-the-runtime-in-cljdev-edn.md)
- [CLJDEV-D27 Exclude Directories from Git Discovery](decisions/CLJDEV-D27-exclude-directories-from-git-discovery.md)
- [CLJDEV-D28 Restart on Startup Configuration Changes](decisions/CLJDEV-D28-restart-on-startup-configuration-changes.md)
- [CLJDEV-D29 Show Help for One Command](decisions/CLJDEV-D29-show-help-for-one-command.md)
- [CLJDEV-D30 Make Project Setup Discoverable from the CLI](decisions/CLJDEV-D30-make-project-setup-discoverable-from-the-cli.md)
- [CLJDEV-D31 Put the Check Command in the Skill Description](decisions/CLJDEV-D31-put-the-check-command-in-the-skill-description.md)
- [CLJDEV-D32 Separate Check Decisions from Effects](decisions/CLJDEV-D32-separate-check-decisions-from-effects.md)
- [CLJDEV-D33 Test Decisions Without Starting a Project](decisions/CLJDEV-D33-test-decisions-without-starting-a-project.md)
- [CLJDEV-D34 Let the Project Define bb verify](decisions/CLJDEV-D34-let-the-project-define-bb-verify.md)
- [CLJDEV-D35 Report What to Do After a Check](decisions/CLJDEV-D35-report-what-to-do-after-a-check.md)
- [CLJDEV-D36 Use the Shared Verification Helper](decisions/CLJDEV-D36-use-the-shared-verification-helper.md)
- [CLJDEV-D37 Name the Skill cljdev](decisions/CLJDEV-D37-name-the-skill-cljdev.md)
- [CLJDEV-D38 State When and Why to Use cljdev](decisions/CLJDEV-D38-state-when-and-why-to-use-cljdev.md)

## Retired choices

- [CLJDEV-D3 Start the Project REPL from an nrepl Alias](decisions/archived/CLJDEV-D3-start-the-project-repl-from-an-nrepl-alias.md), replaced by CLJDEV-D6
- [CLJDEV-D20 Use Babashka for bb-only Projects](decisions/archived/CLJDEV-D20-use-babashka-for-bb-only-projects.md), replaced by CLJDEV-D25 and CLJDEV-D26

## Open questions

1. **Target:** what price, or comparison, satisfies CLJDEV-R2?
2. **Tasks:** which tasks represent Clojure development? See CLJDEV-Q1.
3. **Time limit:** is 20 seconds long enough for an inner loop check? See CLJDEV-D10.
