(ns cljdev.cli.repl
  "One private nREPL per project. Only lifecycle transitions hold the project lock."
  (:require [cljdev.cli.deadline :as time]
            [cljdev.nrepl-client.interface :as nrepl]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str])
  (:import (java.lang ProcessHandle)
           (java.nio.channels FileChannel)
           (java.nio.file Files OpenOption StandardOpenOption)
           (java.nio.file.attribute FileAttribute PosixFilePermissions)
           (java.util UUID)))

(def ^:private nrepl-version "1.8.0")

(defn- paths
  [dir]
  (let [id (UUID/nameUUIDFromBytes (.getBytes (str dir) "UTF-8"))
        base (io/file (System/getProperty "user.home") ".cache" "cljdev" (str id))]
    {:dir dir :lock (io/file base "lock") :log (io/file base "repl.log")
     :record (io/file base "process.edn") :port (io/file base "port")}))

(defn- with-lock
  [{:keys [lock]} deadline f]
  (let [monitor (.intern (str lock))
        mode (PosixFilePermissions/asFileAttribute (PosixFilePermissions/fromString "rwx------"))]
    (Files/createDirectories (.toPath (.getParentFile lock)) (into-array FileAttribute [mode]))
    ;; JVM file locks exclude other processes, not threads in the same JVM.
    (locking monitor
      (with-open [channel (FileChannel/open (.toPath lock)
                                            (into-array OpenOption [StandardOpenOption/CREATE
                                                                    StandardOpenOption/WRITE]))]
        (loop []
          (if-let [guard (.tryLock channel)]
            (with-open [_guard guard] (f))
            (do (Thread/sleep (time/remaining deadline 25))
                (recur))))))))

