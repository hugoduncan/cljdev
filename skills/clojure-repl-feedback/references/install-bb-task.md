# Install cljdev as a project-local Babashka task

In the target project's `bb.edn`, add `cljdev` under the existing `:tasks` key. If there's no `bb.edn`, use the whole map below. The dependency is scoped to this task; leave the project's `deps.edn` alone.

```clojure
{:tasks
 {cljdev
  {:extra-deps {cljdev/cljdev {:git/url "<cljdev repository URL>"
                               :git/sha "<full commit SHA>"
                               :deps/root "projects/cljdev"}}
   :task cljdev.cli.main/-main}}}
```

For a Babashka-only project, set top-level `:paths` in `bb.edn` (for example `:paths ["src" "test"]`). Do not create `deps.edn`. The REPL starts independently of the test task, so paths and dependencies scoped to that task are not available.

Use the cljdev repository URL and a commit available from it. In a published checkout of cljdev, `git remote get-url origin` and `git rev-parse HEAD` give these values.

To use a local checkout instead, replace the entire `{:git/url ... :git/sha ... :deps/root ...}` map with `{:local/root "../cljdev/projects/cljdev"}`. Adjust the path relative to the target project's `bb.edn`.

From the target project root, run `bb cljdev --help` to verify the task without starting a REPL. Then run `bb cljdev check` after an edit.
