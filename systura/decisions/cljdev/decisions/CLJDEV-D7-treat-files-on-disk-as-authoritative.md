# CLJDEV-D7 Treat Files on Disk as Authoritative

Revision: 1

## Subject

The source of truth for the verdicts of the cljdev development loops, when the files on disk and the state of the running REPL process differ.

## Alternatives

- The files on disk.
- The state of the running process.

## Chosen alternative

The files on disk are authoritative. An inner loop check gives the verdict that the files would give in a fresh process. Definitions that exist only in the REPL can be discarded at any time.

There is one exception: state that the code keeps deliberately, for example with `defonce`, can remain in the process.

## Rationale

Code must be written to disk in any case. If the process were authoritative, an LLM would often send the same code twice, once to evaluate it and once to save it, which uses more tokens. The outer loop, Git and other tools see only the files. The process can be rebuilt from the files, but the files cannot be rebuilt from the process.

Source: the agent proposed the choice and the exception, and the user accepted them on 2026-12-27.

## Consequences

Expected:

- The REPL is still used to call functions and inspect values.
- A difference between the process and the files is a defect of the inner loop, except for state that is kept deliberately.
- A change to the initial value of a `defonce` has no effect in the inner loop until the process restarts. The outer loop uses a fresh process, so it finds such differences if a test covers them.

Observed on 2026-12-27, with `clj-reload` 1.0.0 on Clojure 1.13.0-alpha12: by default it does not correct a function that was redefined only in the REPL, and it does not find a changed file that has an old modification time. If the inner loop uses it, it needs more than the default behaviour.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
