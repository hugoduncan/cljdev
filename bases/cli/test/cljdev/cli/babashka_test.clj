(ns cljdev.cli.babashka-test
  (:require [cljdev.cli.main :as main]
            [cljdev.cli.project :as project]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :as test :refer [deftest is testing]])
  (:import (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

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
  ;; A project path can contain the name of a namespace that the CLI relocates.
  (let [dir (.toFile (Files/createTempDirectory "cljdev.graph.project-" (into-array FileAttribute [])))]
    (try
      (is (zero? (:exit (shell/sh "git" "init" "--quiet" :dir dir))))
      (spit (io/file dir "bb.edn") "{:paths [\"src\" \"test\"]}")
      (.mkdir (io/file dir "src"))
      (.mkdir (io/file dir "test"))
      (f dir)
      (finally
        (is (zero? (:exit (main/run dir ["stop"]))))
        (run! io/delete-file (reverse (file-seq dir)))))))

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
        (testing "test-gaps sees both .bb files without starting a REPL"
          (let [{:keys [exit text]} (main/run dir ["test-gaps" "calc"])]
            (is (= 0 exit) text)
            (is (str/includes? text "1 directly tested") text)))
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
               (deftest positive (is (pos? (c/f))))")
        (is (zero? (:exit (shell/sh "git" "add" "." :dir dir))))
        (is (zero? (:exit (shell/sh "git" "-c" "user.name=test" "-c" "user.email=t@example.org"
                                    "commit" "--no-gpg-sign" "-qm" "baseline" :dir dir))))
        (spit source "(ns calc) (defn f [] 2)")
        (let [{:keys [exit text]} (check)]
          (is (= 1 exit) text)
          (is (str/includes? text "calc-test/f-test") text))
        (spit source "(ns calc)\n(defn f [] (missing))")
        (is (str/includes? (:text (check)) "src/calc.bb:2"))
        (spit source "(ns calc) (defn f [] 1)")
        (is (str/includes? (:text (check)) "PASSED 2 tests"))))))

