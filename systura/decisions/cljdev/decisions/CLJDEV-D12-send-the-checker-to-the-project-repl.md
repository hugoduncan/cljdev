# CLJDEV-D12 Send the Checker to the Project REPL

Revision: 1

## Subject

How the code that does an inner loop check gets into the process of the project that it checks.

## Alternatives

- The command sends the source of the checker over nREPL.
- The project adds the checker as a development dependency.

## Chosen alternative

The command sends the source of the checker, and of the libraries that it uses, to the project's REPL over nREPL. It changes their namespace names when it sends them, so that they do not collide with the project's own namespaces.

## Rationale

A project needs no change to use cljdev. The agent added the change of names: without it, cljdev could not check its own source, and a project that uses `clj-reload` would share its state with the checker.

Source: the agent proposed to send the source, and the user accepted the design on 2026-12-27.

## Consequences

Expected: the checker can use only Clojure and libraries that work as source files. The REPL must be an nREPL server that supports the `load-file` operation.

Observed on 2026-12-27: a scratch project with Clojure 1.11.4 and an unchanged `deps.edn` ran a prototype this way.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Depends on: [CLJDEV-D11@1 — Run the Inner Loop as a Shell Command](CLJDEV-D11-run-the-inner-loop-as-a-shell-command.md)
