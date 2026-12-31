(ns cljdev.cli.gaps-test
  (:require [cljdev.cli.gaps :as gaps]
            [cljdev.cli.main :as main]
            [clojure.java.io :as io]
            [cljdev.cli.support :refer [git! with-files]]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]))

(defn- with-project
  [source tests f]
  (with-files {"app.cljc" (str "(ns app)\n" source)
               "suite.clj" (str "(ns suite (:require [app :as a] [clojure.test :refer [deftest]]))\n" tests)}
    (fn [dir]
      (f dir (mapv #(.getCanonicalPath (io/file dir %)) ["app.cljc" "suite.clj"])))))

(deftest test-gaps-command-test
  ;; Exercise the actual CLI dispatch, including discovery of an untracked suite.
  (with-project
    "(defn- hidden [] 0) (defn ^:private secret [] 0) (def data 1)
     (defmacro m [] 1) (defn bare [] 0) (defn wrapped [] 1)
     (defn called [] (wrapped)) (defn via-helper [] 2) (defn via-two [] 3)
     #?(:cljs (defn js-only [] 0)) (throw (Exception.))"
    "(defn- helper [] (a/via-helper)) (defn- inner [] (a/via-two))
     (defn outer [] (inner)) (deftest example (a/called) (helper) (outer) (some? a/bare))"
    (fn [dir _]
      (git! dir "init" "--quiet")
      (git! dir "add" "app.cljc")
      (testing "only public Clojure functions without direct tests are listed"
        (let [{:keys [exit text]} (main/run dir ["test-gaps" "app"])]
          (is (= 0 exit) text)
          (is (= ["No test call path:" "  bare" "Indirect only:"
                  "  via-two  distance 3" "  wrapped  distance 2"
                  "5 public functions, 2 directly tested, 2 indirect only, 1 without a test call path."]
                 (str/split-lines text)))))
      (testing "a missing namespace or broken analysis does not yield an empty report"
        (is (= 3 (:exit (main/run dir ["test-gaps" "absent"]))))
        (spit (io/file dir "suite.clj") "(ns suite) (deftest bad")
        (is (= 3 (:exit (main/run dir ["test-gaps" "app"]))))))))

(deftest replacement-scope-test
  ;; Replacement targets and calls to replacements cannot count, even through helpers.
  (with-project
    "(defn target [] 0) (defn through [] 0) (defn hidden [] 0) (defn nested [] 0)
     (defn local [] 0) (defn unrelated [] 0) (defn real [] 0) (defn literal [] 0)"
    "(defn- helper [] (a/through)) (defn- replaced [] (a/hidden))
     (defn- inside [] (with-redefs [a/local identity] (a/local)))
     (defn- shared [] (a/real))
     (deftest t
       (with-redefs [a/target identity a/through (constantly 1) replaced identity]
         (helper) (replaced) (a/unrelated)
         (with-redefs [a/nested identity] (a/nested) (helper)))
       (inside)
       (with-redefs-fn {#'a/literal identity} #(a/literal))
       (with-redefs-fn {(var a/literal) identity} #(a/literal))
       (#(with-redefs [a/target identity] (a/target)))
       (with-redefs [a/real identity] (shared)) (shared))"
    (fn [_ paths]
      (is (= {:total 8 :direct 2 :indirect {}
              :missing '#{app/target app/through app/hidden app/nested app/local app/literal}}
             (gaps/report paths 'app))))))

(def ^:private bb-library
  {"bb.edn" "{:paths [\"src\" \"test\"]}"
   "src/lib.bb" "(ns lib) (defn f [] 1)"
   "test/lib_test.bb" "(ns lib-test (:require [clojure.test :refer [deftest is]] [lib :as lib]))
                       (deftest example (is (= 1 (lib/f))))"})

(deftest bb-discovery-test
  ;; Discover .bb files only for the Babashka runtime, without starting a REPL.
  (with-files bb-library
    (fn [dir]
      (git! dir "init" "--quiet")
      (let [report #(main/run dir ["test-gaps" "lib"])]
        (let [{:keys [exit text]} (report)]
          (is (zero? exit) text)
          (is (str/includes? text "1 directly tested") text))
        (spit (io/file dir "deps.edn") "{}")
        (is (= 3 (:exit (report))))
        (spit (io/file dir "cljdev.edn") "{:runtime :bb}")
        (let [{:keys [exit text]} (report)]
          (is (zero? exit) text)
          (is (str/includes? text "1 directly tested") text))
        (is (= "STOPPED" (:text (main/run dir ["status"]))))))))

(deftest discovery-exclusions-test
  ;; Exclude broken fixtures and tests from analysis, not similarly named directories.
  (with-files (assoc bb-library
                     "corpus/example_test.bb" "(ns broken"
                     "corpus-other/real_test.bb" "(ns real-test (:require [lib :as lib]
                                                                        [clojure.test :refer [deftest]]))
                                                 (deftest real (lib/f))"
                     "cljdev.edn" "{:exclude-paths [\"corpus/\" \"test\"]}")
    (fn [dir]
      (git! dir "init" "--quiet")
      (let [report #(main/run dir ["test-gaps" "lib"])]
        (let [{:keys [exit text]} (report)]
          (is (zero? exit) text)
          (is (str/includes? text "1 directly tested") text))
        (io/delete-file (io/file dir "corpus-other/real_test.bb"))
        (let [{:keys [exit text]} (report)]
          (is (zero? exit) text)
          (is (str/includes? text "0 directly tested") text))))))
