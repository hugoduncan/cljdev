(ns cljdev.checker.interface-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [cljdev.checker.core :as core]
            [cljdev.checker.source :as source])
  (:import (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

(defn- path-in
  ^String [dir path]
  (str (io/file dir path)))

(defn- write!
  "Writes files, a map from path to content, and gives each a new modification time."
  [dir files]
  (doseq [[path content] files
          :let [file (io/file dir path)]]
    (io/make-parents file)
    (spit file content)
    ;; clj-reload compares milliseconds, so the time must differ from the last write.
    (.setLastModified file (+ 1000 (System/currentTimeMillis)))))

(defn- delete-tree!
  [dir]
  (run! io/delete-file (reverse (file-seq (io/file dir)))))

(defn- unload!
  [sym]
  (remove-ns sym)
  (dosync (alter @#'clojure.core/*loaded-libs* disj sym)))

(defn- with-project
  "Calls f with a temporary project directory and a function that checks it.
   Writes files before the call and removes the project's namespaces afterwards."
  [files f]
  (let [dir     (.getCanonicalPath
                 (.toFile (Files/createTempDirectory "cljdev" (into-array FileAttribute []))))
        state   (atom {})
        before  (into #{} (map ns-name) (all-ns))
        check!  (fn [& {:as options}]
                  (core/check! state (merge {:dirs [dir] :timeout-ms 10000} options)))]
    (try
      (write! dir files)
      (f dir check!)
      (finally
        (let [{:keys [thread progress]} (:running @state)]
          (when thread
            (.join ^Thread thread 10000)
            (when (.isAlive ^Thread thread)
              (throw (ex-info "Checker still running; left its project intact" {:dir dir}))))
          ;; A timed-out check can have loaded files not yet in the last completed scan.
          (doseq [scan [(:files @state) (when progress (:files @progress))]
                  sym (keys (source/namespaces scan))
                  :when (and (not (before sym)) (find-ns sym))]
            (unload! sym)))
        (delete-tree! dir)))))

(def ^:private passing-project
  {"tmp/b.clj" "(ns tmp.b) (defn g [] 1)"
   "tmp/b_test.clj" "(ns tmp.b-test (:require [clojure.test :refer [deftest is]] [tmp.b :as b]))
                     (deftest example
                       (is (= 1 (b/g))))"})

(def ^:private dependency-project
  {"tmp/a.clj"      "(ns tmp.a)\n(defonce kept (atom 0))\n(defmacro one [] 1)\n(defn f [] (one))"
   "tmp/b.clj"      "(ns tmp.b (:require [tmp.a :as a]))\n(defn g [] (a/one))"
   "tmp/b_test.clj" "(ns tmp.b-test (:require [clojure.test :refer [deftest is testing]] [tmp.b :as b]))\n(deftest g-test\n  (testing \"g\" (println \"seen\") (is (= 1 (b/g)))))"
   "tmp/c.clj"      "(ns tmp.c)\n(defn h [] 1)"})

(defn- value
  [sym]
  (some-> (resolve sym) deref))

(deftest passing-check-test
  ;; Tests that a check loads what changed, runs the tests that reach it, and says what
  ;; no test reaches.
  (with-project (assoc passing-project "tmp/c.clj" "(ns tmp.c)")
    (fn [_ check!]
      (testing "the first check"
        (let [result (check!)]
          (is (= :passed (:result result)))
          (is (= 1 (:tests result) (:test-namespaces result)))
          (is (= '[tmp.c] (:unreached result)))
          (is (= [] (:warnings result)))))
      (testing "a check without a change repeats the last result"
        (let [result (check!)]
          (is (= :unchanged (:result result)))
          (is (= :passed (:result (:last result)))))))))

(deftest first-check-uses-git-test
  ;; Tests that the first check takes the changed files from Git, when it knows them.
  (with-project {"tmp/c.clj" "(ns tmp.c)"}
    (fn [dir check!]
      (is (= :unchanged (:result (check! :git-changed #{}))))
      (write! dir {"tmp/c.clj" "(ns tmp.c)\n(defn h [] 2)"})
      (is (= '[tmp.c] (:changed (check! :git-changed #{})))))))

(deftest changed-dependency-test
  ;; Tests that a change to a macro reaches the test through an unchanged namespace, and
  ;; that a failure has what is necessary to fix it.
  (with-project dependency-project
    (fn [dir check!]
      (check!)
      (reset! (value 'tmp.a/kept) 42)
      (write! dir {"tmp/a.clj" "(ns tmp.a)\n(defonce kept (atom 0))\n(defmacro one [] 2)"})
      (let [result  (check!)
            failure (first (:failures result))]
        (is (= :tests-failed (:result result)))
        (is (= {:test     'tmp.b-test/g-test
                :path     (path-in dir "tmp/b_test.clj")
                :line     3
                :context  "g"
                :expected "(= 1 (b/g))"
                :actual   "(not (= 1 2))"
                :output   "seen"}
               failure))
        (testing "state in a defonce is kept"
          (is (= 42 @(value 'tmp.a/kept)))))
      (testing "a failed test runs again when something else changes"
        (write! dir {"tmp/c.clj" "(ns tmp.c)\n(defn h [] 3)"})
        (is (= :tests-failed (:result (check!)))))
      (testing "the fix passes"
        (write! dir {"tmp/a.clj" (dependency-project "tmp/a.clj")})
        (is (= :passed (:result (check!))))))))

(deftest old-modification-time-test
  ;; A content change must reach the dependent test even with an old timestamp.
  (with-project dependency-project
    (fn [dir check!]
      (check!)
      (write! dir {"tmp/a.clj" "(ns tmp.a)\n(defmacro one [] 5)"})
      (.setLastModified (io/file dir "tmp/a.clj") 1000)
      (is (= :tests-failed (:result (check!)))))))

(deftest new-test-with-old-timestamp-test
  ;; A newly discovered test must load even with an old timestamp.
  (with-project passing-project
    (fn [dir check!]
      (check!)
      (write! dir {"tmp/c_test.clj" "(ns tmp.c-test (:require [clojure.test :refer [deftest is]]))
                                     (deftest added (is true))"})
      (.setLastModified (io/file dir "tmp/c_test.clj") 1000)
      (is (= [:passed 1] ((juxt :result :tests) (check!)))))))

(deftest repl-definition-test
  ;; An unrelated edit also restores a definition replaced at the REPL.
  (with-project (assoc passing-project "tmp/c.clj" "(ns tmp.c) (defn h [] 1)")
    (fn [dir check!]
      (check!)
      (binding [*ns* (the-ns 'tmp.c) *file* "NO_SOURCE_PATH"]
        (eval '(defn h [] :repl)))
      (write! dir {"tmp/b.clj" (str (passing-project "tmp/b.clj") "\n")})
      (is (= :passed (:result (check!))))
      (is (= 1 ((value 'tmp.c/h)))))))

(deftest deleted-test-test
  ;; Tests that a test that is no longer on disk does not run.
  (with-project passing-project
    (fn [dir check!]
      (check!)
      (write! dir {"tmp/b_test.clj" "(ns tmp.b-test (:require [clojure.test :refer [deftest is]] [tmp.b :as b]))"})
      (is (= :no-tests (:result (check!))))
      (io/delete-file (io/file dir "tmp/b_test.clj"))
      (check!)
      (is (nil? (find-ns 'tmp.b-test))))))

(deftest unreadable-test
  ;; Tests that a file that cannot be read is reported, and leaves the process alone.
  (with-project passing-project
    (fn [dir check!]
      (check!)
      (write! dir {"tmp/b.clj" "(ns tmp.b)\n(defn g [] 9"})
      (let [{:keys [result errors]} (check!)]
        (is (= :unreadable result))
        (is (= (path-in dir "tmp/b.clj") (:path (first errors))))
        (is (str/includes? (:message (first errors)) "EOF while reading"))
        (is (= 1 ((value 'tmp.b/g)))))
      (testing "again, because the file is still not readable"
        (is (= :unreadable (:result (check!)))))
      (testing "in a new file that nothing has loaded"
        (write! dir {"tmp/b.clj" (passing-project "tmp/b.clj")
                     "tmp/d_test.clj" "(ns tmp.d-test))"})
        (is (= [(path-in dir "tmp/d_test.clj")] (mapv :path (:errors (check!)))))))))

(deftest load-failure-test
  ;; Tests that a load failure names its place, and that the blocked tests run later.
  (with-project passing-project
    (fn [dir check!]
      (check!)
      (write! dir {"tmp/b.clj" "(ns tmp.b)\n\n(defn g [] (nope))"})
      (let [{:keys [message] :as result} (check!)]
        (is (= {:result    :load-failed
                :namespace 'tmp.b
                :path      (path-in dir "tmp/b.clj")
                :line      3
                :blocked   '[tmp.b-test]}
               (select-keys result [:result :namespace :path :line :blocked])))
        (is (str/includes? message "Unable to resolve symbol: nope")))
      (testing "again, when nothing changed"
        (is (= :load-failed (:result (check!)))))
      (testing "and passes when it is fixed"
        (write! dir {"tmp/b.clj" (passing-project "tmp/b.clj")})
        (is (= [:passed 1] ((juxt :result :tests) (check!))))))))

(deftest untested-load-failure-test
  ;; Retry a failed load even without blocked tests, then clear the retry on success.
  (with-project {"tmp/solo.clj" "(ns tmp.solo) (defn f [] (missing))"}
    (fn [dir check!]
      (dotimes [_ 2]
        (is (= [:load-failed 'tmp.solo []] ((juxt :result :namespace :blocked) (check!)))))
      (write! dir {"tmp/solo.clj" "(ns tmp.solo) (defn f [] 1)"})
      (is (= :no-tests (:result (check!))))
      (is (= :unchanged (:result (check!)))))))

(deftest thrown-exception-test
  ;; Tests that an exception is described with the frames of the project only.
  (with-project (assoc passing-project
                       "tmp/b.clj"
                       "(ns tmp.b)\n(defn g []\n  (throw (ex-info \"no\" {:id 7})))")
    (fn [_ check!]
      (let [{:keys [error stack line]} (first (:failures (check!)))]
        (is (= "clojure.lang.ExceptionInfo: no {:id 7}" error))
        (is (= 3 line))
        (is (= "tmp.b/g (b.clj:3)" (first stack)))
        (is (every? #(str/starts-with? % "tmp.") stack))))))

(deftest fixture-exception-test
  ;; Tests that an exception in a fixture is a failure of the test namespace.
  (with-project {"tmp/b_test.clj" "(ns tmp.b-test (:require [clojure.test :refer [deftest is use-fixtures]]))
                                     (use-fixtures :once (fn [_] (throw (Exception. \"fixture\"))))
                                     (deftest example (is true))"}
    (fn [_ check!]
      (let [result (check!)]
        (is (= :tests-failed (:result result)))
        (is (= 'tmp.b-test (:test (first (:failures result)))))
        (is (= :tests-failed (:result (check!))))))))

(def ^:private gated-project
  "A project that waits at the gate during h-test."
  (assoc passing-project
         "tmp/c.clj"      "(ns tmp.c)\n(defn h []\n  (tmp.gate/wait!))"
         "tmp/c_test.clj" "(ns tmp.c-test (:require [clojure.test :refer [deftest is]] [tmp.c :as c]))\n(deftest h-test (is (= 1 (c/h))))"))

(defn- with-blocked-check
  "Starts a check and calls f when the project reaches tmp.gate/wait!."
  [files f]
  (let [entered (promise)
        gate (promise)]
    (when (find-ns 'tmp.gate)
      (throw (ex-info "Gate namespace already in use" {})))
    (intern (create-ns 'tmp.gate) 'wait!
            (fn []
              (deliver entered true)
              (deref gate 10000 :gate-expired)))
    (try
      (with-project files
        (fn [dir check!]
          (try
            ;; The first timeout can occur in any phase. Inspect progress only at the gate.
            (when (and (is (= :timed-out (:result (check! :timeout-ms 1))))
                       (is (deref entered 10000 false) "Check did not reach the gate"))
              (f dir check! gate))
            (finally
              (deliver gate :released)))))
      (finally
        (remove-ns 'tmp.gate)))))

(def ^:private position
  (juxt :result :phase :current :finished :selected))

(deftest time-limit-test
  ;; Tests that a check that runs out of time says where it is, and that the next check
  ;; continues it.
  (with-blocked-check gated-project
    (fn [_ check! gate]
      (let [result (check! :timeout-ms 1)]
        (is (= [:timed-out :test 'tmp.c-test/h-test 1 2] (position result)))
        (is (some #(str/starts-with? % "tmp.c/h (c.clj:3)") (:stack result))))
      (is (= [:timed-out :test 'tmp.c-test/h-test 1 2]
             (position (check! :timeout-ms 1))))
      (deliver gate 1)
      (is (= [:passed 2] ((juxt :result :tests) (check!))))
      (is (= :unchanged (:result (check!)))))))

(deftest full-run-after-timeout-test
  ;; Finishing an earlier selective check does not satisfy a request for all tests.
  (with-blocked-check gated-project
    (fn [_ check! gate]
      (deliver gate 1)
      (is (= [:passed 2 :all] ((juxt :result :tests :selection) (check! :all? true)))))))

(deftest outdated-check-test
  ;; Tests that a change to a file ends a check that still runs, and never gives the
  ;; result of the old files.
  (with-blocked-check gated-project
    (fn [dir check! gate]
      (is (= :timed-out (:result (check! :timeout-ms 1))))
      (write! dir {"tmp/c.clj" "(ns tmp.c)\n(defn h [] 1)"})
      (testing "while the old test does not end"
        (is (= [:stuck :test 'tmp.c-test/h-test 1 2]
               (position (check! :cancel-ms 1))
               (position (check! :cancel-ms 1)))))
      (testing "after the old test ends, with a result that is now wrong"
        (deliver gate :wrong)
        (is (= [:passed 1] ((juxt :result :tests) (check!))))))))

(deftest slow-load-test
  ;; Tests that a load that takes too long continues, and the next check uses it.
  (with-blocked-check (assoc passing-project "tmp/c.clj" "(ns tmp.c) (tmp.gate/wait!)")
    (fn [_ check! gate]
      (is (= [:timed-out :load] ((juxt :result :phase) (check! :timeout-ms 1))))
      (deliver gate :continue)
      (is (= [:passed 1] ((juxt :result :tests) (check!)))))))

(deftest scripts-test
  ;; Tests that a file without a namespace does not stop a check.
  (with-project (assoc passing-project "script.clj" "(require 'clojure.set)\n(println 1)")
    (fn [_ check!]
      (is (= :passed (:result (check!)))))))

(def ^:private selection-project
  {"tmp/a.clj" "(ns tmp.a)\n(defn f [] 1)\n(defn g [] 2)"
   "tmp/b.clj" "(ns tmp.b (:require [tmp.a :as a]))\n(defn g [] (a/g))"
   "tmp/a_test.clj"
   "(ns tmp.a-test (:require [clojure.test :refer [deftest is]] [tmp.a :as a] [tmp.b :as b]))
    (defn via-f [] (a/f))
    (defn via-g [] (b/g))
    (deftest direct (is (= 1 (a/f))))
    (deftest also-direct (is (pos? (a/f))))
    (deftest farther (is (= 1 (via-f))))
    (deftest indirect (is (= 2 (via-g))))
    (deftest unrelated (is true))"})

(deftest all-tests-test
  ;; A full run includes tests that a previous check did not load or select.
  (with-project (assoc selection-project "tmp/b_test.clj"
                       "(ns tmp.b-test (:require [clojure.test :refer [deftest is]]))
                        (deftest independent (is true))")
    (fn [dir check!]
      (let [all! #(check! :all? true)
            summary (juxt :result :tests :test-namespaces :selection)]
        (is (= :unchanged (:result (check! :git-changed #{}))))
        (is (= [:passed 6 2 :all] (summary (all!))))
        (let [again (all!)]
          (is (= [:passed 6 2 :all] (summary again)))
          (is (= 0 (:reloaded again))))
        (write! dir {"tmp/a.clj" "(ns tmp.a) (defn f [] 0) (defn g [] 2)"})
        (is (= [:tests-failed 6 2 :all] (summary (all!))))
        (is (= [:tests-failed 3 1 :vars] (summary (check!))))
        (write! dir {"tmp/a.clj" (selection-project "tmp/a.clj")})
        (is (= [:passed 6 2 :all] (summary (all!))))
        (is (= :unchanged (:result (check!))))))))

(deftest edited-test-retry-test
  ;; A failed test stays selected when the next edit reaches other tests.
  (with-project selection-project
    (fn [dir check!]
      (is (= 5 (:tests (check!))))
      (write! dir {"tmp/a_test.clj" (str/replace (selection-project "tmp/a_test.clj")
                                                 "(is true)" "(is false)")})
      (dotimes [_ 2]
        (let [result (check!)]
          (is (= [:tests-failed 1 :vars] ((juxt :result :tests :selection) result)))
          (is (= 'tmp.a-test/unrelated (-> result :failures first :test)))))
      (write! dir {"tmp/a.clj" "(ns tmp.a) (defn f [] 0) (defn g [] 0)"})
      (let [result (check!)]
        (is (= [:tests-failed 4 :vars] ((juxt :result :tests :selection) result)))
        (is (= '#{tmp.a-test/direct tmp.a-test/also-direct tmp.a-test/indirect tmp.a-test/unrelated}
               (into #{} (map :test) (:failures result))))))))

(deftest namespace-fallback-test
  ;; Execute the full namespace when only part of an edit can be traced.
  (with-project selection-project
    (fn [dir check!]
      (check!)
      (doseq [content ["(ns tmp.a) (defn f [] (inc 0)) (defn g [] 2) (defn unused [] 3)"
                       (selection-project "tmp/a.clj")
                       "(ns tmp.a (:require clojure.set)) (defn f [] (inc 0)) (defn g [] 2)"]]
        (write! dir {"tmp/a.clj" content})
        (is (= [:passed 5 :namespaces] ((juxt :result :tests :selection) (check!))) content)))))

(deftest selected-test-fixtures-test
  ;; Both fixture scopes must apply even when only one test of a namespace runs.
  (with-project (update selection-project "tmp/a_test.clj" str
                        "\n(def ^:dynamic *a* false)
                         (def ^:dynamic *b* false)
                         (clojure.test/use-fixtures :once (fn [t] (binding [*a* true] (t))))
                         (clojure.test/use-fixtures :each (fn [t] (binding [*b* true] (t))))
                         (deftest fixture-test (is (and *a* *b*)))")
    (fn [dir check!]
      (check!)
      (let [path "tmp/a_test.clj"]
        (write! dir {path (str/replace (slurp (io/file dir path)) "(and *a* *b*)" "(and *b* *a*)")})
        (is (= [:passed 1 :vars] ((juxt :result :tests :selection) (check!))))))))

(deftest project-cleanup-test
  ;; A library loaded during a check belongs to the process, not the project.
  (let [other (gensym "other")]
    (try
      (with-project {"tmp/local.clj" "(ns tmp.local)"}
        (fn [_ check!]
          (create-ns other)
          (check!)
          (is (some? (find-ns 'tmp.local)))))
      (is (nil? (find-ns 'tmp.local)))
      (is (some? (find-ns other)))
      (finally
        (remove-ns other)))))
