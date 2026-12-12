package com.playground.dto.execution;

import java.util.List;

/**
 * Result of compiling once and running against several inputs.
 *
 * @param runs one entry per input; entries after a time-out are null (skipped)
 */
public record BatchResult(boolean compiled, String compileOutput, long compileTimeMs, List<ExecutionResult> runs) {
}
