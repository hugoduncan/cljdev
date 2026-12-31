(ns cljdev.cli.babashka-test
  (:require [cljdev.cli.main :as main]
            [cljdev.cli.support :refer [command git! with-files with-managed-repl]]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :as test :refer [deftest is testing]]))

(defn test-ns-hook
  "Runs the isolated Babashka projects in parallel and waits for their cleanup."
  []
  (let [tests  (filterv #(:test (meta %)) (vals (ns-interns 'cljdev.cli.babashka-test)))
        report test/report]
    ;; Keep concurrent failures from interleaving in the runner's output.
    (binding [test/report (fn [event] (locking report (report event)))]
      (run! deref (mapv #(future (test/test-var %)) tests)))))

(defn- with-project
  [f]
  (with-files {"bb.edn" "{:paths [\"src\" \"test\"]}"}
    (fn [dir]
      (git! dir "init" "--quiet")
      (.mkdir (io/file dir "src"))
      (.mkdir (io/file dir "test"))
      (with-managed-repl dir f))))

(defn- commit-baseline!
  [dir]
  (git! dir "add" ".")
  (git! dir "-c" "user.name=test" "-c" "user.email=t@example.org"
        "commit" "--no-gpg-sign" "-qm" "baseline"))

(deftest babashka-check-test
  ;; Exercise the real nREPL boundary, including source injection and warm reload.
  (with-project
    (fn [dir]
      (let [source (io/file dir "src/calc.bb")
            check #(main/run (str dir) ["check" "--timeout" "5"])]
        (spit source "(ns calc) (defn f [] 1)")
        (spit (io/file dir "test/calc_test.bb")
              "(ns calc-test (:require [clojure.test :refer [deftest is]] [calc :as c]))
               (deftest f-test (is (= 1 (c/f))))
               (deftest runtime (is (System/getProperty \"babashka.version\")))")
        (testing "a bb.edn alone starts a Babashka REPL"
          (let [{:keys [exit text]} (check)]
            (is (= 0 exit) text)
            (is (str/includes? text "PASSED 2 tests") text)))
        (testing "test runs every test again in the same REPL without an edit"
          (let [{:keys [exit text]} (main/run dir ["test" "--timeout" "5"])]
            (is (= 0 exit) text)
            (is (str/starts-with? text "PASSED 2 tests in 1 namespace (all tests)") text)))
        (testing "an edit reaches just the affected test, which is retried until fixed"
          (spit source "(ns calc) (defn f [] 2)")
          (dotimes [_ 2]
            (let [{:keys [exit text]} (check)]
              (is (= 1 exit) text)
              (is (str/includes? text "1 test in 1 namespace") text)
              (is (str/includes? text "calc-test/f-test") text)))
          (let [{:keys [exit text]} (main/run dir ["test"])]
            (is (= 1 exit) text)
            (is (str/includes? text "2 tests in 1 namespace (all tests)") text)
            (is (str/includes? text "calc-test/f-test") text))
          (spit source "(ns calc) (defn f [] 1)")
          (is (str/includes? (:text (check)) "PASSED 1 test"))
          (is (str/includes? (:text (check)) "NOTHING CHANGED")))))))

(deftest babashka-conditional-test
  ;; A require in a :bb branch must reach a test even on a cold Git diff.
  (with-project
    (fn [dir]
      (let [source (io/file dir "src/calc.bb")
            check #(main/run dir ["check" "--timeout" "5"])]
        (spit source "(ns calc) (defn f [] 1)")
        (spit (io/file dir "test/calc_test.cljc")
              "(ns calc-test (:require [clojure.test :refer [deftest is]] #?(:bb [calc :as c])))
               (deftest f-test (is (= 1 (c/f))))")
        (spit (io/file dir "test/other_test.clj")
              "(ns other-test (:require [clojure.test :refer [deftest is]] [calc :as c]))
               (deftest positive (is (pos? (c/f))) (is (System/getProperty \"babashka.version\")))")
        ;; A library with both manifests must use the configured reader features.
        (spit (io/file dir "deps.edn") "{:paths [\"src\" \"test\"]}")
        (spit (io/file dir "cljdev.edn") "{:runtime :bb}")
        (commit-baseline! dir)
        (spit source "(ns calc) (defn f [] 2)")
        (let [{:keys [exit text]} (check)]
          (is (= 1 exit) text)
          (is (str/includes? text "calc-test/f-test") text))
        (spit source "(ns calc)\n(defn f [] (missing))")
        (let [{:keys [exit text]} (check)]
          (is (= 1 exit) text)
          (is (str/includes? text "LOAD FAILED calc") text)
          (is (str/includes? text "src/calc.bb:2") text))
        (spit source "(ns calc) (defn f [] 1)")
        (is (str/includes? (:text (check)) "PASSED 2 tests"))))))

(deftest classpath-restart-test
  ;; Keep the same REPL until the user adds the missing test directory to :paths.
  (with-project
    (fn [dir]
      (let [bb (io/file dir "bb.edn")
            test-file (io/file dir "extra/calc_test.bb")]
        (spit (io/file dir "src/calc.bb") "(ns calc) (defn f [] 1)")
        (io/make-parents test-file)
        (spit test-file "(ns calc-test (:require [clojure.test :refer [deftest is]] [calc :as c]))
                         (deftest example (is (= 1 (c/f))))")
        (testing "no tests on the classpath"
          (let [{:keys [exit text]} (main/run dir ["check" "--timeout" "5"])]
            (is (= 2 exit) text)
            (is (str/includes? text "extra/calc_test.bb") text)
            (is (str/includes? text "bb.edn") text))
          (let [{:keys [exit text]} (main/run dir ["test"])]
            (is (= 2 exit) text)
            (is (str/includes? text "NO TESTS FOUND") text)))
        (let [initial (command dir "status")]
          (testing "task edits and discovery exclusions do not change the classpath"
            (spit bb ";; comment\n{:paths [\"src\", \"test\"] :tasks {hello #(prn %)}}")
            (is (= initial (command dir "start")))
            (io/make-parents dir "corpus/example_test.bb")
            (spit (io/file dir "corpus/example_test.bb") "(ns broken")
            (spit (io/file dir "cljdev.edn") "{:exclude-paths [\"test\" \"corpus/\"]}")
            (is (= initial (command dir "start"))))
          (testing "a passing test still leaves a warning for the missing directory"
            (spit (io/file dir "test/visible_test.bb")
                  "(ns visible-test (:require [clojure.test :refer [deftest is]]))
                   (deftest visible (is true))")
            (let [text (command dir "test")]
              (is (str/includes? text "PASSED 1 test") text)
              (is (str/includes? text "extra/calc_test.bb") text)))
          (testing "adding the directory runs both tests and clears the warning"
            (spit bb "{:paths [\"src\" \"test\" \"extra\"]}")
            (let [text (command dir "test")]
              (is (str/includes? text "Restarted") text)
              (is (str/includes? text "PASSED 2 tests") text)
              (is (not (str/includes? text "cannot see")) text))
            (is (not= initial (command dir "status")))))))))

(deftest empty-classpath-test
  ;; An empty Babashka classpath must not cause a scan of the entire repository.
  (with-project
    (fn [dir]
      (spit (io/file dir "bb.edn") "{}")
      (spit (io/file dir "other.bb") "(ns other) (throw (Exception. \"unrelated script\"))")
      (let [{:keys [exit text]} (main/run dir ["check" "--timeout" "5"])]
        (is (= 3 exit) text)
        (is (str/includes? text ":paths in bb.edn") text)))))

(deftest lifecycle-test
  ;; Lifecycle commands must not take ownership of the developer's REPL.
  (with-project
    (fn [dir]
      (let [port (io/file dir ".nrepl-port")
            run #(command dir %)]
        (spit port "12345\n")
        (is (str/includes? (run "status") "STOPPED"))
        (let [starts (mapv (fn [_] (future (run "start"))) (range 2))
              results (mapv deref starts)
              current (run "status")]
          (is (re-find #"RUNNING bb PID \d+" current))
          (is (every? #(str/includes? % current) results))
          (is (str/includes? (run "start") current))
          (is (not= current (run "restart")))
          (is (not= current (run "status"))))
        (is (str/includes? (run "stop") "STOPPED"))
        (is (str/includes? (run "stop") "STOPPED"))
        (is (str/includes? (run "status") "STOPPED"))
        (is (= "12345\n" (slurp port)))))))

(deftest configuration-snapshot-test
  ;; A config edit during a run must not hide the test result.
  (with-project
    (fn [dir]
      (spit (io/file dir "test/edit_test.bb")
            "(ns edit-test (:require [clojure.test :refer [deftest is]]))
             (deftest edit (spit \"cljdev.edn\" \"{\") (is false))")
      (let [{:keys [exit text]} (main/run dir ["test"])]
        (is (= 1 exit) text)
        (is (str/includes? text "edit-test/edit") text))
      (is (= 3 (:exit (main/run dir ["test"]))))
      (is (str/includes? (command dir "status") "RUNNING bb"))
      (is (= "STOPPED" (command dir "stop"))))))
