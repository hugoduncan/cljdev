#!/bin/sh
# Export the psi source for the find-distant-cause task to /private/tmp/bench/psi.
# The export has no Git history, because the history contains the fix.
# Usage: setup.sh PATH-TO-PSI-REPOSITORY
set -eu
tree=/private/tmp/bench/psi
rm -rf "$tree"
mkdir -p "$tree"
git -C "$1" archive e6ee11898 | tar -x -C "$tree"
cd "$tree"
git init -q .
git add -A -f .
git -c user.name=bench -c user.email=bench@example.com commit -q -m "psi"
# Download the dependencies now, so that the run does not include it.
clojure -P -M:test