(deftest babashka-classpath-test
  ;; Report missing bb test paths rather than treating them as a successful check.
  (with-project
    (fn [dir]
      (spit (io/file dir "src/calc.bb") "(ns calc) (defn f [] 1)")
      (spit (io/file dir "calc_test.bb") "(ns calc-test)")
      (let [{:keys [exit text]} (main/run dir ["check" "--timeout" "5"])]
        (is (= 2 exit) text)
        (is (str/includes? text "calc_test.bb") text)
        (is (str/includes? text "bb.edn") text))
      (let [{:keys [exit text]} (main/run dir ["test"])]
        (is (= 2 exit) text)
        (is (str/includes? text "NO TESTS FOUND") text))
      (spit (io/file dir "test/visible_test.bb")
            "(ns visible-test (:require [clojure.test :refer [deftest is]]))
             (deftest visible (is true))")
      (let [{:keys [exit text]} (main/run dir ["test"])]
        (is (= 0 exit) text)
        (is (str/includes? text "PASSED 1 test") text)
        (is (str/includes? text "calc_test.bb") text)))))

(deftest empty-classpath-test
  ;; An empty Babashka classpath must not cause a scan of the entire repository.
  (with-project
    (fn [dir]
      (spit (io/file dir "bb.edn") "{}")
      (spit (io/file dir "other.bb") "(ns other) (throw (Exception. \"unrelated script\"))")
      (let [{:keys [exit text]} (main/run dir ["check" "--timeout" "5"])]
        (is (= 3 exit) text)
        (is (str/includes? text ":paths in bb.edn") text)))))

(defn- command
  [dir action]
  (let [{:keys [exit text]} (main/run dir [action])]
    (is (zero? exit) text)
    text))

(deftest config-test
  ;; Inspect the next run from a subdirectory, without starting a process.
  (with-project
    (fn [dir]
      (let [show #(command (io/file dir "src") "config")
            config (io/file dir "cljdev.edn")]
        (let [text (show)]
          (is (str/includes? text (str "Project: " (.getCanonicalPath dir))))
          (is (str/includes? text "Runtime: bb (default)"))
          (is (str/includes? text "Excluded: []"))
          (is (str/includes? text "clj-kondo:")))
        (spit (io/file dir "deps.edn") "{:aliases {:test {}} :secret \"do-not-print\"}")
        (let [text (show)]
          (is (str/includes? text "Runtime: jvm (default)"))
          (is (str/includes? text "Manifest: deps.edn"))
          (is (str/includes? text "Aliases: [:test]"))
          (is (not (str/includes? text "do-not-print"))))
        (spit config "{:runtime :bb :exclude-paths [\"corpus\"]}")
        (let [text (show)]
          (is (str/includes? text (.getCanonicalPath config)))
          (is (str/includes? text "Runtime: bb (explicit)"))
          (is (str/includes? text "Manifest: bb.edn"))
          (is (str/includes? text "Excluded: [\"corpus\"]")))
        (is (= "STOPPED" (command dir "status")))))))

(deftest config-error-test
  ;; Explain what to fix without requiring valid settings to get help.
  (with-project
    (fn [dir]
      (doseq [[config problem] [["{:runtime :jvm}" "requires deps.edn"]
                                ["{:exclude-paths [\"../other\"]}" ":exclude-paths"]
                                ["{" "cljdev.edn"]]]
        (spit (io/file dir "cljdev.edn") config)
        (doseq [action ["config" "check"]]
          (let [{:keys [exit text]} (main/run dir [action])]
            (is (= 3 exit))
            (is (str/includes? text problem) text)
            (is (str/includes? text "cljdev help config") text)))))))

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

(deftest library-runtime-test
  ;; A library keeps its deps.edn but runs its .bb tests under Babashka.
  (with-project
    (fn [dir]
      (let [config (io/file dir "cljdev.edn")
            run #(command dir %)]
        (spit (io/file dir "deps.edn") "{:paths [\"src\" \"test\"]}")
        (spit (io/file dir "src/lib.bb") "(ns lib) (defn f [] 1)")
        (spit (io/file dir "test/lib_test.bb")
              "(ns lib-test (:require [clojure.test :refer [deftest is]] [lib :as lib]))
               (deftest example (is (= 1 (lib/f))) (is (System/getProperty \"babashka.version\")))")
        (is (= 3 (:exit (main/run dir ["test-gaps" "lib"]))))
        (spit config "{:runtime :bb}")
        (let [{:keys [exit text]} (main/run dir ["test-gaps" "lib"])]
          (is (zero? exit) text)
          (is (str/includes? text "1 directly tested") text))
        (is (= "STOPPED" (run "status")))
        (is (str/includes? (run "test") "PASSED 1 test"))
        (is (str/includes? (run "status") "RUNNING bb"))
        (spit config "{:runtime :unknown}")
        (is (= 3 (:exit (main/run dir ["check"]))))
        (is (str/includes? (run "status") "RUNNING bb"))
        (is (= "STOPPED" (run "stop")))))))

(deftest discovery-exclusions-test
  ;; Ignore fixtures in Git discovery, not similar paths or actual classpath tests.
  (with-project
    (fn [dir]
      (let [config (io/file dir "cljdev.edn")
            fixture (io/file dir "corpus/example_test.bb")
            other (io/file dir "corpus-other/real_test.bb")]
        (run! io/make-parents [fixture other])
        (spit fixture "(ns broken")
        (spit other "(ns real-test)")
        (spit (io/file dir "src/lib.bb") "(ns lib) (defn f [] 1)")
        (spit (io/file dir "test/lib_test.bb")
              "(ns lib-test (:require [clojure.test :refer [deftest is]] [lib :as lib]))
               (deftest example (is (= 1 (lib/f))))")
        (spit config "{:exclude-paths [\"corpus/\" \"test\"]}")
        (let [text (command dir "test")]
          (is (str/includes? text "PASSED 1 test") text)
          (is (str/includes? text "corpus-other/real_test.bb") text)
          (is (not (str/includes? text "example_test.bb")) text))
        (let [{:keys [exit text]} (main/run dir ["test-gaps" "lib"])]
          (is (zero? exit) text)
          (is (str/includes? text "0 directly tested") text))
        (spit config "{:exclude-paths [\"../other\"]}")
        (is (= 3 (:exit (main/run dir ["test"]))))))))

(deftest classpath-restart-test
  ;; Only changes to startup inputs should discard the old scan and classpath.
  (with-project
    (fn [dir]
      (let [bb (io/file dir "bb.edn")
            run #(command dir %)
            initial (run "start")]
        (spit bb ";; comment\n{:paths [\"src\", \"test\"] :tasks {hello #(prn %)}}")
        (is (= initial (run "start")))
        (spit (io/file dir "cljdev.edn") "{:exclude-paths [\"corpus\"]}")
        (is (= initial (run "start")))
        (let [suite (io/file dir "extra/app_test.bb")]
          (io/make-parents suite)
          (spit suite "(ns app-test (:require [clojure.test :refer [deftest is]]))
                       (deftest example (is true))"))
        (spit bb "{:paths [\"src\" \"extra\"]}")
        (let [text (command dir "test")]
          (is (str/includes? text "Restarted") text)
          (is (str/includes? text "PASSED 1 test") text))
        (is (not= initial (run "status")))))))

(deftest jvm-startup-test
  ;; A comment in deps.edn must not invalidate the JVM process.
  (with-project
    (fn [dir]
      (let [deps (io/file dir "deps.edn")
            startup #(project/startup (project/configuration dir))]
        (spit deps "{:paths [\"src\"]}")
        (let [initial (startup)]
          (is (= :jvm (:runtime initial)))
          (spit deps ";; comment\n{:paths [\"src\"]}")
          (is (= initial (startup)))
          (spit deps "{:paths [\"test\"]}")
          (is (not= initial (startup))))))))

(deftest untested-load-failure-test
  ;; No blocked tests can prompt the next check to retry this namespace.
  (with-project
    (fn [dir]
      (let [source (io/file dir "src/solo.bb")]
        (spit source "(ns solo) (defn f [] (missing))")
        (dotimes [_ 2]
          (let [{:keys [exit text]} (main/run dir ["check"])]
            (is (= 1 exit) text)
            (is (str/includes? text "LOAD FAILED solo") text)))
        (spit source "(ns solo) (defn f [] 1)")
        (is (= 2 (:exit (main/run dir ["check"]))))
        (is (str/includes? (command dir "check") "NOTHING CHANGED"))))))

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
      (is (= 3 (:exit (main/run dir ["test"])))))))

(deftest expired-command-test
  ;; A command with no remaining budget must not launch a process.
  (with-project
    (fn [dir]
      (let [{:keys [text exit]} (main/check dir 0)]
        (is (= 1 exit) text)
        (is (str/includes? text "TIMED OUT") text)
        (is (= "STOPPED" (command dir "status")))))))
