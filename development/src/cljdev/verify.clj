(ns cljdev.verify
  "Summarise this workspace's checks. The process status decides success."
  (:require [clojure.string :as str]))

(def ^:private counts-line #"Ran (\d+) tests? containing (\d+) assertions?\.")

(defn- progress?
  [task line]
  ;; Keep unfamiliar lines, including diagnostics printed on a successful run.
  (case task
    "pre-commit" (re-matches #".+\.{3,}Passed" line)
    "test" (or (re-matches counts-line line)
               (re-matches #"Testing [\w.-]+|0 failures, 0 errors\." line)
               (re-matches #"Test results: \d+ passes?, 0 failures, 0 errors\." line)
               (re-matches #"Execution time: [\d.]+ seconds?" line)
               (re-matches #"(Projects to run tests from:|Running tests (for|from) the development project).*" line))
    false))

(defn- totals
  [lines]
  (reduce (fn [[tests assertions] [_ n m]]
            [(+ tests (parse-long n)) (+ assertions (parse-long m))])
          [0 0] (eduction (keep #(re-matches counts-line %)) lines)))

(defn- summary
  [lines]
  (let [[tests assertions] (totals lines)]
    (if (pos? tests)
      (str "VERIFIED: format and commit checks; " tests " tests, " assertions
           " assertions in a fresh process.")
      "Warning: no test runs confirmed. Inspect bb test output.")))

(defn report
  "Return the output for a completed step. Never filter a failed command."
  [task {:keys [out exit]} remaining]
  (if (zero? exit)
    (let [lines (str/split-lines (str/replace out #"\u001b\[[\d;]*m" ""))]
      (cond-> (into [] (remove #(or (str/blank? %) (progress? task %))) lines)
        (= "test" task) (conj (summary lines))))
    (cond-> [(str "VERIFICATION FAILED: bb " task) (str/trimr out)]
      (seq remaining) (conj (str "Not run: " (str/join ", " remaining)))
      true (conj "Review the failure and any file changes, then repeat bb verify."))))
