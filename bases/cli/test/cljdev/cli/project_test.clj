(ns cljdev.cli.project-test
  (:require [cljdev.cli.main :as main]
            [cljdev.cli.project :as project]
            [cljdev.cli.support :refer [command git! with-files with-managed-repl]]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]))

(defn- with-bb-project
  [f]
  (with-files {"bb.edn" "{}"} #(with-managed-repl % f)))

(deftest config-test
  ;; Inspect the next run from a subdirectory, without starting a process.
  (with-files {"bb.edn" "{}"}
    (fn [dir]
      (.mkdir (io/file dir "src"))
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
  (with-bb-project
    (fn [dir]
      (doseq [[config problem] [["{:runtime :jvm}" "requires deps.edn"]
                                ["{:runtime :unknown}" ":runtime"]
                                ["{:exclude-paths [\"../other\"]}" ":exclude-paths"]
                                ["{" "cljdev.edn"]]]
        (spit (io/file dir "cljdev.edn") config)
        (doseq [action ["config" "check" "test"]]
          (let [{:keys [exit text]} (main/run dir [action])]
            (is (= 3 exit))
            (is (str/includes? text problem) text)
            (is (str/includes? text "cljdev help config") text)))))))

(deftest jvm-startup-test
  ;; A comment in deps.edn must not invalidate the JVM process.
  (with-files {"deps.edn" "{:paths [\"src\"]}"}
    (fn [dir]
      (let [deps (io/file dir "deps.edn")
            startup #(project/startup (project/configuration dir))
            initial (startup)]
        (is (= :jvm (:runtime initial)))
        (spit deps ";; comment\n{:paths [\"src\"]}")
        (is (= initial (startup)))
        (spit deps "{:paths [\"test\"]}")
        (is (not= initial (startup)))))))

(deftest expired-command-test
  ;; A command with no remaining budget must not launch a process.
  (with-bb-project
    (fn [dir]
      (let [{:keys [text exit]} (main/check dir 0)]
        (is (= 1 exit) text)
        (is (str/includes? text "TIMED OUT") text)
        (is (str/includes? text "--timeout") text)
        (is (= "STOPPED" (command dir "status")))))))

(deftest runtime-test
  ;; A library with two manifests uses the JVM unless it opts into Babashka.
  (let [both #{"deps.edn" "bb.edn"}
        options #'project/project-options]
    (is (= :bb (:runtime (options "." #{"bb.edn"} nil))))
    (is (= :jvm (:runtime (options "." both nil))))
    (is (= "bb.edn" (:manifest (options "." both {:runtime :bb}))))
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"requires bb.edn"
                          (options "." #{"deps.edn"} {:runtime :bb})))))

(deftest settings-test
  ;; Validate settings before using them for either discovery or startup.
  (let [validate #'project/validate-settings]
    (doseq [bad [nil {:unknown true} {:runtime :other} {:exclude-paths "src"}
                 {:exclude-paths ["src/../other"]} {:exclude-paths ["/tmp"]}]]
      (is (thrown? clojure.lang.ExceptionInfo (validate bad)) (pr-str bad)))
    (is (= ["src/demo"] (:exclude-paths (validate {:exclude-paths ["src/demo"]}))))))

(deftest startup-inputs-test
  ;; Discovery settings and unused alias names do not belong on the command line.
  (let [config (#'project/with-classpath {:runtime :jvm :exclude-paths ["test"]}
                                         {:aliases {:test {} :dev {} :build {}}})]
    (is (= [:dev :test] (:aliases config)))
    (is (= (project/startup config) (project/startup (dissoc config :exclude-paths))))))

(deftest bb-startup-test
  ;; Compare the actual startup inputs, not file contents or discovery options.
  (with-files {"bb.edn" "{:paths [\"src\" \"test\"]}"}
    (fn [dir]
      (let [bb (io/file dir "bb.edn")
            startup #(project/startup (project/configuration dir))
            initial (startup)]
        (spit bb ";; comment\n{:paths [\"src\", \"test\"] :tasks {hello #(prn %)}}")
        (is (= initial (startup)))
        (spit (io/file dir "cljdev.edn") "{:exclude-paths [\"corpus\"]}")
        (is (= initial (startup)))
        (spit bb "{:paths [\"src\" \"extra\"]}")
        (is (not= initial (startup)))))))

(deftest classpath-warning-test
  ;; Discovery skips excluded directories, not names with the same prefix.
  (with-files {"corpus/example_test.bb" "(ns example-test)"
               "corpus-other/real_test.bb" "(ns real-test)"
               "test/visible_test.bb" "(ns visible-test)"}
    (fn [dir]
      (git! dir "init" "--quiet")
      (is (= [(.getCanonicalPath (io/file dir "corpus-other/real_test.bb"))]
             (project/tests-outside dir ["test"] true ["corpus/"]))))))
