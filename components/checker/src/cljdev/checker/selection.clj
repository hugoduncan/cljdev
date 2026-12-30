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
    (let [[before context] (forms old)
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

(defn narrow
  "Returns [indexed-files selection].
   Narrow tests, never the reload set. If any changed form cannot be traced,
   keep all affected namespace tests."
  [before files paths pending {:keys [namespaces tests syms] :as plan}]
  (let [broad (assoc plan :selection :namespaces)
        fallback [files broad]]
    (cond
      (empty? tests) fallback
      (empty? paths) [files (quick-plan plan {} pending)]
      :else
      (try
        (let [roots (mapv #(changed-vars before files %) paths)
              candidates (into #{} (mapcat #(get-in namespaces [% :paths])) syms)]
          ;; clj-kondo can omit :bb branches even when it reports a path to other tests.
          (if-let [indexed (and (every? seq roots)
                                (not (and (System/getProperty "babashka.version")
                                          (some #(str/includes? (get-in files [% :content]) "#?") candidates)))
                                (graph/index-files files candidates))]
            [indexed (or (select-vars (select-keys indexed candidates) (into [] cat roots)
                                      plan pending) broad)]
            fallback))
        (catch Exception _
          ;; Missing executable, incompatible output or unreadable old revision.
          fallback)))))
