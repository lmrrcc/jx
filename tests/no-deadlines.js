// Checks carry no deadlines. A check waits for the event that proves its claim
// (a rendered node, a logged verdict, an exited process) for as long as that takes,
// so a loaded machine changes how long a run lasts and never whether it passes.
// Time that the code under test decides is driven by a controlled clock, not by
// waiting. A run that truly never ends is stopped by the one stall limit in
// tools/Verify.java, which watches for progress instead of timing each check.
export const noDeadline = Object.freeze({timeout: 0, expect: Object.freeze({timeout: 0})});

// Playwright reads 0 here as its 60 s default, so a server start uses the longest
// delay a Node timer accepts (about 24 days).
export const serverStart = 2_147_483_647;
