(ns cljdev.checker.interface
  "Inner loop checks of the project whose process this code runs in."
  (:require [cljdev.checker.core :as core]
            [cljdev.checker.reload :as reload]))

(def ^:private state
  "What this process knows from earlier checks."
  (atom {}))

(defn check!
  "Reloads the code that changed and runs the tests that it affects. Returns the result.
   See cljdev.checker.core/check! for the options. The default of :dirs is the
   directories on the classpath."
  [options]
  (core/check! state (merge {:dirs (reload/classpath-dirs)} options)))
