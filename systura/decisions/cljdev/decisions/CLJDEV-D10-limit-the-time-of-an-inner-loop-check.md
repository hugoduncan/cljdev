# CLJDEV-D10 Limit the Time of an Inner Loop Check

Revision: 1

## Subject

How long an inner development loop check can run.

## Alternatives

- A time limit.
- No time limit.

## Chosen alternative

An inner loop check has a time limit. A test that is still running at the limit is reported as a failed test that timed out.

The value of the limit is Unknown. Open question: what is the limit, and does it apply to each test, to the whole check, or to both?

## Rationale

A test that does not end, for example because of an infinite loop, would otherwise block the REPL and give the LLM no result.

Source: the agent proposed the limit and the user agreed on 2026-12-27.

## Consequences

Expected: a slow test can be reported as a failure although its code is correct, so the report must say that the test timed out. The JVM cannot always stop a running thread, so a test that timed out can continue to use the process until it restarts.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Affects: [CLJDEV-Q2 — Elapsed Time per Task](../qualities/CLJDEV-Q2-elapsed-time-per-task.md)
