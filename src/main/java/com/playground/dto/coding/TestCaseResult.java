package com.playground.dto.coding;

/**
 * Per-test outcome. Input/expected/actual/stderr are only filled for sample tests so hidden tests stay hidden.
 *
 * @param status PASSED, a failure verdict name, or SKIPPED (not run after a time-out)
 */
public record TestCaseResult(int index, boolean sample, String status, long timeMs,
                             String input, String expected, String actual, String stderr) {
}
