(ns cljdev.cli.project
  "Finds the project, its settings and the files that changed since the last commit."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [rewrite-clj.node :as node]
            [rewrite-clj.parser :as parser])
  (:import (java.io File)
           (java.security MessageDigest)
           (java.util Base64)))

(defn- git
  "Returns the output of a git command in dir, or nil when it fails."
  [dir & args]
  (let [{:keys [exit out]} (apply shell/sh "git" (concat args [:dir (str dir)]))]
    (when (zero? exit)
      out)))

(defn- git-root
  [dir]
  (some-> (git dir "rev-parse" "--show-toplevel") str/trim io/file .getCanonicalFile))

(defn git-changed
  "Returns canonical paths of changed and new files since the last commit.
   Returns nil when Git cannot say."
  [dir]
  (when-let [root (git-root dir)]
    (let [changed (git root "diff" "--no-renames" "--name-only" "-z" "HEAD")
          added   (git root "ls-files" "--others" "--exclude-standard" "-z")]
      (when (and changed added)
        (into #{}
              (comp (remove str/blank?)
                    (map #(.getCanonicalPath (io/file root %))))
              (str/split (str changed added) #"\u0000"))))))

(defn- directories
  "Returns dir and its parents, up to the root of the Git repository."
  [dir]
  (let [root    (git-root dir)
        path-up (take-while some? (iterate #(.getParentFile ^File %)
                                           (.getCanonicalFile (io/file dir))))
        inside  (take-while #(not= root %) path-up)]
    (if root
      (concat inside [root])
      path-up)))

(defn root
  "Returns the directory in which to start a REPL: prefer the outermost deps.edn, then bb.edn."
  [dir]
  (let [from-root (reverse (directories dir))]
    (some (fn [config] (some #(when (.isFile (io/file % config)) %) from-root))
          ["deps.edn" "bb.edn"])))

(defn- relative-directory?
  [path]
  (and (string? path) (not (str/blank? path))
       (not (.isAbsolute (io/file path)))
       (not-any? #{".."} (str/split path #"/"))
       (not (str/blank? (str (.normalize (.toPath (io/file path))))))))

(defn- config-error
  [message]
  (ex-info message {:help "config"}))

(defn- read-config
  [file read-file]
  (try
    (read-file file)
    (catch Exception e
      ;; A parser exception can contain credentials from the manifest.
      (throw (ex-info (str "Cannot read " file ". Check the file and its syntax.")
                      {:help "config"} e)))))

(defn- settings
  [dir]
  (let [file (io/file dir "cljdev.edn")
        config (if (.isFile file) (read-config file #(edn/read-string (slurp %))) {})]
    (when-not (and (map? config) (every? #{:runtime :exclude-paths} (keys config)))
      (throw (config-error "Expected a cljdev.edn map with only :runtime and :exclude-paths.")))
    (when-not (#{:bb :jvm} (get config :runtime :jvm))
      (throw (config-error "Expected :runtime :bb or :jvm in cljdev.edn.")))
    (let [paths (get config :exclude-paths [])]
      (when-not (and (vector? paths) (every? relative-directory? paths))
        (throw (config-error "Expected project-relative directories in cljdev.edn :exclude-paths."))))
    config))

(defn- runtime
  [dir config]
  (or (:runtime config)
      (if (and (.isFile (io/file dir "bb.edn"))
               (not (.isFile (io/file dir "deps.edn")))) :bb :jvm)))

(defn- bb-classpath
  [file]
  ;; Task bodies can contain arbitrary Clojure reader forms, not just EDN.
  ;; Read only the data that configures the standalone Babashka process.
  (let [forms #(into [] (remove node/printable-only?) (node/children %))
        config (first (forms (parser/parse-file-all (str file))))]
    (when-not (= :map (node/tag config))
      (throw (ex-info "Expected a map in bb.edn." {})))
    (into {} (keep (fn [[k v]]
                     (let [key-name (node/sexpr k)]
                       (when (#{:paths :deps :classpath :deps-root} key-name)
                         [key-name (node/sexpr v)]))))
          (partition 2 (forms config)))))

(defn- fingerprint
  [config]
  ;; Keep credentials and other project data out of the process record.
  (let [data (binding [*print-length* nil *print-level* nil *print-namespace-maps* false]
               (pr-str config))]
    (.encodeToString (Base64/getEncoder)
                     (.digest (MessageDigest/getInstance "SHA-256") (.getBytes data "UTF-8")))))

(defn configuration
  "Resolves settings for the next run. Does not start a REPL or resolve dependencies."
  [dir]
  (let [config (settings dir)
        kind (runtime dir config)
        manifest (if (= :bb kind) "bb.edn" "deps.edn")
        file (io/file dir manifest)
        options (io/file dir "cljdev.edn")]
    (when-not (.isFile file)
      (throw (config-error (str "The " (name kind) " runtime requires " manifest " in " dir))))
    (let [data (if (= :bb kind)
                 (read-config file bb-classpath)
                 (read-config file #(edn/read-string {:default tagged-literal} (slurp %))))]
      (when-not (map? data)
        (throw (config-error (str "Expected a map in " manifest "."))))
      (cond-> {:dir dir :config-file (when (.isFile options) options)
               :manifest manifest :runtime kind :explicit? (contains? config :runtime)
               :exclude-paths (get config :exclude-paths [])
               :classpath (fingerprint data)}
        (= :jvm kind) (assoc :aliases (filterv #(contains? (:aliases data) %) [:dev :test]))))))

(defn startup
  "Returns only the settings that determine whether to replace the private REPL."
  [config]
  (select-keys config [:runtime :classpath :aliases]))

(defn kondo-available?
  "Checks the CLI's PATH without executing clj-kondo."
  []
  (boolean
   (some (fn [dir]
           (let [file (io/file dir "clj-kondo")]
             (and (.isFile file) (.canExecute file))))
         (str/split (or (System/getenv "PATH") "") #":"))))

(defn- classpath-prefix
  [dir path]
  (let [file (io/file path)]
    (str (.getCanonicalPath (if (.isAbsolute file) file (io/file dir path))) File/separator)))

(defn- discovered
  [exclude-paths files]
  (let [excluded (mapv #(str (.normalize (.toPath (io/file %))) "/") exclude-paths)]
    (into [] (remove (fn [path] (some #(str/starts-with? path %) excluded)))
          (str/split files #"\u0000"))))

(defn tests-outside
  "Returns the canonical paths of the test files of the project that are not in dirs."
  [project-dir dirs bb? exclude-paths]
  (let [pattern  (if bb? #"_test\.(?:cljc?|bb)$" #"_test\.cljc?$")
        prefixes (mapv #(classpath-prefix project-dir %) dirs)
        files    (git project-dir "ls-files" "--cached" "--others" "--exclude-standard" "-z")]
    (into []
          (comp (filter #(re-find pattern %))
                (map #(.getCanonicalPath (io/file project-dir %)))
                (remove (fn [path] (some #(str/starts-with? path %) prefixes))))
          (discovered exclude-paths (or files "")))))

(defn source-paths
  "Returns existing tracked and non-ignored untracked Clojure files under the project root."
  [dir]
  (let [base (or (root dir) (git-root dir))
        config (when base (settings base))
        files (when base
                (apply git base "ls-files" "--cached" "--others" "--exclude-standard" "-z" "--"
                       (cond-> ["*.clj" "*.cljc"] (= :bb (runtime base config)) (conj "*.bb"))))]
    (when-not files
      (throw (ex-info "Cannot list Clojure files in this Git project." {:dir dir})))
    (into #{} (comp (remove str/blank?)
                    (map #(io/file base %))
                    (filter #(.isFile ^File %))
                    (map #(.getCanonicalPath ^File %)))
          (discovered (:exclude-paths config) files))))
