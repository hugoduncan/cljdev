# Working state

The checker uses `cljdev.graph.interface` for both namespace and var traversal.
See [query examples](../ramora/dependency-graph.md) and [CLJDEV-D15](../systura/decisions/cljdev/decisions/CLJDEV-D15-separate-the-dependency-graph-from-test-selection.md).
When adding graph namespaces, include their source in `cljdev.cli.checker` in
load order: the target project does not have cljdev on its classpath.

The proposed `test-gaps` command is not implemented. Its [direct test rule](../systura/decisions/cljdev/decisions/CLJDEV-D19-count-direct-calls-through-a-test-helper.md)
needs call sites and redefinition scope, not just the checker's reference graph.

`bb code-lint` loads the shared rules from `.clj-kondo/clj-standards/config.edn`.
Keep benchmark exceptions in `.clj-kondo/config.edn`, not in the shared copy.
See [CLJDEV-D16](../systura/decisions/cljdev/decisions/CLJDEV-D16-adopt-shared-clj-kondo-standards.md).

The [development loops](../ramora/development-loops.md) reuse the project REPL for
inner checks (CLJDEV-D17). Pre-commit enforcement of the outer loop (CLJDEV-D18)
is still pending: the hooks do not run the full test suite.
