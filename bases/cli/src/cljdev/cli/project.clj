(ns cljdev.cli.project
  "Finds the project, its REPL and the files that changed since the last commit."
  (:require [cljdev.nrepl-client.interface :as nrepl]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str])
  (:import (java.io File IOException)))

(def ^:private nrepl-version "1.8.0")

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

(defn- describe
  "Returns what the REPL process says about itself."
  [connection]
  ;; Each runtime must compile only the start-time API it provides.
  (let [form '(let [bb? (some? (System/getProperty "babashka.version"))]
                {:dir     (System/getProperty "user.dir")
                 :bb?     bb?
                 :started (eval (if bb?
                                  '(some-> (java.lang.ProcessHandle/current)
                                           .info .startInstant (.orElse nil) .toEpochMilli)
                                  '(.getStartTime (java.lang.management.ManagementFactory/getRuntimeMXBean))))
                 :ours?   (some? (System/getProperty "cljdev.repl"))})]
    (some-> (nrepl/request connection 5000 {"op" "eval" "code" (pr-str form)})
            :value edn/read-string)))

(defn- connect-in
  "Connects to the REPL whose port file is in dir.
   The connection includes :dir, :started and :ours? (whether cljdev started it).
   Returns nil if there is no REPL or the port belongs to another project."
  [dir]
  (let [port-file (io/file dir ".nrepl-port")]
    (when (.exists port-file)
      (try
        (let [connection (nrepl/connect (parse-long (str/trim (slurp port-file))))
              process    (describe connection)]
          (if (= (.getCanonicalPath (io/file dir)) (some-> (:dir process) io/file .getCanonicalPath))
            (merge connection process)
            (nrepl/close connection)))
        (catch IOException _
          nil)))))

(defn connect
  "Returns a connection to the REPL of the project that contains dir, or nil."
  [dir]
  (some connect-in (directories dir)))

(defn- aliases
  "Returns those of the usual development aliases that the project defines."
  [project-dir]
  (let [defined (:aliases (edn/read-string {:default tagged-literal}
                                           (slurp (io/file project-dir "deps.edn"))))]
    (filterv #(contains? defined %) [:dev :test])))

(defn- clojure-command
  [project-dir]
  ;; The main options of the last alias win, so a :test alias with its own cannot
  ;; replace those that start nREPL.
  ["clojure" "-Sdeps"
   (pr-str {:aliases {:cljdev/nrepl
                      {:extra-deps {'nrepl/nrepl {:mvn/version nrepl-version}}
                       :jvm-opts   ["-Dcljdev.repl=true"]
                       :main-opts  ["-m" "nrepl.cmdline"]}}})
   (str "-M" (str/join (concat (aliases project-dir) [:cljdev/nrepl])))])

(defn- bb-project?
  [dir]
  (and (.isFile (io/file dir "bb.edn"))
       (not (.isFile (io/file dir "deps.edn")))))

(defn- repl-command
  [project-dir]
  (if (bb-project? project-dir)
    ["bb" "-Dcljdev.repl=true" "nrepl-server" "127.0.0.1:0"]
    (clojure-command project-dir)))

(defn- start-detached
  "Starts command in dir, so that it continues to run after this process ends."
  [dir ^File log command]
  (let [script  "nohup \"$@\" > \"$CLJDEV_LOG\" 2>&1 < /dev/null &"
        builder (ProcessBuilder. ^java.util.List
                 (into ["sh" "-c" script "cljdev"] command))]
    (.put (.environment builder) "CLJDEV_LOG" (.getPath log))
    (.directory builder (io/file dir))
    (.waitFor (.start builder))))

(defn start
  "Starts a REPL in project-dir and waits until deadline-ms.
   Returns a map with :connection or, if the REPL did not answer, :log."
  [project-dir deadline-ms]
  (let [log (File/createTempFile "cljdev-repl" ".log")]
    ;; The port file of a REPL that has stopped would look like an answer.
    (.delete (io/file project-dir ".nrepl-port"))
    (start-detached project-dir log (repl-command project-dir))
    (loop []
      (if-let [connection (connect-in project-dir)]
        {:connection connection}
        (if (< (System/currentTimeMillis) deadline-ms)
          (do (Thread/sleep 100)
              (recur))
          {:log (.getPath log)})))))

(defn stop
  "Stops the REPL process of connection."
  [connection]
  (try
    (nrepl/request connection 5000 {"op" "eval" "code" "(.halt (Runtime/getRuntime) 0)"})
    (catch IOException _
      ;; The process ends before it can answer.
      nil)))

(defn- classpath-prefix
  [dir path]
  (let [file (io/file path)]
    (str (.getCanonicalPath (if (.isAbsolute file) file (io/file dir path))) File/separator)))

(defn tests-outside
  "Returns the canonical paths of the test files of the project that are not in dirs."
  [project-dir dirs bb?]
  (let [pattern  (if bb? #"_test\.(?:cljc?|bb)$" #"_test\.cljc?$")
        prefixes (mapv #(classpath-prefix project-dir %) dirs)
        files    (git project-dir "ls-files" "--cached" "--others" "--exclude-standard" "-z")]
    (into []
          (comp (filter #(re-find pattern %))
                (map #(.getCanonicalPath (io/file project-dir %)))
                (remove (fn [path] (some #(str/starts-with? path %) prefixes))))
          (str/split (or files "") #"\u0000"))))

(defn source-paths
  "Returns existing tracked and non-ignored untracked Clojure files under the project root."
  [dir]
  (let [base (or (root dir) (git-root dir))
        files (when base
                (apply git base "ls-files" "--cached" "--others" "--exclude-standard" "-z" "--"
                       (cond-> ["*.clj" "*.cljc"] (bb-project? base) (conj "*.bb"))))]
    (when-not files
      (throw (ex-info "Cannot list Clojure files in this Git project." {:dir dir})))
    (into #{} (comp (remove str/blank?)
                    (map #(io/file base %))
                    (filter #(.isFile ^File %))
                    (map #(.getCanonicalPath ^File %)))
          (str/split files #"\u0000"))))
