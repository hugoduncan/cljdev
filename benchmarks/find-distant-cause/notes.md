# Notes on find-distant-cause

**Cause:** the metrics extension counts tools from the extension events `tool_call` and
`tool_result`. Only tool plans sent these events. The tool calls of a session go through
`psi.agent-session.tool-runtime-adapter`, which did not send them.

**Fix in psi:** commit `2335116a4`, whose parent is the source of this task. It sends the
events from `emit-tool-lifecycle!` in the adapter. That commit also makes other changes
that the task does not need.

**Check:** it calls real tools through the prompt loop, through a batch and through a tool
plan, with the real metrics extension. It accepts a fix at any place below those entry
points. It refused a fix without tool errors, one that counted every lifecycle event, and
one for batches only.
