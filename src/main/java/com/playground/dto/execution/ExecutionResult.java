package com.playground.dto.execution;

/**
 * Result of a compile + run cycle.
 *
 * @param status         overall outcome
 * @param compileOutput  compiler diagnostics (empty for interpreted languages or clean builds)
 * @param stdout         program standard output
 * @param stderr         program standard error
 * @param exitCode       process exit code, or null if the program never ran
 * @param compileTimeMs  time spent compiling
 * @param runTimeMs      time spent running
 */
public record ExecutionResult(
        Status status,
        String compileOutput,
        String stdout,
        String stderr,
        Integer exitCode,
        long compileTimeMs,
        long runTimeMs) {

    public enum Status {
        SUCCESS,
        COMPILATION_ERROR,
        RUNTIME_ERROR,
        TIMEOUT,
        INTERNAL_ERROR
    }

    public static ExecutionResult compileError(String output, long compileMs) {
        return new ExecutionResult(Status.COMPILATION_ERROR, output, "", "", null, compileMs, 0);
    }

    public static ExecutionResult internalError(String message) {
        return new ExecutionResult(Status.INTERNAL_ERROR, "", "", message, null, 0, 0);
    }
}
