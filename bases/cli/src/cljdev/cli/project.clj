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
  "Returns the canonical paths of the files that differ from the last commit, and of the
   new files. Returns nil when Git cannot say."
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
        parents (take-while some? (iterate #(.getParentFile ^File %)
                                           (.getCanonicalFile (io/file dir))))
        inside  (take-while #(not= root %) parents)]
    (if root
      (concat inside [root])
      parents)))

(defn root
  "Returns the directory in which to start a REPL: the outermost one with a deps.edn."
  [dir]
  (last (filter #(.exists (io/file % "deps.edn")) (directories dir))))

(defn- describe
  "Returns what the REPL process says about itself."
  [connection]
  (some-> (nrepl/request connection 5000
                         {"op"   "eval"
                          "code" (pr-str '{:dir     (System/getProperty "user.dir")
                                           :started (.getStartTime
                                                     (java.lang.management.ManagementFactory/getRuntimeMXBean))
                                           :ours?   (some? (System/getProperty "cljdev.repl"))})})
          :value
          edn/read-string))

(defn- connect-in
  "Returns a connection to the REPL whose port file is in dir, with its :dir, its
   :started time, and :ours? when cljdev started it. Returns nil when there is none, or when the port now belongs to the
   REPL of another project."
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
  [root]
  (let [defined (:aliases (edn/read-string {:default tagged-literal}
                                           (slurp (io/file root "deps.edn"))))]
    (filter #(contains? defined %) [:dev :test])))

(defn- repl-command
  [root]
  ;; The main options of the last alias win, so a :test alias with its own cannot
  ;; replace those that start nREPL.
  ["clojure" "-Sdeps"
   (pr-str {:aliases {:cljdev/nrepl
                      {:extra-deps {'nrepl/nrepl {:mvn/version nrepl-version}}
                       :jvm-opts   ["-Dcljdev.repl=true"]
                       :main-opts  ["-m" "nrepl.cmdline"]}}})
   (str "-M" (str/join (concat (aliases root) [:cljdev/nrepl])))])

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
  "Starts a REPL in root and waits for it, until deadline-ms. Returns a map with either
   the :connection or the :log of a REPL that did not answer."
  [root deadline-ms]
  (let [log (File/createTempFile "cljdev-repl" ".log")]
    ;; The port file of a REPL that has stopped would look like an answer.
    (.delete (io/file root ".nrepl-port"))
    (start-detached root log (repl-command root))
    (loop []
      (if-let [connection (connect-in root)]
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

(defn- test-file?
  [path]
  (some? (re-find #"_test\.cljc?$" path)))

(defn tests-outside
  "Returns the canonical paths of the test files of the project that are not in dirs."
  [root dirs]
  (let [prefixes (map #(str (.getCanonicalPath (io/file root %)) File/separator) dirs)
        files    (git root "ls-files" "--cached" "--others" "--exclude-standard" "-z")]
    (into []
          (comp (filter test-file?)
                (map #(.getCanonicalPath (io/file root %)))
                (remove (fn [path] (some #(str/starts-with? path %) prefixes))))
          (str/split (or files "") #"\u0000"))))
