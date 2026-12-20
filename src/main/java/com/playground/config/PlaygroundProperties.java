package com.playground.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Settings under the {@code playground.*} prefix in application.properties.
 *
 * @param engine                which execution engine runs user code: {@code judge0} (default) or {@code local}
 * @param compileTimeoutSeconds local engine: max time allowed for the compile step
 * @param runTimeoutSeconds     local engine: max wall-clock time allowed for the program to run
 * @param maxOutputBytes        stdout/stderr are truncated beyond this size
 * @param maxConcurrentRuns     local engine: executions allowed in parallel; extra requests are rejected
 * @param maxCodeLength         maximum source code length in characters
 * @param maxStdinLength        maximum stdin length in characters
 * @param commands              local engine: overrides for tool executables, e.g. {@code python: python3}
 * @param adminSignupKey        secret required to register an admin account; admin signup is disabled if blank
 * @param judge0                Judge0 engine settings
 */
@ConfigurationProperties(prefix = "playground")
public record PlaygroundProperties(
        String engine,
        int compileTimeoutSeconds,
        int runTimeoutSeconds,
        int maxOutputBytes,
        int maxConcurrentRuns,
        int maxCodeLength,
        int maxStdinLength,
        Map<String, String> commands,
        String adminSignupKey,
        Judge0 judge0) {

    public PlaygroundProperties {
        if (engine == null || engine.isBlank()) engine = "judge0";
        if (compileTimeoutSeconds <= 0) compileTimeoutSeconds = 20;
        if (runTimeoutSeconds <= 0) runTimeoutSeconds = 10;
        if (maxOutputBytes <= 0) maxOutputBytes = 64 * 1024;
        if (maxConcurrentRuns <= 0) maxConcurrentRuns = 4;
        if (maxCodeLength <= 0) maxCodeLength = 100_000;
        if (maxStdinLength <= 0) maxStdinLength = 1_000_000;
        if (commands == null) commands = Map.of();
        if (judge0 == null) judge0 = new Judge0(null, null, null, 0, 0, 0, 0, 0, 0, 0, null);
    }

    public String command(String key, String fallback) {
        return commands.getOrDefault(key, fallback);
    }

    /**
     * Settings under {@code playground.judge0.*}. Limits must not exceed the MAX_* values in the
     * Judge0 server's judge0.conf, or Judge0 rejects the submission.
     *
     * @param url                   base URL of the Judge0 API, e.g. {@code http://judge0.internal:2358}
     * @param authHeader            header carrying the token (Judge0 AUTHN_HEADER, default {@code X-Auth-Token})
     * @param authToken             value of Judge0 AUTHN_TOKEN; no header is sent if blank
     * @param cpuTimeLimit          CPU seconds per run (Judge0 max 15 by default)
     * @param wallTimeLimit         wall-clock seconds per run (Judge0 max 20 by default)
     * @param memoryLimitKb         memory per run in KB (Judge0 max 256000 by default)
     * @param maxBatchSize          submissions per batch request (Judge0 MAX_SUBMISSION_BATCH_SIZE, default 20)
     * @param resultTimeoutSeconds  how long to wait for Judge0 to finish a request, queue time included
     * @param maxInFlight           requests this server sends to Judge0 at once; extra requests get HTTP 429
     * @param connectTimeoutSeconds TCP connect timeout for calls to Judge0
     * @param languageIds           optional Judge0 language id overrides, e.g. {@code java: 62}
     */
    public record Judge0(
            String url,
            String authHeader,
            String authToken,
            double cpuTimeLimit,
            double wallTimeLimit,
            int memoryLimitKb,
            int maxBatchSize,
            int resultTimeoutSeconds,
            int maxInFlight,
            int connectTimeoutSeconds,
            Map<String, Integer> languageIds) {

        public Judge0 {
            if (url == null || url.isBlank()) url = "http://localhost:2358";
            url = url.replaceAll("/+$", "");
            if (authHeader == null || authHeader.isBlank()) authHeader = "X-Auth-Token";
            if (cpuTimeLimit <= 0) cpuTimeLimit = 5;
            if (wallTimeLimit <= 0) wallTimeLimit = 10;
            if (memoryLimitKb <= 0) memoryLimitKb = 256_000;
            if (maxBatchSize <= 0) maxBatchSize = 20;
            if (resultTimeoutSeconds <= 0) resultTimeoutSeconds = 120;
            if (maxInFlight <= 0) maxInFlight = 200;
            if (connectTimeoutSeconds <= 0) connectTimeoutSeconds = 5;
            if (languageIds == null) languageIds = Map.of();
        }
    }
}
