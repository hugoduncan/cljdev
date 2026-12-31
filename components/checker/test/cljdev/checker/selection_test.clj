(ns cljdev.checker.selection-test
  (:require [cljdev.checker.selection :as selection]
            [cljdev.graph.interface :as graph]
            [clojure.test :refer [deftest is testing]]))

(def ^:private index
  (let [calls '{suite/direct #{app/f} suite/also #{app/f}
                suite/farther #{helper/f} helper/f #{app/f}
                suite/indirect #{helper/g} helper/g #{app/g}}]
    (assoc (graph/from-dependencies calls)
           :definitions (merge (zipmap '[suite/direct suite/also suite/farther suite/indirect]
                                       (repeat {:defined-by 'clojure.test/deftest}))
                               (zipmap '[app/f app/g app/unused]
                                       (repeat {:defined-by 'clojure.core/defn}))))))

(deftest nearest-tests-test
  ;; A short path for one change must not hide longer paths for another.
  (let [select #(get-in (#'selection/select-vars index %1 {:tests '[suite]} %2) [:only 'suite])]
    (testing "include ties and exclude the farther caller of f"
      (is (= '#{direct also indirect} (select '[app/f app/g] {}))))
    (testing "an edited test reaches itself"
      (is (= '#{farther} (select '[suite/farther] {}))))
    (testing "a previous failure survives a different change"
      (is (= '#{direct also indirect} (select '[app/f] '{suite #{indirect}}))))))

(deftest namespace-fallback-test
  ;; No partial narrowing when another change has no test or no usable analysis.
  (let [plan {:tests '[suite]}
        request {:paths ["app.clj"] :roots '[app/f app/unused]}
        indexed {"app.clj" {:analysis (select-keys index [:dependencies :definitions])}}]
    (doseq [files [indexed nil]]
      (is (= (assoc plan :selection :namespaces)
             (selection/narrow plan {} ["app.clj"] request files))))))

(deftest source-changes-test
  ;; A changed ns form or removed var makes the new graph insufficient.
  (let [scan (fn [content] {"app.clj" {:content content :namespaces {'app {}}}})
        before (scan "(ns app) (defn f [] 1) (defn g [] 2)")
        plan '{:tests [suite] :syms #{app} :namespaces {app {:paths ["app.clj"]}}}
        request #(selection/analysis-request before (scan %) ["app.clj"] plan false)]
    (is (= '[app/f] (:roots (request "(ns app) (defn f [] 0) (defn g [] 2)"))))
    (is (nil? (request "(ns app (:require clojure.set)) (defn f [] 0) (defn g [] 2)")))
    (is (nil? (request "(ns app) (defn f [] 0)")))))
