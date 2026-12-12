package com.playground.service;

import com.playground.config.PlaygroundProperties;
import com.playground.dto.execution.BatchResult;
import com.playground.dto.execution.ExecutionRequest;
import com.playground.dto.execution.ExecutionResult;
import com.playground.dto.execution.ExecutionResult.Status;
import com.playground.dto.execution.LanguageInfo;
import com.playground.exception.TooBusyException;
import com.playground.executor.ProcessExecutor;
import com.playground.executor.ProcessExecutor.ProcessResult;
import com.playground.runner.AbstractProcessRunner;
import com.playground.runner.LanguageRunner;
import com.playground.runner.LanguageRunner.CompileResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.stream.Stream;

/** Compiles and runs user code through the registered {@link LanguageRunner}s. */
@Service
public class CodeExecutionService {

    private static final Logger log = LoggerFactory.getLogger(CodeExecutionService.class);
    private static final List<String> ORDER = List.of("java", "c", "cpp", "python", "javascript");

    private final Map<String, LanguageRunner> runners = new LinkedHashMap<>();
    private final Map<String, Optional<String>> versions = new ConcurrentHashMap<>();
    private final Semaphore slots;
    private final PlaygroundProperties props;
    private final ProcessExecutor executor;

    public CodeExecutionService(List<LanguageRunner> runnerBeans, PlaygroundProperties props, ProcessExecutor executor) {
        this.props = props;
        this.executor = executor;
        this.slots = new Semaphore(props.maxConcurrentRuns());
        runnerBeans.stream()
                .sorted(Comparator.comparingInt(r -> {
                    int i = ORDER.indexOf(r.id());
                    return i < 0 ? Integer.MAX_VALUE : i;
                }))
                .forEach(r -> runners.put(r.id(), r));
        // Probe toolchains once at startup, in parallel.
        runners.values().parallelStream().forEach(r -> {
            Optional<String> v = r.detectVersion();
            versions.put(r.id(), v);
            log.info("Language {} -> {}", r.id(), v.orElse("NOT AVAILABLE"));
        });
    }

    public List<LanguageInfo> languages() {
        return runners.values().stream().map(r -> {
            Optional<String> v = versions.getOrDefault(r.id(), Optional.empty());
            return new LanguageInfo(r.id(), r.displayName(),
                    v.orElse("toolchain not installed"), r.editorMode(), v.isPresent(), r.template());
        }).toList();
    }

    /** Compile and run once (the IDE "Run" button). */
    public ExecutionResult execute(ExecutionRequest req) {
        BatchResult batch = runAll(req.language(), req.code(), List.of(req.stdin() == null ? "" : req.stdin()));
        if (!batch.compiled()) {
            return ExecutionResult.compileError(batch.compileOutput(), batch.compileTimeMs());
        }
        ExecutionResult r = batch.runs().getFirst();
        return new ExecutionResult(r.status(), batch.compileOutput(), r.stdout(), r.stderr(),
                r.exitCode(), batch.compileTimeMs(), r.runTimeMs());
    }

    /** Compiles once, then runs the program once per input. Stops after the first timeout. */
    public BatchResult runAll(String language, String code, List<String> inputs) {
        LanguageRunner runner = requireRunner(language, code);
        if (!slots.tryAcquire()) {
            throw new TooBusyException("Server is busy running other programs, please retry in a moment");
        }
        Path workDir = null;
        try {
            workDir = Files.createTempDirectory("playground-");
            CompileResult compile = runner.compile(code, workDir);
            if (!compile.success()) {
                return new BatchResult(false, compile.output(), compile.timeMs(), List.of());
            }
            List<ExecutionResult> runs = new ArrayList<>();
            boolean skip = false;
            for (String input : inputs) {
                if (skip) {
                    runs.add(null);
                    continue;
                }
                ExecutionResult r = runOnce(compile.runCommand(), workDir, input);
                runs.add(r);
                skip = r.status() == Status.TIMEOUT;
            }
            return new BatchResult(true, compile.output(), compile.timeMs(), runs);
        } catch (Exception e) {
            log.error("Execution failed", e);
            List<ExecutionResult> err = new ArrayList<>();
            err.add(ExecutionResult.internalError("Internal error: " + e.getMessage()));
            return new BatchResult(true, "", 0, err);
        } finally {
            slots.release();
            deleteQuietly(workDir);
        }
    }

    private ExecutionResult runOnce(List<String> cmd, Path workDir, String stdin) throws IOException {
        ProcessResult r = executor.run(cmd, workDir, stdin, props.runTimeoutSeconds());
        Status status = r.timedOut() ? Status.TIMEOUT : (r.exitCode() == 0 ? Status.SUCCESS : Status.RUNTIME_ERROR);
        String stderr = AbstractProcessRunner.cleanPaths(r.stderr(), workDir);
        if (r.timedOut()) {
            stderr = (stderr + "\nTime limit exceeded (" + props.runTimeoutSeconds() + "s)").strip();
        }
        return new ExecutionResult(status, "", r.stdout(), stderr,
                r.timedOut() ? null : r.exitCode(), 0, r.elapsedMs());
    }

    private LanguageRunner requireRunner(String language, String code) {
        LanguageRunner runner = runners.get(language);
        if (runner == null) {
            throw new IllegalArgumentException("Unsupported language: " + language);
        }
        if (versions.getOrDefault(runner.id(), Optional.empty()).isEmpty()) {
            throw new IllegalArgumentException(runner.displayName() + " is not installed on the server");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Code is empty");
        }
        if (code.length() > props.maxCodeLength()) {
            throw new IllegalArgumentException("Code exceeds " + props.maxCodeLength() + " characters");
        }
        return runner;
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // e.g. executable still locked on Windows; temp dir is cleaned by the OS eventually
                }
            });
        } catch (IOException ignored) {
        }
    }
}
