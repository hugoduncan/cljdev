# CLJDEV-D1 Keep Project Decisions in the cljdev Model

Revision: 1

## Subject

The Decisions model and the ID form for this repository's propositions.

## Alternatives

- One model, `cljdev`, for the repository.
- A separate model for each concern, such as tooling and skills.

## Chosen alternative

Use one model, `cljdev`. Its IDs are `CLJDEV-R<n>` for requirements, `CLJDEV-D<n>` for decisions and `CLJDEV-Q<n>` for qualities.

## Rationale

The user asked for a cljdev decision model on 2026-12-27. The agent chose the ID form: IDs must be unique across all models in a repository, and the prefix keeps them distinct if another model is added.

## Consequences

Expected: there is one place to look for project decisions. If the model must be split later, existing IDs keep their prefix.

## Relationships

- Addresses: [CLJDEV-R1@1 — Record Project Decisions with Systura](../requirements/CLJDEV-R1-record-project-decisions-with-systura.md)
