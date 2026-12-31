(ns cljdev.cli.render
  "The text that a check prints. It must be short, because an LLM pays for it."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(defn config
  "Shows settings for the next run, not the state of a running process."
  [{:keys [dir config-file runtime explicit? manifest aliases exclude-paths]} kondo?]
  (str "Project: " dir
       "\nConfiguration: " (or config-file "defaults (no cljdev.edn)")
       "\nRuntime: " (name runtime) (if explicit? " (explicit)" " (default)")
       "\nManifest: " manifest
       (when aliases (str "\nAliases: " (pr-str aliases)))
       "\nExcluded: " (pr-str exclude-paths)
       "\nclj-kondo: " (if kondo? "available" "not found on PATH")))

(def ^:private max-failure-characters
  "How much text to print for failures. The first one is printed in any case."
  4000)

(defn- relative
  [dir path]
  (let [base   (.toPath (.getCanonicalFile (io/file dir)))
        result (str (.relativize base (.toPath (io/file path))))]
    (if (str/starts-with? result "..") path result)))

(defn- place
  [dir path line]
  (when path
    (str (relative dir path) (when line (str ":" line)))))

(defn- quantity
  [n singular]
  (str n " " singular (when (not= 1 n) "s")))

(defn- indented
  "Returns lines for a labelled value, with its later lines aligned."
  [label value]
  (when value
    (let [[line & more] (str/split-lines (str value))]
      (cons (str "  " label line) (mapv #(str "    " %) more)))))

(defn- names
  [syms]
  (str (str/join ", " (into [] (take 10) syms))
       (when (< 10 (count syms))
         (str " and " (- (count syms) 10) " more"))))

(defn- failure-lines
  [dir {:keys [path line context message expected actual error stack output] test-name :test}]
  (concat [(str/join "  " (filterv some? [test-name (place dir path line)]))]
          (indented "context:  " context)
          (indented "message:  " message)
          (indented "expected: " expected)
          (indented "actual:   " actual)
          (indented "error:    " error)
          (mapv #(str "    at " %) stack)
          (indented "output:   " output)))

(defn- failures-lines
  [dir failures]
  (let [blocks (sequence (map #(str/join "\n" (failure-lines dir %))) failures)
        sizes  (reductions + (eduction (map count) blocks))
        shown  (max 1 (count (take-while #(<= % max-failure-characters) sizes)))]
    (concat (into [] (take shown) blocks)
            (when-let [more (seq (drop shown failures))]
              [(str "... and " (quantity (count more) "more failure") " in "
                    (names (into [] (comp (map :test) (distinct)) more)))]))))

(defn- counts
  [{:keys [tests test-namespaces selection]}]
  (str (quantity tests "test") " in " (quantity test-namespaces "namespace")
       (case selection
         :all " (all tests)"
         :vars " (var selection)"
         :namespaces " (namespace selection)"
         "")))

(defn- timed-out-lines
  [dir {:keys [timeout-ms phase current stack failures finished selected]}]
  (concat
   [(str "TIMED OUT after " (quot timeout-ms 1000) " s, "
         (case phase
           :select "while selecting tests"
           :load (str "while loading " current)
           :test (str "while running " current)
           "while reading the source files"))]
   (when (= :test phase)
     [(str finished " of " selected " test namespaces finished, "
           (quantity (count failures) "failure") ".")])
   ["It continues. Run the check again to wait for the result."]
   (mapv #(str "    at " %) stack)
   (failures-lines dir failures)))

(defn- stuck-lines
  [{:keys [current stack]}]
  (concat [(str "CANNOT CHECK the changed files, because " current
                " from an earlier check does not end")]
          (mapv #(str "    at " %) stack)
          ["Run cljdev restart, then repeat the command."]))

(defn- result-lines
  [dir {:keys [result errors path line message blocked failures
               changed unreached reloaded stack]
        previous :last
        :as   outcome}]
  (case result
    :passed       (cons (str "PASSED " (counts outcome) ", "
                             (quantity reloaded "namespace") " reloaded")
                        (when (seq unreached)
                          [(str "No tests reach: " (names unreached))]))
    :tests-failed (cons (str "FAILED " (quantity (count failures) "failure") ", "
                             (counts outcome) " ran")
                        (failures-lines dir failures))
    :no-tests     (if (= :all (:selection outcome))
                    ["NO TESTS FOUND on the project REPL classpath."]
                    [(str "NO TESTS REACHED. Loaded, but not tested: "
                          (if (seq changed) (names changed) "deleted namespaces"))])
    :unchanged    [(str "NOTHING CHANGED"
                        (cond
                          (nil? previous)               " since the last commit"
                          (= :passed (:result previous)) (str ". Last check: passed "
                                                              (counts previous))
                          :else                     ". Last check: no tests reached"))]
    :unreadable   (cons "UNREADABLE"
                        (for [error errors]
                          (str (place dir (:path error) (:line error))
                               "  " (:message error))))
    :load-failed  (concat [(str "LOAD FAILED " (:namespace outcome)
                                (some->> (place dir path line) (str "  ")))]
                          (indented "" message)
                          (when (seq blocked)
                            [(str "Blocked tests: " (names blocked))]))
    :timed-out    (timed-out-lines dir outcome)
    :stuck        (stuck-lines outcome)
    :error        (concat ["ERROR in cljdev, not in your code"]
                          (indented "" message)
                          (mapv #(str "    at " %) stack))))

(defn- next-step
  [{:keys [result selection unreached]}]
  (case result
    :unchanged    "No tests ran this time. Run a focused test to verify the change."
    :no-tests     (if (= :all selection)
                    "Check the test directories and classpath settings with cljdev config."
                    "Run or add a focused test for the change.")
    :passed       (when (seq unreached) "Run or add a focused test for the untested changes.")
    :tests-failed "Fix the failure and repeat the command."
    :unreadable   "Fix the syntax and repeat the command."
    :load-failed  "Fix the load error and repeat the command."
    :error        "Run cljdev status for the REPL log path."
    nil))

(defn render
  "Returns the text for the result of a check, with paths relative to dir."
  [dir {:keys [warnings] :as outcome}]
  (str/join "\n" (concat (result-lines dir outcome)
                         (mapv #(str "Warning: " %) (distinct warnings))
                         (when-let [step (next-step outcome)] [step]))))

(defn exit-code
  "Returns the exit code of the command for the result of a check."
  [{:keys [result]}]
  (case result
    (:passed :unchanged)                                 0
    (:unreadable :load-failed :tests-failed :timed-out) 1
    :no-tests                                            2
    3))
