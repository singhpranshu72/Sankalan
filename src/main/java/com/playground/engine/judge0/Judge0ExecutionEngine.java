package com.playground.engine.judge0;

import com.playground.config.PlaygroundProperties;
import com.playground.dto.execution.BatchResult;
import com.playground.dto.execution.ExecutionResult;
import com.playground.dto.execution.ExecutionResult.Status;
import com.playground.dto.execution.LanguageInfo;
import com.playground.engine.ExecutionEngine;
import com.playground.engine.judge0.Judge0Api.Language;
import com.playground.engine.judge0.Judge0Api.Result;
import com.playground.engine.judge0.Judge0Api.Submission;
import com.playground.exception.EngineUnavailableException;
import com.playground.exception.TooBusyException;
import com.playground.runner.JavaRunner;
import com.playground.runner.LanguageRunner;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Semaphore;
import java.util.regex.Pattern;

/**
 * Runs user code on a Judge0 server (https://github.com/judge0/judge0). Judge0 queues submissions,
 * runs them in isolated sandboxes with CPU, memory and process limits, and scales by adding workers,
 * so this server only sends code and waits for results.
 *
 * <p>Each input becomes one Judge0 submission. Inputs are sent in batches of
 * {@code max-batch-size} and the results are polled until every submission has finished.
 */
@Component
@ConditionalOnProperty(name = "playground.engine", havingValue = "judge0", matchIfMissing = true)
public class Judge0ExecutionEngine implements ExecutionEngine {

    private static final Logger log = LoggerFactory.getLogger(Judge0ExecutionEngine.class);

    /** How our language ids are found in Judge0's {@code GET /languages} list (newest matching version wins). */
    private static final Map<String, Pattern> LANGUAGE_NAMES = Map.of(
            "java", Pattern.compile("^Java \\(OpenJDK"),
            "c", Pattern.compile("^C \\(GCC"),
            "cpp", Pattern.compile("^C\\+\\+ \\(GCC"),
            "python", Pattern.compile("^Python \\(3\\."),
            "javascript", Pattern.compile("^JavaScript \\(Node"));

    private static final long CATALOG_RETRY_MS = 15_000;
    private static final long CATALOG_REFRESH_MS = 10 * 60_000;

    private final Judge0Client client;
    private final PlaygroundProperties.Judge0 cfg;
    private final int maxOutputChars;
    private final Map<String, LanguageRunner> runners = new LinkedHashMap<>();
    private final Semaphore inFlight;
    private final long initialPollMs;

    private volatile Catalog catalog = Catalog.failed("not contacted yet", 0);

    /** Resolved Judge0 languages, or the reason they couldn't be loaded. */
    private record Catalog(Map<String, Language> languages, String error, long loadedAt) {
        static Catalog failed(String error, long at) {
            return new Catalog(Map.of(), error, at);
        }

        boolean ok() {
            return error == null;
        }
    }

    @Autowired
    public Judge0ExecutionEngine(List<LanguageRunner> runnerBeans, PlaygroundProperties props) {
        this(runnerBeans, props, new Judge0Client(props.judge0()), 200);
    }

    /** For tests: custom client and a short first poll delay. */
    Judge0ExecutionEngine(List<LanguageRunner> runnerBeans, PlaygroundProperties props, Judge0Client client, long initialPollMs) {
        this.client = client;
        this.cfg = props.judge0();
        this.maxOutputChars = props.maxOutputBytes();
        this.inFlight = new Semaphore(cfg.maxInFlight());
        this.initialPollMs = initialPollMs;
        LanguageRunner.ordered(runnerBeans).forEach(r -> runners.put(r.id(), r));
    }

    @Override
    public String name() {
        return "judge0";
    }

    /** Contacts Judge0 once at startup so problems show up in the log straight away. */
    @EventListener(ApplicationReadyEvent.class)
    public void probe() {
        Catalog c = catalog();
        if (c.ok()) {
            c.languages().forEach((id, l) -> log.info("Judge0 language {} -> {} (id {})", id, l.name(), l.id()));
        } else {
            log.warn("Judge0 at {} is not available yet: {}. Code execution will fail until it is reachable.", cfg.url(), c.error());
        }
    }

