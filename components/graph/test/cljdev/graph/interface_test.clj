(ns cljdev.graph.interface-test
  (:require [cljdev.graph.interface :as graph]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.test :refer [deftest is testing]])
  (:import (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

(deftest traversal-test
  ;; A cycle and two paths to the same node must not inflate impact or hide ties.
  (let [g (graph/from-dependencies '{app #{left right} left #{base} right #{base}
                                     base #{left} other #{}})]
    (testing "shortest distances in either direction, including each root"
      (is (= '{base 0 left 1 right 1 app 2} (graph/distances g :callers '[base])))
      (is (= '{app 0 left 1 right 1 base 2} (graph/distances g :dependencies '[app])))
      (is (= '{left 0 right 0 base 1 app 1} (graph/distances g :callers '[left right]))))
    (testing "all matches in the nearest layer only"
      (is (= '#{left right} (graph/nearest g :callers '[base] '#{app left right})))
      (is (= '#{app} (graph/nearest g :dependencies '[app] '#{app base})))
      (is (empty? (graph/nearest g :callers '[base] '#{other}))))))

(defn- with-sources
  [f]
  (let [dir (.toFile (Files/createTempDirectory "graph" (into-array FileAttribute [])))
        a (.getCanonicalPath (io/file dir "a.clj"))
        b (.getCanonicalPath (io/file dir "b.clj"))]
    (try
      (spit a "(ns a)\n(defn f [] 1)\n(defn g [] (f))")
      (spit b "(ns b (:require [a :as a]))\n(defn h [] (+ (a/f) (a/f) (a/g)))")
      (f a b)
      (finally
        (run! io/delete-file (reverse (file-seq dir)))))))

(defn- config-files
  [dir]
  (into {} (comp (filter #(.isFile %))
                 (map (fn [file] [(str (.relativize (.toPath dir) (.toPath file))) (slurp file)])))
        (file-seq dir)))

(deftest project-config-test
  ;; Both analysis modes need project rules, but must not install generated rules.
  (with-sources
    (fn [a b]
      (let [dir (.getParentFile (io/file a))
            config (io/file dir ".clj-kondo/config.edn")
            hook (io/file dir ".clj-kondo/hooks/a.clj")]
        (io/make-parents hook)
        (spit config "{:lint-as {a/deff clojure.core/defn}
                       :hooks {:macroexpand {a/emit hooks.a/emit}}}")
        (spit hook "(ns hooks.a) (defmacro emit [] (list 'a/f))")
        (spit a "(ns a)
                 (defmacro with-x {:clj-kondo/config '{:lint-as {a/with-x clojure.core/let}}}
                   [b & body] `(let ~b ~@body))
                 (defmacro ^:clj-kondo/macroexpand-hook expand-x [] 1)
                 (defn f [] 1)")
        (spit b "(ns b (:require [a :as a])) (a/deff g [] (a/emit))")
        (let [config-dir (.getParentFile config)
              before (config-files config-dir)]
          (shell/with-sh-dir dir
            (testing "check follows the call that the project hook adds"
              (is (= '#{b/g} (graph/callers (graph/build [a b]) 'a/f)))
              (is (= before (config-files config-dir))))
            (testing "test-gaps sees the definition that :lint-as introduces"
              (let [analysis (graph/reduce-analysis merge {} [a b])]
                (is (some #(= 'g (:name %)) (:var-definitions analysis))))
              (is (= before (config-files config-dir))))))))))

(deftest analysis-test
  ;; A call-site consumer needs data that a plain reference graph discards.
  (with-sources
    (fn [a b]
      (spit b "(ns b (:require [a :as a])) (defn- h [] [a/f (a/f)])")
      (let [{:keys [var-definitions var-usages]}
            (graph/reduce-analysis merge {} [a b])]
        (is (:private (some #(when (= 'h (:name %)) %) var-definitions)))
        (is (= {nil 1, 0 1}
               (frequencies (into [] (comp (filter #(= 'h (:from-var %)))
                                           (filter #(= 'f (:name %)))
                                           (map :arity)) var-usages))))))))

(deftest stateful-distances-test
  ;; Different paths to the same var can rule out different successors.
  (let [edges {[:test #{}] [[:helper #{:f}] [:helper #{}]]
               [:helper #{}] [[:f #{}]]
               [:f #{}] [[:helper #{}]]}]
    (is (= {[:test #{}] 0 [:helper #{:f}] 1 [:helper #{}] 1 [:f #{}] 2}
           (graph/distances-by edges [[:test #{}]])))))

(deftest var-graph-test
  ;; A snapshot answers queries about unloaded code even after the source changes.
  (with-sources
    (fn [a b]
      (let [g (graph/build [a b])]
        (spit b "(ns b)")
        (is (= {:defined-by 'clojure.core/defn :filename a :row 2 :col 1}
               (graph/definition g 'a/f)))
        (is (= '#{a/g b/h} (graph/callers g 'a/f)))
        (is (= '#{a/f a/g} (graph/dependencies g 'b/h)))
        (is (empty? (graph/callers g 'b/h)))
        (is (nil? (graph/definition g 'b/unknown)))))))

(deftest incremental-test
  ;; The caller controls invalidation and the set of files visible in a query.
  (with-sources
    (fn [a b]
      (let [indexed (graph/index-files {} [a b])
            subset (graph/from-files (select-keys indexed [a]))]
        (is (= '#{a/g} (graph/callers subset 'a/f)))
        (spit b "(ns b (:require [a :as a])) (defn h [] (a/g))")
        (let [fresh (graph/index-files (dissoc indexed b) [a b])
              g (graph/from-files fresh)]
          (is (identical? (indexed a) (fresh a)))
          (is (= '#{a/g} (graph/callers g 'a/f)))
          (is (= '#{b/h} (graph/callers g 'a/g))))
        (testing "incomplete analysis cannot be mistaken for no callers"
          (is (thrown? clojure.lang.ExceptionInfo (graph/from-files (assoc indexed b {}))))
          (spit b "(+ 1 2)")
          (is (thrown? clojure.lang.ExceptionInfo (graph/build [a b]))))))))
