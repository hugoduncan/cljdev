(ns cljdev.cli.main-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [cljdev.cli.checker :as checker]
            [cljdev.cli.deadline :as time]
            [cljdev.cli.main :as main]
            [cljdev.cli.render :as render]
            [cljdev.cli.repl :as repl]))

(deftest parse-args-test
  ;; Tests the options of the command.
  (is (= {:command :check :timeout-ms 20000} (main/parse-args ["check"])))
  (is (= {:command :check :timeout-ms 5000}
         (main/parse-args ["check" "--timeout" "5"])))
  (is (= {:command :test :timeout-ms 20000} (main/parse-args ["test"])))
  (is (= {:command :test :timeout-ms 5000} (main/parse-args ["test" "--timeout" "5"])))
  (is (= {:command :test-gaps :namespace 'app.core}
         (main/parse-args ["test-gaps" "app.core"])))
  (testing "refuses what it does not know"
    (is (every? (comp :error main/parse-args)
                [["build"] ["config" "extra"] ["test" "--timeout" "0"] ["test" "extra"]
                 ["test-gaps"] ["test-gaps" "--timeout"] ["test-gaps" "a" "b"]
                 ["check" "--timeout"] ["check" "--timeout" "x"]
                 ["check" "--timeout" "0"] ["check" "a.clj"]]))))

(deftest help-test
  ;; Help needs no project, even for a command that normally starts or stops a REPL.
  (let [overview (main/run nil [])]
    (is (= 0 (:exit overview)))
    (is (= overview (main/run nil ["--help"]) (main/run nil ["-h"]) (main/run nil ["help"])))
    (doseq [[command arguments] {"check" " [--timeout SECONDS]"
                                 "test" " [--timeout SECONDS]"
                                 "test-gaps" " NAMESPACE"
                                 "config" ""
                                 "start" "" "status" "" "stop" "" "restart" ""}]
      (testing command
        (is (str/includes? (:text overview) (str "  " command " ")))
        (let [{:keys [text exit] :as result} (main/run nil [command "--help"])]
          (is (= 0 exit))
          (is (= result (main/run nil [command "-h"]) (main/run nil ["help" command])))
          (is (= (str "Usage: cljdev " command arguments) (first (str/split-lines text))))
          (is (= (str/includes? arguments "--timeout") (str/includes? text "--timeout"))))))))

(deftest help-topics-test
  ;; An agent can discover setup and recovery steps before it has a project.
  (let [overview (:text (main/run nil ["--help"]))]
    (doseq [[topic terms] {"config" ["cljdev.edn" ":runtime" ":bb" ":jvm" ":exclude-paths" "bb.edn" "deps.edn"]
                           "workflow" ["cljdev check" "NOTHING CHANGED" "NO TESTS REACHED"
                                       "TIMED OUT" "cljdev test" "fresh process"]}]
      (is (str/includes? overview (str "help " topic)))
      (let [{:keys [exit text]} (main/run nil ["help" topic])]
        (is (= 0 exit))
        (doseq [term terms]
          (is (str/includes? text term) term)))))
  (testing "unknown topics are not successful help requests"
    (doseq [args [["help" "typo"] ["typo" "--help"]]]
      (let [{:keys [exit text]} (main/run nil args)]
        (is (= 3 exit))
        (is (str/includes? text "Unknown help topic: typo"))))))

(deftest rename-test
  ;; Tests that the injected namespaces are separate from the project's own, and that
  ;; the metadata that projects use for clj-reload still works.
  (is (= "(ns cljdev.injected.clj-reload.keep (:require [cljdev.injected.cljdev.checker.core]))"
         (checker/rename "(ns clj-reload.keep (:require [cljdev.checker.core]))")))
  (is (= "cljdev.injected.cljdev.graph.interface" (checker/rename "cljdev.graph.interface")))
  (is (= ":clj-reload/keep" (checker/rename ":clj-reload/keep"))))

(defn- failure
  [n]
  {:test     (symbol "a.b-test" (str "t" n))
   :path     "/p/test/a/b_test.clj"
   :line     n
   :expected (str/join (repeat 500 "x"))
   :actual   "2"})

(deftest render-test
  ;; Tests the text and the exit code of results.
  (testing "a pass is one line"
    (let [result {:result :passed :tests 2 :test-namespaces 1 :reloaded 3}]
      (is (= "PASSED 2 tests in 1 namespace, 3 namespaces reloaded"
             (render/render "/p" result)))
      (is (str/includes? (render/render "/p" (assoc result :selection :vars))
                         "(var selection)"))
      (is (str/includes? (render/render "/p" (assoc result :selection :namespaces))
                         "(namespace selection)"))
      (is (str/includes? (render/render "/p" (assoc result :selection :all)) "(all tests)"))
      (is (= 0 (render/exit-code result)))))
  (testing "a failure has a path relative to the directory"
    (let [result {:result :tests-failed :tests 1 :test-namespaces 1
                  :failures [(assoc (failure 7) :expected "(= 1 (f))")]}]
      (is (= ["FAILED 1 failure, 1 test in 1 namespace ran"
              "a.b-test/t7  test/a/b_test.clj:7"
              "  expected: (= 1 (f))"
              "  actual:   2"
              "Fix the failure and repeat the command."]
             (str/split-lines (render/render "/p" result))))
      (is (= 1 (render/exit-code result)))))
  (testing "many failures are cut"
    (let [text (render/render "/p" {:result :tests-failed :tests 90 :test-namespaces 1
                                    :failures (mapv failure (range 90))})]
      (is (< (count text) 5000))
      (is (re-find #"and 83 more failures in a.b-test/t7, " text))))
  (testing "no tests is not a pass"
    (is (= 2 (render/exit-code {:result :no-tests})))))

(deftest check-guidance-test
  ;; The next action depends on why the change is not verified.
  (doseq [[outcome guidance]
          [[{:result :no-tests :changed '[app]} "focused test"]
           [{:result :no-tests :selection :all} "classpath settings"]
           [{:result :unchanged :last {:result :passed :tests 1 :test-namespaces 1}}
            "No tests ran this time"]
           [{:result :passed :tests 1 :test-namespaces 1 :reloaded 1 :unreached '[app]}
            "focused test"]
           [{:result :unreadable :errors []} "Fix the syntax"]
           [{:result :load-failed :namespace 'app} "Fix the load error"]
           [{:result :stuck :current 'app} "cljdev restart"]
           [{:result :error :message "oops"} "cljdev status"]]]
    (let [text (render/render "/p" outcome)]
      (is (str/includes? text guidance) text))))

(deftest stuck-repl-test
  ;; A delayed retry cannot replace a different process or start a stopped one.
  (let [settings {:runtime :bb}
        current {:token "current" :settings settings}
        transition #'repl/transition]
    (is (= :reuse (transition :check current settings nil)))
    (is (= :restart (transition :check current settings "current")))
    (is (= :reject (transition :check current {:runtime :jvm} "old")))
    (is (= :reject (transition :check nil settings "old")))))

(deftest deadline-test
  ;; Each wait has the same deadline, even when its own limit is longer.
  (is (= 2000 (time/budget 5000 1000 2000)))
  (is (= 25 (time/budget 5000 4975 30000)))
  (is (thrown? clojure.lang.ExceptionInfo (time/budget 5000 5000 2000)))
  (is (thrown? clojure.lang.ExceptionInfo (time/budget 5000 5001 2000))))
