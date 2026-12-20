package com.playground.engine.judge0;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** JSON shapes of the Judge0 CE REST API (https://ce.judge0.com). Text fields are base64-encoded. */
public final class Judge0Api {

    private Judge0Api() {
    }

    /** Body item of {@code POST /submissions/batch}. Limits are in seconds and KB. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Submission(
            @JsonProperty("language_id") int languageId,
            @JsonProperty("source_code") String sourceCode,
            @JsonProperty("stdin") String stdin,
            @JsonProperty("cpu_time_limit") Double cpuTimeLimit,
            @JsonProperty("wall_time_limit") Double wallTimeLimit,
            @JsonProperty("memory_limit") Integer memoryLimit) {
    }

    public record BatchRequest(@JsonProperty("submissions") List<Submission> submissions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Status(@JsonProperty("id") int id, @JsonProperty("description") String description) {
    }

    /** One submission as returned by {@code GET /submissions/batch}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Result(
            @JsonProperty("token") String token,
            @JsonProperty("stdout") String stdout,
            @JsonProperty("stderr") String stderr,
            @JsonProperty("compile_output") String compileOutput,
            @JsonProperty("message") String message,
            @JsonProperty("exit_code") Integer exitCode,
            @JsonProperty("status") Status status,
            @JsonProperty("time") String time,
            @JsonProperty("memory") Long memory) {

        /** In Queue (1) and Processing (2) are the only unfinished states. */
        public boolean finished() {
            return status != null && status.id() > 2;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record BatchResults(@JsonProperty("submissions") List<Result> submissions) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Language(@JsonProperty("id") int id, @JsonProperty("name") String name) {
    }

    /** Judge0 status ids. */
    public static final int ACCEPTED = 3;
    public static final int WRONG_ANSWER = 4;
    public static final int TIME_LIMIT_EXCEEDED = 5;
    public static final int COMPILATION_ERROR = 6;
    public static final int RUNTIME_ERROR_FIRST = 7;   // SIGSEGV
    public static final int RUNTIME_ERROR_LAST = 12;   // Other (7-12 are all runtime errors)
}
