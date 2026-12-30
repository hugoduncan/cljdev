(ns cljdev.cli.help
  "Command and topic help. No project required.")

(def overview
  "General help and starting points for a new user."
  "cljdev - Fast test feedback for Clojure and Babashka.
Usage: cljdev COMMAND [OPTIONS]

Development:
  check      Reload changes and run the nearest tests.
  test       Reload changes and run all tests on the REPL classpath.
  test-gaps  List public functions without a direct test in a namespace.
  config     Show the settings for this project without starting a REPL.

Private REPL:
  start      Start or reuse the project's private cljdev REPL.
  status     Show the REPL state.
  stop       Stop the REPL.
  restart    Start a fresh REPL.

Help topics:
  help workflow   Check an edit, interpret results and verify before commit.
  help config     Set the runtime and discovery exclusions in cljdev.edn.

Save an edit, then run cljdev check.
Use cljdev COMMAND --help or cljdev help COMMAND for details.")

(defn- test-help
  [command description success]
  (str "Usage: cljdev " command " [--timeout SECONDS]\n\n"
       description "\n\n"
       "  --timeout SECONDS   Time limit in positive whole seconds (default: 20).
                      Use a shorter limit than the tool that runs cljdev.

Exit codes:
  0  " success "
  1  A file was unreadable, a load or test failed, or time ran out.
  2  No tests ran.
  3  The command could not run.

See cljdev help workflow for next steps and cljdev help config for setup."))

(def topics
  "Help text by command or topic name."
  {"workflow"
   "Development workflow

Save a source or test file. Run cljdev check from the project root.
The first check uses Git HEAD. Later checks compare files with the last scan
and retry failed tests. cljdev starts its own REPL when necessary.

  PASSED            Selected tests passed. Check for unreached changes.
  FAILED            Fix the failure, save and run cljdev check again.
  NOTHING CHANGED   Exit 0 does not verify an edit. Run a focused test.
  NO TESTS REACHED  Run a focused test or add one for the change.
  NO TESTS FOUND    Check the test classpath. See cljdev help config.
  TIMED OUT         Repeat the same command to wait for the result.

Run cljdev test for all tests on the REPL classpath, even without an edit.
Before committing, run the project's full suite in a fresh process. Selection
can miss dynamic calls and the REPL can retain state."

   "config"
   "Usage: cljdev config

Show the settings for the next run without starting or changing a REPL.
Use cljdev status to inspect a running REPL.

Optional file: cljdev.edn in the project root. Example:
  {:runtime :bb
   :exclude-paths [\"corpus\" \"fixtures\"]}

Both keys are optional. No other keys are supported.
  :runtime        :jvm requires deps.edn; :bb requires bb.edn.
                  Default: :jvm when both exist or only deps.edn exists,
                  :bb when only bb.edn exists.
  :exclude-paths  Vector of project-relative directories, not patterns.
                  Default: []. Only affects test-gaps and warnings about
                  tests outside the classpath. It does not skip tests
                  in check or test.

Project root: cljdev looks up to the Git root for the outermost deps.edn,
then for the outermost bb.edn if there is no deps.edn.

Test classpath:
  JVM        Both :dev and :test aliases are used when present in deps.edn.
             Example: {:aliases {:test {:extra-paths [\"test\"]}}}
  Babashka   Example bb.edn: {:paths [\"src\" \"test\"]}

start, check and test restart the REPL when the runtime or startup settings
change. Discovery exclusions do not require a restart.

Exit codes: 0 for a report, 3 if settings cannot be read or are invalid."

   "check"
   (test-help "check"
              "Reload changes in the private cljdev REPL. Start it if necessary.
Use clj-kondo to find the nearest tests for each changed var. If analysis
is unavailable or inconclusive, run tests in the affected namespaces."
              "Tests passed or nothing changed.")

   "test"
   (test-help "test"
              "Reload changes and run all clojure.test tests on the private cljdev REPL's
classpath, even if nothing changed. Start the REPL if necessary."
              "Tests passed.")

   "test-gaps"
   "Usage: cljdev test-gaps NAMESPACE

List public functions without a direct test in NAMESPACE (for example, app.core).
A call through one helper in the test namespace counts as a direct test.
Requires clj-kondo. Does not start a REPL or run tests.

Exit codes:
  0  Scan completed, even if there are gaps.
  3  The scan could not run.

See cljdev help config to exclude directories from the scan."

   "start"
   "Usage: cljdev start

Start the project's private cljdev REPL. Reuse a running REPL unless its
startup settings changed. See cljdev help config for setup."

   "status"
   "Usage: cljdev status

Show whether the private cljdev REPL is stopped, starting or running.
Show the runtime, PID and log path if available. Never start a REPL."

   "stop"
   "Usage: cljdev stop

Stop the project's private cljdev REPL if it is running.
Leave the developer's REPL alone."

   "restart"
   "Usage: cljdev restart

Discard any existing private cljdev REPL and start a fresh one for this project."})
