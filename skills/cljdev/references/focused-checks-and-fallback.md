# Focused checks and fallback

Use the project's REPL, reload conventions and test runner when `cljdev` is unavailable or a specific test is needed. For simple, side-effect-free namespaces:

```clojure
(require 'example.core :reload)
(require 'example.core-test :reload)
(clojure.test/run-test-var #'example.core-test/g-test)
;; Or run the namespace: (clojure.test/run-tests 'example.core-test)
```

Don't call a `deftest` directly: that skips fixtures. Reload dependents after macro, protocol or type changes. Use project lifecycle functions for stateful components. Restart if stale definitions, retained instances or classpath changes prevent a reliable check.
