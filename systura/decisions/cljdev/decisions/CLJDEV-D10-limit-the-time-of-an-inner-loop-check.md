# CLJDEV-D10 Limit the Time of an Inner Loop Check

Revision: 2

## Subject

How long an inner development loop check can run.

## Alternatives

- One time limit for the whole check.
- A time limit for each test and another for the whole check.
- No time limit.

## Chosen alternative

An inner loop check has one time limit, which includes loading. The default is 20 seconds, and an option changes it. When a check reaches the limit, it reports what was running, where it was in the code, and the results of the tests that had finished. It says that the check timed out, so that this is not mistaken for a wrong result.

The check is not interrupted. It continues in the REPL, and the next check waits for it. If files changed, the old check ends after its current test namespace and a new check starts. If the old check does not end, the REPL must restart: the command does this itself when it started that REPL, and otherwise asks for it.

## Rationale

A test that does not end, for example because of an infinite loop, would otherwise give the LLM no result.

A limit for each test would mostly add false failures for tests that are slow but correct. The checker knows which test is running, so it can name a test that does not end without such a limit.

The limit must be shorter than the timeout of the LLM's shell tool, or the LLM does not see the report. In psi that timeout is 30 seconds by default.

The first implementation interrupted a test at the limit. In a trial on psi, later checks in that process then reported more than 100 failures that a fresh process did not have. The agent therefore chose to let the check continue.

Source: the agent proposed the limit and its default, and the user agreed on 2026-12-27. The user is not convinced that 20 seconds is long enough and accepted it for now.

## Consequences

Expected: a slow check can time out although the code is correct.

Observed on 2026-12-27, in a copy of psi with about 215,000 lines of Clojure: a change to a namespace that 264 test namespaces depend on ran 1,994 tests in about 110 seconds, so it needed 7 checks with the default limit. Almost all the time was in the tests. To load the code again took about 1 second.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
- Affects: [CLJDEV-Q2 — Elapsed Time per Task](../qualities/CLJDEV-Q2-elapsed-time-per-task.md)
