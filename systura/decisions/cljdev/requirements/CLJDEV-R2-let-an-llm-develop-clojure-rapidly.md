# CLJDEV-R2 Let an LLM Develop Clojure Rapidly

Revision: 3

## Subject

cljdev, the product of this repository.

## Required outcome or constraint

cljdev allows an LLM to do rapid Clojure development. Development is more rapid when the LLM uses fewer tokens to complete a task, with each kind of token weighted by its price.

## Rationale/source

This is the purpose of cljdev. Source for the purpose, the measure and the use of price: the user, 2026-12-27.

## Satisfaction criterion

Assess tokens per task with CLJDEV-Q1.

Unknown: the result that satisfies this requirement. Open question: is it a lower price than the same LLM has without cljdev, or a fixed target?

## Relationships

- Depends on: [CLJDEV-Q1@3 — LLM Tokens per Task](../qualities/CLJDEV-Q1-llm-tokens-per-task.md)
