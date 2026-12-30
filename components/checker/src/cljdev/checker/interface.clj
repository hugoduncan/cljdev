(ns cljdev.checker.interface
  "Inner loop checks of the project whose process this code runs in."
  (:require [cljdev.checker.core :as core]
            [cljdev.checker.reload :as reload]))

(def ^:private state
  "What this process knows from earlier checks."
  (atom {}))

(defn check!
  "Reloads changes and runs selected tests, or all tests with :all? true.
   See cljdev.checker.core/check! for the options. The default of :dirs is the
   directories on the classpath."
  [options]
  (core/check! state (merge {:dirs (reload/classpath-dirs)} options)))

(defn busy?
  "Returns true while a check is still running, even after the client timed out."
  []
  (boolean (some-> @state :running :outcome realized? not)))
