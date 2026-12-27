# CLJDEV-D13 Reload with clj-reload and Verify the Result

Revision: 1

## Subject

How an inner loop check brings the running process into agreement with the files on disk.

## Alternatives

- `clj-reload`, with checks for the changes that it misses.
- `clj-reload` alone.
- A reloader written for cljdev.

`tools.namespace` was not evaluated.

## Chosen alternative

`clj-reload` unloads and loads the namespaces. The checker finds the changed files by their content, selects the namespaces, and confirms that they were reloaded. If a change was missed, it reloads all the loaded namespaces.

## Rationale

`clj-reload` already unloads and loads in dependency order, keeps `defonce` values and recovers after a failed load. It finds changes by modification time only, which is not sufficient for CLJDEV-D7.

Source: the agent proposed the choice, and the user accepted the design on 2026-12-27.

## Consequences

Observed on 2026-12-27, with version 1.0.0: `clj-reload` did not reload a changed file that had an old modification time. Its tests passed against the old code and failed in a fresh process.

Expected: the checker uses `clj-reload.parse`, which is not a documented interface, so an upgrade of the library needs a review.

## Relationships

- Depends on: [CLJDEV-D7@1 — Treat Files on Disk as Authoritative](CLJDEV-D7-treat-files-on-disk-as-authoritative.md)
