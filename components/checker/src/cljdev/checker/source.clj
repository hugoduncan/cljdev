(ns cljdev.checker.source
  "The Clojure files of a project, the namespaces that they define, and which
   namespaces depend on which.

   A scan is a map from the canonical path of a file to a map:
     :content      the source for comparison with the next edit
     :analysis     optional clj-kondo data for this content
     :namespaces   a map from namespace symbol to {:requires :meta}
     :error        {:line :message}, when the file cannot be read"
  (:require [clj-reload.parse :as parse]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str])
  (:import (clojure.lang LineNumberingPushbackReader)
           (java.io File StringReader)))

(defn- clojure-file?
  [^File file]
  (and (.isFile file)
       (some? (re-find #"\.cljc?$" (.getName file)))))

(defn- clojure-paths
  [dirs]
  (into []
        (comp (mapcat #(file-seq (io/file %)))
              (filter clojure-file?)
              (map #(.getCanonicalPath ^File %))
              (distinct))
        dirs))

(defn- read-error
  [^LineNumberingPushbackReader reader exception]
  {:line    (or (:clojure.error/line (ex-data exception))
                (.getLineNumber reader))
   :message (ex-message (or (ex-cause exception) exception))})

(defn- parse-content
  [path content]
  (let [reader (LineNumberingPushbackReader. (StringReader. content))]
    (try
      {:namespaces (update-vals (parse/read-file reader (io/file path))
                                #(select-keys % [:requires :meta]))}
      (catch Exception e
        ;; clj-reload refuses a script that has no ns form and supplies the :form.
        ;; Such a file defines no namespace, so there is nothing to reload.
        (if (:form (ex-data e))
          {:namespaces {}}
          {:error (read-error reader e)})))))

(defn git-paths
  "Includes deletions in classpath directories, even when their parents are gone."
  [dirs paths]
  (let [prefixes (mapv #(str (.getCanonicalPath (io/file %)) File/separator) dirs)]
    (into #{} (filter (fn [path]
                        (and (re-find #"\.cljc?$" path)
                             (some #(str/starts-with? path %) prefixes)))) paths)))

(defn committed-files
  "Returns the previous source and namespace of changed paths on the first check.
   An untracked file has no baseline, so it requires namespace selection."
  [paths]
  (when (seq paths)
    (let [{:keys [exit out]} (shell/sh "git" "rev-parse" "--show-toplevel")]
      (when (zero? exit)
        (let [root (str (str/trim out) File/separator)]
          (into {}
                (keep (fn [path]
                        (when (str/starts-with? path root)
                          (let [revision (str "HEAD:" (subs path (count root)))
                                result (shell/sh "git" "show" revision)
                                content (:out result)]
                            (when (zero? (:exit result))
                              [path (assoc (parse-content path content) :content content)])))))
                paths))))))

(defn scan
  "Returns the scan of the Clojure files in dirs.
   Parses again only the files whose content differs from the previous scan."
  [previous dirs]
  (into {}
        (map (fn [path]
               (let [content (slurp path)
                     known   (get previous path)]
                 [path (if (= content (:content known))
                         known
                         (assoc (parse-content path content)
                                :content content))])))
        (clojure-paths dirs)))

(defn changed-paths
  "Returns the paths of the files that were added, deleted or changed."
  [before after]
  (into #{}
        (remove #(= (get-in before [% :content]) (get-in after [% :content])))
        (concat (keys before) (keys after))))

(defn namespaces
  "Returns a map from each namespace of the scan to {:requires :meta :paths}."
  [scan]
  (reduce (fn [result [path sym {:keys [requires meta]}]]
            (-> result
                (update-in [sym :requires] (fnil into #{}) requires)
                (update-in [sym :meta] merge meta)
                (update-in [sym :paths] (fnil conj #{}) path)))
          {}
          (for [[path file] scan
                [sym info]  (:namespaces file)]
            [path sym info])))

(defn defined-in
  "Returns the set of the namespaces that the files at paths define."
  [scan paths]
  (into #{} (mapcat #(keys (get-in scan [% :namespaces]))) paths))

(defn distances
  "Returns a map from each namespace that depends on any of the syms to the length of
   its shortest path to one of them. The syms do not need to be in the project."
  [namespaces syms]
  (let [direct (reduce (fn [result [sym required]]
                         (update result required (fnil conj #{}) sym))
                       {}
                       (for [[sym {:keys [requires]}] namespaces
                             required requires]
                         [sym required]))]
    (loop [found    {}
           distance 1
           frontier (set syms)]
      (let [added (into #{} (comp (mapcat direct) (remove found)) frontier)]
        (if (empty? added)
          found
          (recur (into found (map #(vector % distance)) added)
                 (inc distance)
                 added))))))

(defn dependents
  "Returns the namespaces that depend on any of the syms, directly or not."
  [namespaces syms]
  (set (keys (distances namespaces syms))))

(defn path-of-source
  "Returns the path in the scan of a source that the compiler names, such as a/b.clj."
  [scan source]
  (when source
    (first (filter #(or (= % source) (str/ends-with? % (str "/" source)))
                   (keys scan)))))
