#!/bin/sh
# Run the acceptance check on the tree that setup.sh exports.
set -eu
check=$(cd "$(dirname "$0")" && pwd)/check_distant_cause.clj
cd /private/tmp/bench/psi
java -cp "$(clojure -Spath -M:test)" clojure.main "$check" 2>&1 |
  grep -E '^(ok|FAIL|Syntax|Execution)' | tee /private/tmp/bench/check.log
[ "$(grep -c '^ok' /private/tmp/bench/check.log)" = 6 ]
