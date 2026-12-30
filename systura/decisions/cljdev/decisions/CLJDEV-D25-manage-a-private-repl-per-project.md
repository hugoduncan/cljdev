# CLJDEV-D25 Manage a Private REPL per Project

Revision: 1

## Subject

Ownership and lifetime of the process for `check` and `test`.

## Alternatives

- Reuse the developer's nREPL when available.
- Keep a separate cljdev process for each project directory.

## Chosen alternative

Use a private process per canonical project directory. Never use the
user's `.nrepl-port`. Start on demand and support `start`, `status`, `stop`
and `restart`. Serialize lifecycle changes and verify ownership before use
or termination. Keep the process record and log outside the project.
Exit after an hour without use if no check is running, or when the project
directory disappears.

## Rationale

The user requested independent lifecycle management. Tests must not reload
interactive definitions. A stuck check can require a forced restart. Reuse
across edits still avoids the cost of starting a JVM for each check.

## Consequences

Expected: a developer with a running REPL pays for another process. A new
process loses earlier scans and failure history. The launcher requires
POSIX process support and access to its own process arguments.

Observed: simultaneous starts for a Babashka project returned the same PID.
The JVM command started and stopped without changing the existing port file.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Depends on: [CLJDEV-D17@1 — Reuse the Project REPL for Fast Test Runs](CLJDEV-D17-reuse-the-project-repl-for-fast-test-runs.md)
- Related to: [CLJDEV-D10 — Limit the Time of an Inner Loop Check](CLJDEV-D10-limit-the-time-of-an-inner-loop-check.md)
- Related to: [CLJDEV-D23 — Run All Tests in the Project REPL](CLJDEV-D23-run-all-tests-in-the-project-repl.md)
- Replaces: [CLJDEV-D20 — Use Babashka for bb-only Projects](archived/CLJDEV-D20-use-babashka-for-bb-only-projects.md)
