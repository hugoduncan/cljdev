# CLJDEV-D4 Adopt Project Tooling Setup

Revision: 1

## Subject

The automation, checks and commit gates of this repository.

## Alternatives

- Follow the user's shared guide, `hugoduncan/project-tooling-setup`.
- Set up tooling for this repository alone.

The user chose the guide. Whether other alternatives were considered is Unknown.

## Chosen alternative

Follow the General and Clojure parts of the guide, as of its commit 1423085:

- `bb.edn` defines the tasks `code-format`, `code-lint`, `link-lint` and `outdated`. Their implementations come from `hugoduncan/bb-task-lib`, pinned by commit SHA.
- The `pre-commit` framework runs `code-format`, `code-lint`, `link-lint` and basic file checks as commit gates. `bb install-hooks` installs them in a clone.

The Writing part, with `vale` and `style-lint`, is not adopted, because this repository is not a writing project. The agent made this exclusion.

## Rationale

The user asked to adopt the guide on 2026-12-27. The user's reason is Unknown.

## Consequences

Expected: a commit is refused when formatting, lint or a relative document link is wrong. A contributor needs `bb`, `cljfmt`, `clj-kondo`, `lychee` and `pre-commit`. A change to the guide or to the task library has no effect here until someone applies it.

Observed on 2026-12-27: no current dependency exports a clj-kondo configuration, so there is no `.clj-kondo/imports` to commit. After a dependency is added, run `bb code-lint --copy-configs --classpath "$(clojure -Spath -M:dev:test)"`.
