# Working state

The checker uses `cljdev.graph.interface` for both namespace and var traversal.
See [query examples](../ramora/dependency-graph.md) and [CLJDEV-D15](../systura/decisions/cljdev/decisions/CLJDEV-D15-separate-the-dependency-graph-from-test-selection.md).
When adding graph namespaces, include their source in `cljdev.cli.checker` in
load order: the target project does not have cljdev on its classpath.