    @Override
    public List<LanguageInfo> languages() {
        Catalog c = catalog();
        return runners.values().stream().map(r -> {
            Language l = c.languages().get(r.id());
            String version = l != null ? l.name() + " on Judge0"
                    : c.ok() ? "not offered by this Judge0 server" : "Judge0 unavailable: " + c.error();
            return new LanguageInfo(r.id(), r.displayName(), version, r.editorMode(), l != null, r.template());
        }).toList();
    }

    @Override
    public BatchResult runAll(String language, String code, List<String> inputs) {
        Language lang = requireLanguage(language);

        // Judge0 always saves Java source as Main.java, so a public class must be called Main.
        if ("java".equals(language)) {
            Optional<String> cls = JavaRunner.findPublicClass(code);
            if (cls.isPresent() && !"Main".equals(cls.get())) {
                return new BatchResult(false,
                        "The public class must be named Main (found \"" + cls.get() + "\"). Rename it to Main and run again.",
                        0, List.of());
            }
        }

        if (!inFlight.tryAcquire()) {
            throw new TooBusyException("Server is busy, please retry in a moment");
        }
        try {
            String source = encode(code);
            List<String> tokens = new ArrayList<>();
            for (List<String> chunk : chunks(inputs)) {
                List<Submission> subs = chunk.stream().map(in -> new Submission(lang.id(), source,
                        in == null || in.isEmpty() ? null : encode(in),
                        cfg.cpuTimeLimit(), cfg.wallTimeLimit(), cfg.memoryLimitKb())).toList();
                tokens.addAll(client.createBatch(subs));
            }
            return toBatchResult(await(tokens));
        } finally {
            inFlight.release();
        }
    }

    // ---------------------------------------------------------------- polling

    /** Polls Judge0 until every token has finished, backing off from 200 ms to 1 s between polls. */
    private List<Result> await(List<String> tokens) {
        long deadline = System.currentTimeMillis() + cfg.resultTimeoutSeconds() * 1000L;
        Map<String, Result> done = new HashMap<>();
        long sleep = initialPollMs;
        while (true) {
            sleep(sleep);
            List<String> pending = tokens.stream().filter(t -> !done.containsKey(t)).toList();
            for (List<String> chunk : chunks(pending)) {
                for (Result r : client.getBatch(chunk)) {
                    if (r != null && r.token() != null && r.finished()) {
                        done.put(r.token(), r);
                    }
                }
            }
            if (done.size() == tokens.size()) {
                return tokens.stream().map(done::get).toList();
            }
            if (System.currentTimeMillis() > deadline) {
                throw new EngineUnavailableException("The code execution server did not finish within "
                        + cfg.resultTimeoutSeconds() + "s; it may be overloaded. Please retry.");
            }
            sleep = Math.min(1000, sleep * 3 / 2);
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EngineUnavailableException("Interrupted while waiting for Judge0", e);
        }
    }

    private <T> List<List<T>> chunks(List<T> items) {
        List<List<T>> out = new ArrayList<>();
        for (int i = 0; i < items.size(); i += cfg.maxBatchSize()) {
            out.add(items.subList(i, Math.min(items.size(), i + cfg.maxBatchSize())));
        }
        return out;
    }

    // ---------------------------------------------------------------- result mapping

    private BatchResult toBatchResult(List<Result> results) {
        // Every submission compiles the same code, so a compile error shows up on all of them.
        Optional<Result> compileError = results.stream()
                .filter(r -> r.status().id() == Judge0Api.COMPILATION_ERROR).findFirst();
        if (compileError.isPresent()) {
            return new BatchResult(false, decode(compileError.get().compileOutput()).strip(), 0, List.of());
        }
        String warnings = results.isEmpty() ? "" : decode(results.getFirst().compileOutput()).strip();
        List<ExecutionResult> runs = results.stream().map(this::toExecutionResult).toList();
        return new BatchResult(true, warnings, 0, runs);
    }

