(ns cljdev.checker.selection
  "Select individual tests by reverse var references. Analysis is optional: a missing
   path to a test is not evidence that no tests are relevant."
  (:require [clj-reload.util :as reader]
            [clojure.edn :as edn]
            [clojure.java.shell :as shell]
            [clojure.set :as set]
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

(defn- analyze
  "Keep only project definitions and reverse edges, grouped by the referring file."
  [paths]
  (let [config {:output {:format :edn :analysis true :canonical-paths true}}
        {:keys [exit out]} (apply shell/sh "clj-kondo" "--parallel" "--cache" "false"
                                  "--skip-lint" "--config" (pr-str config) "--lint" paths)
        {:keys [var-definitions var-usages namespace-definitions]}
        (when (zero? exit) (:analysis (edn/read-string out)))]
    (when (and (vector? var-usages) (vector? var-definitions)
               (set/subset? (set paths) (into #{} (map :filename) namespace-definitions)))
      (let [defs (reduce (fn [index {:keys [filename ns name defined-by]}]
                           (assoc-in index [filename :defs [ns name]] defined-by))
                         {} var-definitions)]
        (reduce (fn [index {:keys [filename from from-var to name]}]
                  (if (and from-var (symbol? to) (not= to 'clojure.core))
                    (update-in index [filename :edges [to name]] (fnil conj #{}) [from from-var])
                    index))
                defs var-usages)))))

(defn- index-files
  [files paths]
  ;; Bound the size of each EDN response. The full report for psi was 80 MB.
  (let [missing (into [] (remove #(contains? (files %) :analysis)) paths)]
    (reduce (fn [indexed batch]
              (if-let [fresh (analyze batch)]
                (reduce (fn [result path]
                          (assoc-in result [path :analysis] (get fresh path {})))
                        indexed batch)
                (reduced nil)))
            files (partition-all 100 missing))))

(defn- graph
  [files]
  (reduce (fn [index {:keys [analysis]}]
            (-> index
                (update :defs into (:defs analysis))
                (update :edges #(merge-with into % (:edges analysis)))))
          {:defs {} :edges {}} (vals files)))

(defn- nearest
  "Breadth first, including distance zero for an edited test. Stop only after a
   complete layer; cycles cannot add previously visited vars."
  [{:keys [defs edges]} root]
  (when (#{'clojure.core/defn 'clojure.core/defn- 'clojure.core/def 'clojure.test/deftest}
         (defs root))
    (loop [seen #{} layer #{root}]
      (when (seq layer)
        (let [tests (into #{} (filter #(= 'clojure.test/deftest (defs %))) layer)
              visited (into seen layer)]
          (if (seq tests)
            tests
            (recur visited (into #{} (comp (mapcat edges) (remove visited)) layer))))))))

(defn- changed-vars
  [before files path]
  (let [syms (keys (get-in files [path :namespaces]))
        old (get-in before [path :content])
        vars (changes old (get-in files [path :content]))]
    (when (and (= 1 (count syms)) (seq vars))
      (mapv #(vector (first syms) %) vars))))

(defn- quick-plan
  [{:keys [tests] :as plan} chosen pending]
  ;; A set names individual tests. :waiting and :failed require a whole namespace
  ;; (e.g. a load failure or a fixture that threw outside a test).
  (let [retry (into {} (filter (comp set? val)) pending)
        whole (remove retry (keys pending))
        only (apply dissoc (merge-with into chosen retry) whole)]
    (assoc plan :selection (if (seq only) :vars :namespaces)
           :only only
           :tests (filterv #(or (contains? pending %) (chosen %)) tests))))

(defn- select-vars
  [indexed roots {:keys [tests] :as plan} pending]
  (let [index (graph indexed)
        hits (mapv #(nearest index %) roots)]
    (when (every? seq hits)
      (let [chosen (reduce (fn [m [n v]] (update m n (fnil conj #{}) v))
                           {} (into #{} cat hits))]
        (when (every? (set tests) (keys chosen))
          (quick-plan plan chosen pending))))))

(defn narrow
  "Returns [indexed-files selection]. Narrow tests, never the reload set. If any
   changed form cannot be traced, keep all affected namespace tests."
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
          (if-let [indexed (and (every? seq roots) (index-files files candidates))]
            [indexed (or (select-vars (select-keys indexed candidates) (into [] cat roots)
                                      plan pending) broad)]
            fallback))
        (catch Exception _
          ;; Missing executable, incompatible output or unreadable old revision.
          fallback)))))
