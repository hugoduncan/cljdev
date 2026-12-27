# CLJDEV-D9 Warn When No Tests Reach a Change

Revision: 1

## Subject

What the outer development loop does when its inner check finds that no test covers the changed code.

## Alternatives

- Warn and continue.
- Stop, as for a failure.

## Chosen alternative

The outer loop warns, names the changed namespaces, and continues. The inner loop still reports "no tests reached" as its own result, not as a pass.

## Rationale

Some changes, such as a change to a docstring, do not need a test. A stop would make the LLM use tokens on a test with no value or on a way around the stop.

Source: the agent proposed the choice and the user accepted it on 2026-12-27.

## Consequences

Expected: code without tests can be reported as ready to commit. The warning makes this visible, and the LLM or a reviewer decides whether a test is necessary.

## Relationships

- Addresses: [CLJDEV-R2@3 — Let an LLM Develop Clojure Rapidly](../requirements/CLJDEV-R2-let-an-llm-develop-clojure-rapidly.md)