    ExecutionResult toExecutionResult(Result r) {
        String stdout = truncate(decode(r.stdout()));
        String stderr = truncate(decode(r.stderr()));
        String message = decode(r.message()).strip();
        long timeMs = parseTimeMs(r.time());
        int id = r.status().id();

        if (id == Judge0Api.ACCEPTED || id == Judge0Api.WRONG_ANSWER) {
            return new ExecutionResult(Status.SUCCESS, "", stdout, stderr,
                    r.exitCode() == null ? 0 : r.exitCode(), 0, timeMs);
        }
        if (id == Judge0Api.TIME_LIMIT_EXCEEDED) {
            String note = "Time limit exceeded (" + trim(cfg.cpuTimeLimit()) + "s CPU, " + trim(cfg.wallTimeLimit()) + "s total)";
            return new ExecutionResult(Status.TIMEOUT, "", stdout, (stderr + "\n" + note).strip(), null, 0, timeMs);
        }
        if (id >= Judge0Api.RUNTIME_ERROR_FIRST && id <= Judge0Api.RUNTIME_ERROR_LAST) {
            // e.g. "Runtime Error (SIGSEGV)" + "Exited with signal 11"; only shown when the program printed nothing to stderr.
            String reason = r.status().description() + (message.isEmpty() ? "" : ": " + message);
            String err = stderr.isBlank() ? reason : stderr;
            return new ExecutionResult(Status.RUNTIME_ERROR, "", stdout, err, r.exitCode(), 0, timeMs);
        }
        String reason = "Judge0: " + r.status().description() + (message.isEmpty() ? "" : " - " + message);
        return new ExecutionResult(Status.INTERNAL_ERROR, "", stdout, reason, null, 0, timeMs);
    }

    // ---------------------------------------------------------------- languages

    private Language requireLanguage(String language) {
        LanguageRunner runner = runners.get(language);
        if (runner == null) {
            throw new IllegalArgumentException("Unsupported language: " + language);
        }
        Catalog c = catalog();
        if (!c.ok()) {
            throw new EngineUnavailableException("Code execution is unavailable right now (" + c.error() + ")");
        }
        Language l = c.languages().get(language);
        if (l == null) {
            throw new IllegalArgumentException(runner.displayName() + " is not offered by the code execution server");
        }
        return l;
    }

    /** Cached language list: refreshed every 10 minutes, retried every 15 s while Judge0 is down. */
    private Catalog catalog() {
        Catalog c = catalog;
        long age = System.currentTimeMillis() - c.loadedAt();
        if ((c.ok() && age < CATALOG_REFRESH_MS) || (!c.ok() && age < CATALOG_RETRY_MS)) {
            return c;
        }
        synchronized (this) {
            if (catalog != c) {
                return catalog; // another thread refreshed it meanwhile
            }
            Catalog fresh;
            try {
                fresh = new Catalog(resolve(client.languages()), null, System.currentTimeMillis());
            } catch (RuntimeException e) {
                // Keep serving the last good list if Judge0 only blipped.
                fresh = c.ok() ? new Catalog(c.languages(), null, System.currentTimeMillis())
                        : Catalog.failed(e.getMessage(), System.currentTimeMillis());
            }
            catalog = fresh;
            return fresh;
        }
    }

    /** Maps our language ids to Judge0 languages: explicit {@code language-ids} overrides first, then by name. */
    Map<String, Language> resolve(List<Language> available) {
        Map<String, Language> out = new LinkedHashMap<>();
        for (String id : runners.keySet()) {
            Integer override = cfg.languageIds().get(id);
            Optional<Language> match = override != null
                    ? available.stream().filter(l -> l.id() == override).findFirst()
                    : Optional.ofNullable(LANGUAGE_NAMES.get(id)).flatMap(p -> available.stream()
                            .filter(l -> l.name() != null && p.matcher(l.name()).find())
                            .max(Comparator.comparingInt(Language::id)));
            match.ifPresent(l -> out.put(id, l));
        }
        return out;
    }

    // ---------------------------------------------------------------- helpers

    private static String encode(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    /** Judge0 (Ruby) wraps base64 at 60 columns, which the MIME decoder accepts. */
    private static String decode(String s) {
        if (s == null || s.isEmpty()) return "";
        return new String(Base64.getMimeDecoder().decode(s), StandardCharsets.UTF_8);
    }

    private String truncate(String s) {
        return s.length() <= maxOutputChars ? s : s.substring(0, maxOutputChars) + "\n... [output truncated]";
    }

    private static long parseTimeMs(String seconds) {
        if (seconds == null || seconds.isBlank()) return 0;
        try {
            return Math.round(Double.parseDouble(seconds) * 1000);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String trim(double d) {
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }
}
