(ns cljdev.cli.gaps-test
  (:require [cljdev.cli.gaps :as gaps]
            [cljdev.cli.main :as main]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]])
  (:import (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

(defn- with-project
  [source tests f]
  (let [dir (.toFile (Files/createTempDirectory "test-gaps" (into-array FileAttribute [])))
        app (io/file dir "app.cljc")
        suite (io/file dir "suite.clj")]
    (try
      (spit app (str "(ns app)\n" source))
      (spit suite (str "(ns suite (:require [app :as a] [clojure.test :refer [deftest]]))\n" tests))
      (f dir [(.getCanonicalPath app) (.getCanonicalPath suite)])
      (finally
        (run! io/delete-file (reverse (file-seq dir)))))))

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
      (is (zero? (:exit (shell/sh "git" "init" "--quiet" :dir dir))))
      (is (zero? (:exit (shell/sh "git" "add" "app.cljc" :dir dir))))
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
