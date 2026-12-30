(ns cljdev.checker.text
  "Text for results, with limits so that one value cannot fill an LLM's context."
  (:require [clojure.main :as main]
            [clojure.string :as str]))

(defn limit
  "Returns s cut to max-length characters, with a note of how much was cut."
  [max-length s]
  (let [excess (- (count s) max-length)]
    (if (pos? excess)
      (str (subs s 0 max-length) "... [" excess " characters cut]")
      s)))

(defn printed
  "Returns the printed form of value, limited in length and depth."
  [value]
  (limit 1000 (binding [*print-length* 50
                        *print-level*  10]
                (pr-str value))))

(defn- causes
  [throwable]
  (take-while some? (iterate ex-cause throwable)))

(defn- describe-one
  [throwable]
  (let [data (ex-data throwable)]
    (str (.getName (class throwable)) ": " (limit 1000 (str (ex-message throwable)))
         (when (seq data)
           (str " " (printed data))))))

(defn describe-throwable
  "Returns the class, message and data of throwable and of its root cause."
  [throwable]
  (let [root (last (causes throwable))]
    (cond-> (describe-one throwable)
      (not (identical? root throwable))
      (str "\ncaused by " (describe-one root)))))

(defn- frame-namespace
  [^StackTraceElement frame]
  (-> (.getClassName frame) (str/split #"\$") first main/demunge symbol))

(defn- describe-frame
  [^StackTraceElement frame]
  (str (main/demunge (.getClassName frame))
       " (" (.getFileName frame) ":" (.getLineNumber frame) ")"))

(defn project-frames
  "Returns descriptions of the frames of stack that are in the project namespaces.
   Returns the first frames when none are."
  [project-namespace? stack]
  (let [describe (comp (map describe-frame) (distinct) (take 8))
        in-project (filter (comp project-namespace? frame-namespace))
        frames (into [] (comp in-project describe) stack)]
    (if (seq frames)
      frames
      (into [] (comp (take 5) describe) stack))))

(defn line-in-namespace
  "Returns the line at which the code of the namespace sym led to throwable, or nil."
  [sym throwable]
  (some (fn [^StackTraceElement frame]
          (when (= sym (frame-namespace frame))
            (.getLineNumber frame)))
        (.getStackTrace ^Throwable throwable)))

(defn throwable-frames
  "Returns the project frames of the root cause of throwable."
  [project-namespace? throwable]
  (project-frames project-namespace?
                  (.getStackTrace ^Throwable (last (causes throwable)))))
