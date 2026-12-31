(ns cljdev.cli.deadline
  "One monotonic deadline for a command. Only durations cross the REPL boundary.")

(defn now
  "Returns local monotonic time in milliseconds."
  []
  (quot (System/nanoTime) 1000000))

(defn budget
  "Caps a wait at the remaining time. Zero would disable a socket timeout."
  [deadline current cap]
  (let [remaining (- deadline current)]
    (when-not (pos? remaining)
      (throw (ex-info "Time limit reached before the check started." {:timeout? true})))
    (min remaining cap)))

(defn remaining
  "Returns the positive wait available immediately before an operation."
  ([deadline] (remaining deadline Integer/MAX_VALUE))
  ([deadline cap] (budget deadline (now) cap)))