(defn- bootstrap
  [bb?]
  ;; The server APIs do not publish .nrepl-port. Keep the watchdog in the
  ;; server process so it also runs when a client disconnects or crashes.
  (let [server (if bb?
                 '(babashka.nrepl.server/start-server! {:host "127.0.0.1" :port 0})
                 '(nrepl.server/start-server :bind "127.0.0.1" :port 0))
        serve '(fn [server]
                 (let [file (clojure.java.io/file (System/getenv "CLJDEV_PORT"))
                       dir (clojure.java.io/file (System/getProperty "user.dir"))]
                   (spit file (str (:port server) \newline))
                   (loop []
                     (Thread/sleep 60000)
                     (when (and (.isDirectory dir)
                                (or (< (- (System/currentTimeMillis) (.lastModified file)) 3600000)
                                    (when-let [busy? (resolve 'cljdev.injected.cljdev.checker.interface/busy?)]
                                      (busy?))))
                       (recur)))
                   (System/exit 0)))]
    (str (pr-str (list 'require (list 'quote (symbol (namespace (first server))))))
         " " (pr-str (list serve server)))))

(defn- command
  [{:keys [runtime aliases]} token]
  (let [flag (str "-Dcljdev.repl=" token)]
    (if (= :bb runtime)
      ["bb" flag "-e" (bootstrap true)]
      ;; The last alias overrides :main-opts from :test.
      ["clojure" (str "-J" flag) "-Sdeps"
       (pr-str {:aliases {:cljdev/nrepl
                          {:extra-deps {'nrepl/nrepl {:mvn/version nrepl-version}}
                           :main-opts ["-e" (bootstrap false)]}}})
       (str "-M" (str/join (conj aliases :cljdev/nrepl)))])))

(defn- launch!
  [{:keys [dir port log record]} settings]
  (io/delete-file port true)
  (let [token (str (random-uuid))
        builder (doto (ProcessBuilder. ^java.util.List (into ["nohup"] (command settings token)))
                  (.directory dir)
                  (.redirectInput (io/file "/dev/null"))
                  (.redirectErrorStream true)
                  (.redirectOutput log))
        _ (.put (.environment builder) "CLJDEV_PORT" (str port))
        process (.start builder)]
    (try
      (let [state {:pid (.pid process) :token token :settings settings}]
        (let [temp (io/file (.getParentFile record) "process.tmp")]
          (spit temp (pr-str state))
          (when-not (.renameTo temp record)
            (throw (ex-info "Could not save cljdev process record." {}))))
        (assoc state :handle (.toHandle process)))
      (catch Exception e
        (.destroyForcibly process)
        (throw e)))))

(defn- current
  [{:keys [record]}]
  (when (.isFile record)
    (let [{:keys [pid token] :as state} (edn/read-string (slurp record))
          handle (some-> (ProcessHandle/of pid) (.orElse nil))]
      ;; A reused PID must not give us ownership of an unrelated process.
      (when (and handle (.isAlive handle) (string? token))
        (let [flag (str "-Dcljdev.repl=" token)
              args (some-> handle .info .arguments (.orElse nil))]
          (when-not args
            (throw (ex-info (str "Cannot verify ownership of PID " pid ".") {})))
          (when (some #{flag (str "-J" flag)} args)
            (assoc state :handle handle)))))))

(defn- wait-for
  [ready? deadline]
  (loop []
    (let [left (- deadline (time/now))]
      (cond
        (ready?) true
        (not (pos? left)) false
        :else (do (Thread/sleep (min 25 left)) (recur))))))

(defn- stop!
  [{:keys [record port]} {:keys [handle]} deadline]
  (when handle
    (.destroy handle)
    (when-not (wait-for #(not (.isAlive handle)) (min deadline (+ (time/now) 2000)))
      ;; A command timeout is not evidence that graceful shutdown failed.
      (time/remaining deadline)
      (.destroyForcibly handle)
      (when-not (wait-for #(not (.isAlive handle)) (min deadline (+ (time/now) 2000)))
        (time/remaining deadline)
        (throw (ex-info "Could not stop the cljdev REPL." {})))))
  (io/delete-file record true)
  (io/delete-file port true))

(defn- port-number
  [port]
  (when (.isFile port)
    (let [s (slurp port)]
      (when (str/ends-with? s "\n") (parse-long (str/trim s))))))

(defn- connect
  [{:keys [dir port]} {:keys [token settings]} deadline]
  (let [conn (nrepl/connect (port-number port) (time/remaining deadline 2000))]
    (try
      (let [result (nrepl/request conn (time/remaining deadline 2000)
                                  {"op" "eval" "code" "(System/getProperty \"cljdev.repl\")"})]
        (when-not (= (pr-str token) (:value result))
          (throw (ex-info "Not the expected cljdev REPL. Run cljdev restart." {})))
        (assoc conn :dir dir :bb? (= :bb (:runtime settings))))
      (catch Exception e
        (nrepl/close conn)
        (throw e)))))

(defn- status
  [{:keys [port log]} {:keys [pid settings]}]
  (if pid
    (str (if (port-number port) "RUNNING " "STARTING ") (name (:runtime settings))
         " PID " pid "  log: " log)
    "STOPPED"))

(defn- transition
  [action previous settings stuck-token]
  (cond
    (= :status action) :status
    (= :stop action) :stop
    (and stuck-token (not= stuck-token (:token previous))) :reject
    (not previous) :launch
    (or (= :restart action) stuck-token (not= settings (:settings previous))) :restart
    :else :reuse))

(defn- transition!
  [loc action settings stuck-token deadline]
  (time/remaining deadline)
  (let [previous (current loc)]
    (case (transition action previous settings stuck-token)
      :status {:text (status loc previous)}
      :stop (do (stop! loc previous deadline) {:text "STOPPED"})
      :reject (throw (ex-info "The cljdev REPL changed during this check. Retry." {}))
      :launch {:state (launch! loc settings) :note "Started a cljdev REPL.\n"}
      :restart (do (stop! loc previous deadline)
                   (time/remaining deadline)
                   {:state (launch! loc settings) :note "Restarted the cljdev REPL.\n"})
      :reuse {:state previous})))

(defn- await-start!
  [{:keys [port log] :as loc} {:keys [handle token] :as state} deadline]
  ;; Do not hold the lock while the CLI downloads dependencies. A second
  ;; command can report STARTING or stop the launch before the deadline.
  (when-not (wait-for #(or (not (.isAlive handle)) (port-number port)) deadline)
    (throw (ex-info (str "REPL still starting. Retry or run cljdev stop. Log: " log) {:timeout? true})))
  (with-lock loc deadline
    (fn []
      (when-not (= token (:token (current loc)))
        (throw (ex-info (str "REPL stopped or failed to start. Log: " log) {})))
      (.setLastModified port (System/currentTimeMillis))
      (connect loc state deadline))))

(defn manage
  "Runs a lifecycle command. For :check, the caller must close :connection.
   A stuck check may replace only the process that ran it."
  [dir action settings deadline stuck-token]
  (let [loc (paths dir)
        {:keys [state note] :as result} (with-lock loc deadline #(transition! loc action settings stuck-token deadline))]
    (if state
      (let [connection (await-start! loc state deadline)]
        (if (= :check action)
          {:connection connection :token (:token state) :note note}
          (do (nrepl/close connection)
              {:text (status loc state)})))
      result)))
