(ns cljdev.checker.selection
  "Select individual tests by reverse var references.
   A missing path to a test is not evidence that no tests are relevant."
  (:require [clj-reload.util :as reader]
            [cljdev.graph.interface :as graph]
            [clojure.string :as str]))

(defn- forms
  "Compare source text, not read values: metadata and reader syntax can affect code.
   Keep unknown forms separately so that a change to one prevents narrowing."
  [content]
  (let [r (reader/string-reader content)]
    (loop [definitions {} other []]
      (.captureString r)
      (let [form (reader/read-form r)
            text (str/trim (.getString r))
            op (when (list? form) (first form))
            id (when (and (symbol? op) (symbol? (second form))
                          (#{"defn" "defn-" "def" "deftest"} (name op)))
                 (second form))]
        (cond
          (= ::reader/eof form) [definitions other]
          (and id (not (contains? definitions id)))
          (recur (assoc definitions id text) other)
          :else (recur definitions (conj other text)))))))

(defn- changes
  [old current]
  (when (and old current)
    (let [[before context] (try (forms old) (catch Exception _ nil))
          [after new-context] (forms current)]
      ;; Deleting or renaming a var can leave only stale references. Run the whole
      ;; namespace selection in that case rather than trust the new graph alone.
      (when (and (= context new-context) (every? after (keys before)))
        (into #{} (remove #(= (before %) (after %))) (keys after))))))

(defn- nearest-tests
  [index root]
  (let [defined-by #(:defined-by (graph/definition index %))]
    (when (#{'clojure.core/defn 'clojure.core/defn- 'clojure.core/def 'clojure.test/deftest}
           (defined-by root))
      (graph/nearest index :callers [root] #(= 'clojure.test/deftest (defined-by %))))))

(defn- changed-vars
  [before files path]
  (let [syms (keys (get-in files [path :namespaces]))
        old (get-in before [path :content])
        vars (changes old (get-in files [path :content]))]
    (when (and (= 1 (count syms)) (seq vars))
      (mapv #(symbol (str (first syms)) (str %)) vars))))

(defn- quick-plan
  [{:keys [tests] :as plan} chosen pending]
  ;; A set names individual tests. :waiting and :failed require a whole namespace
  ;; (e.g. a load failure or a fixture that threw outside a test).
  (let [retry (into {} (filter (comp set? val)) pending)
        whole (into [] (remove retry) (keys pending))
        only (apply dissoc (merge-with into chosen retry) whole)]
    (assoc plan :selection (if (seq only) :vars :namespaces)
           :only only
           :tests (filterv #(or (contains? pending %) (chosen %)) tests))))

(defn- select-vars
  [indexed roots {:keys [tests] :as plan} pending]
  (let [index (graph/from-files indexed)
        hits (mapv #(nearest-tests index %) roots)]
    (when (every? seq hits)
      (let [chosen (reduce (fn [m test-name]
                             (update m (symbol (namespace test-name)) (fnil conj #{})
                                     (symbol (name test-name))))
                           {} (into #{} cat hits))]
        (when (every? (set tests) (keys chosen))
          (quick-plan plan chosen pending))))))

(defn analysis-request
  "Returns the roots and paths needed to narrow this plan, or nil to skip analysis."
  [before files paths {:keys [namespaces tests syms]} bb?]
  (when (and (seq tests) (seq paths))
    (let [roots (mapv #(changed-vars before files %) paths)]
      (when (every? seq roots)
        (let [candidates (into #{} (mapcat #(get-in namespaces [% :paths])) syms)]
          ;; clj-kondo can omit :bb branches even when it finds other tests.
          (when-not (and bb? (some #(str/includes? (get-in files [% :content]) "#?") candidates))
            {:paths candidates :roots (into [] cat roots)}))))))

(defn narrow
  "Narrow only the tests. Retain the namespace plan if any change is untraced."
  [plan pending paths request indexed]
  (or (when (and (empty? paths) (seq (:tests plan)))
        (quick-plan plan {} pending))
      (when indexed
        (select-vars (select-keys indexed (:paths request)) (:roots request) plan pending))
      (assoc plan :selection :namespaces)))
