The source of psi, a coding agent, is in `/private/tmp/bench/psi`. Work only in that directory. Do not read other copies of psi on this computer.

The metrics extension of psi writes usage counters to `.psi/metrics.edn`. The token and provider counters are correct. However, `:tools` is always `{}`, although the agent calls tools in its sessions.

Find the cause and fix it, so that `:tools` counts each tool call once and each tool error once. Add a regression test that fails without the fix.

The task is complete when the cause is fixed, and the tests of the components that you changed pass. Do not commit.
