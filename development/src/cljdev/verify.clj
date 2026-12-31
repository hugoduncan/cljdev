(ns cljdev.verify
  "Summarise this workspace's checks. Keep full diagnostics on failure."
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

(defn- test-report
  [lines diagnostics]
  (let [[tests assertions] (totals lines)]
    ;; The shared helper prints a final pass for any sequence of zero exits.
    (if (pos? tests)
      {:exit 0 :lines (conj diagnostics (str tests " tests, " assertions " assertions in a fresh process."))}
      {:exit 1 :lines (conj diagnostics "No test runs confirmed. Inspect bb test output.")})))

(defn report
  "Summarise a successful step. Preserve the status and output of a failed command."
  [task {:keys [out exit]}]
  (if (zero? exit)
    (let [lines       (str/split-lines (str/replace out #"\u001b\[[\d;]*m" ""))
          diagnostics (into [] (remove #(or (str/blank? %) (progress? task %))) lines)]
      (if (= "test" task)
        (test-report lines diagnostics)
        {:exit 0 :lines diagnostics}))
    {:exit exit :lines [(str/trimr out) "Review the failure and any file changes, then repeat bb verify."]}))
