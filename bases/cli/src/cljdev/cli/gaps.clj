(ns cljdev.cli.gaps
  "Find public functions without a direct test, without loading the project."
  (:require [cljdev.graph.interface :as graph]
            [clojure.string :as str]
            [rewrite-clj.node :as node]
            [rewrite-clj.parser :as parser]))

(defn- position
  [{:keys [row col]}]
  [row col])

(defn- end-position
  [{:keys [end-row end-col]}]
  [end-row end-col])

(defn- forms
  [n]
  (into [] (remove node/printable-only?) (node/children n)))

(defn- binding-position
  [n]
  ;; Literal with-redefs-fn maps use #'f or (var f) instead of f.
  (position (meta (case (node/tag n)
                    :var (first (forms n))
                    :list (second (forms n))
                    n))))

(defn- scope
  [ends targets n]
  (when (and (#{:list :fn} (node/tag n)) (ends (end-position (meta n))))
    (let [[_ bindings] (forms n)]
      (when (#{:vector :map} (node/tag bindings))
        {:start (end-position (meta bindings))
         :end (end-position (meta n))
         :vars (into #{} (keep (comp targets binding-position))
                     (take-nth 2 (forms bindings)))}))))

(defn- target-var
  [{:keys [to] var-name :name}]
  (symbol (str to) (str var-name)))

(defn- scopes
  "Resolve binding keys by source position, not spelling.
   Replacement expressions precede the scope of the new bindings."
  [path usages]
  (let [redef? #(and (= 'clojure.core (:to %))
                     (#{'with-redefs 'with-redefs-fn} (:name %))
                     (:arity %))
        ends (into #{} (comp (filter redef?) (map end-position)) usages)]
    (when (seq ends)
      (let [targets (into {} (map (juxt position target-var)) usages)]
        (into [] (keep (partial scope ends targets))
              (tree-seq node/inner? node/children (parser/parse-file-all path)))))))

(defn- replacements
  [regions site]
  (reduce (fn [blocked {:keys [start end vars]}]
            (if (and (not (neg? (compare site start))) (neg? (compare site end)))
              (into blocked vars)
              blocked))
          #{} regions))

(defn- add-calls
  [calls path usages]
  (let [regions (scopes path usages)]
    (reduce (fn [result {:keys [from from-var to arity] :as usage}]
              (if (and from-var arity (symbol? to) (not= 'clojure.core to))
                (update result (symbol (str from) (str from-var)) (fnil conj #{})
                        [(target-var usage) (replacements regions (position usage))])
                result))
            calls usages)))

(defn- clj?
  [entry]
  (not= :cljs (:lang entry)))

(defn- index-batch
  [index {:keys [namespace-definitions var-definitions var-usages]}]
  (let [definition (fn [{ns-sym :ns var-name :name :as d}]
                     [(symbol (str ns-sym) (str var-name))
                      (select-keys d [:defined-by :private :macro :fixed-arities :varargs-min-arity])])
        by-file (group-by :filename (filterv clj? var-usages))]
    (-> index
        (update :namespaces into (comp (filter clj?) (map :name)) namespace-definitions)
        (update :definitions into (comp (filter clj?) (map definition)) var-definitions)
        (update :calls #(reduce-kv add-calls % by-file)))))

(defn- successors
  "Carry redefinitions through helpers and production calls.
   Keeping the set on the path lets another test reach the same var without the replacement."
  [calls [caller inherited]]
  (into #{} (keep (fn [[target local]]
                    (let [blocked (into inherited local)]
                      (when-not (blocked target) [target blocked]))))
        (calls caller)))

(defn- function?
  [{:keys [defined-by fixed-arities varargs-min-arity macro]}]
  (and (not macro)
       (or (#{'clojure.core/defn 'clojure.core/defn-} defined-by)
           (and (= 'clojure.core/def defined-by) (or fixed-arities varargs-min-arity)))))

(defn- direct-calls
  [definitions next-calls [test-var :as root]]
  (let [first-hop (next-calls root)
        helper? (fn [[v]] (and (= (namespace test-var) (namespace v))
                               (function? (definitions v))))]
    (into (into #{} (map first) first-hop)
          (comp (filter helper?) (mapcat next-calls) (map first)) first-hop)))

(defn report
  "Classifies the public functions of sym by their static call paths from tests."
  [paths sym]
  (let [{:keys [namespaces definitions calls]}
        (graph/reduce-analysis index-batch {:namespaces #{} :definitions {} :calls {}} paths)]
    (when-not (namespaces sym)
      (throw (ex-info (str "Namespace not found: " sym) {:namespace sym})))
    (let [public (into #{} (keep (fn [[v d]]
                                   (when (and (= (str sym) (namespace v))
                                              (function? d) (not (:private d)))
                                     v))) definitions)
          roots (into [] (keep (fn [[v d]]
                                 (when (= 'clojure.test/deftest (:defined-by d)) [v #{}]))) definitions)
          next-calls (partial successors calls)
          direct (into #{} (comp (mapcat #(direct-calls definitions next-calls %)) (filter public)) roots)
          distances (reduce-kv (fn [result [v] distance]
                                 (if (and (public v) (not (direct v)))
                                   (update result v (fnil min distance) distance)
                                   result))
                               (sorted-map) (graph/distances-by next-calls roots))]
      {:total (count public) :direct (count direct) :indirect distances
       :missing (into (sorted-set) (comp (remove direct) (remove distances)) public)})))

(defn render
  "Formats a report, listing only gaps by unqualified name."
  [{:keys [total direct indirect missing]}]
  (str/join "\n"
            (concat (when (seq missing)
                      (into ["No test call path:"] (map #(str "  " (name %))) missing))
                    (when (seq indirect)
                      (into ["Indirect only:"] (map (fn [[v d]] (str "  " (name v) "  distance " d))) indirect))
                    [(str total (if (= 1 total) " public function, " " public functions, ") direct " directly tested, "
                          (count indirect) " indirect only, " (count missing) " without a test call path.")])))
