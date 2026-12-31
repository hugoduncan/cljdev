(ns cljdev.cli.support
  (:require [cljdev.cli.main :as main]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.test :refer [is]])
  (:import (java.nio.file Files)
           (java.nio.file.attribute FileAttribute)))

(defn with-files
  "Write the supplied files in a temporary directory and remove it after f."
  [files f]
  ;; Exercise project paths that contain a namespace relocated by the CLI.
  (let [dir (.toFile (Files/createTempDirectory "cljdev.graph.project-" (into-array FileAttribute [])))]
    (try
      (doseq [[path content] files
              :let [file (io/file dir path)]]
        (io/make-parents file)
        (spit file content))
      (f dir)
      (finally
        (run! io/delete-file (reverse (file-seq dir)))))))

(defn git!
  "Run Git in the fixture repository. Stop setup if the command fails."
  [dir & args]
  (let [{:keys [exit err]} (apply shell/sh "git" (concat args [:dir dir]))]
    (when-not (zero? exit)
      (throw (ex-info err {:args args})))))

(defn command
  "Run a CLI command that must succeed and return its text."
  [dir action]
  (let [{:keys [exit text]} (main/run dir [action])]
    (is (zero? exit) text)
    text))

(defn with-managed-repl
  "Stop the project's private REPL even if a check unexpectedly started it."
  [dir f]
  (try
    (f dir)
    (finally
      (command dir "stop"))))
