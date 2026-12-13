package com.playground.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Settings under the {@code playground.*} prefix in application.properties.
 *
 * @param compileTimeoutSeconds max time allowed for the compile step
 * @param runTimeoutSeconds     max wall-clock time allowed for the program to run
 * @param maxOutputBytes        stdout/stderr are truncated beyond this size
 * @param maxConcurrentRuns     executions allowed in parallel; extra requests are rejected
 * @param maxCodeLength         maximum source code length in characters
 * @param commands              overrides for tool executables, e.g. {@code python: python3}
 * @param adminSignupKey        secret required to register an admin account; admin signup is disabled if blank
 */
@ConfigurationProperties(prefix = "playground")
public record PlaygroundProperties(
        int compileTimeoutSeconds,
        int runTimeoutSeconds,
        int maxOutputBytes,
        int maxConcurrentRuns,
        int maxCodeLength,
        Map<String, String> commands,
        String adminSignupKey) {

    public PlaygroundProperties {
        if (compileTimeoutSeconds <= 0) compileTimeoutSeconds = 20;
        if (runTimeoutSeconds <= 0) runTimeoutSeconds = 10;
        if (maxOutputBytes <= 0) maxOutputBytes = 64 * 1024;
        if (maxConcurrentRuns <= 0) maxConcurrentRuns = 4;
        if (maxCodeLength <= 0) maxCodeLength = 100_000;
        if (commands == null) commands = Map.of();
    }

    public String command(String key, String fallback) {
        return commands.getOrDefault(key, fallback);
    }
}
