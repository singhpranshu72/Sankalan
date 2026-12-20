package com.playground.engine.judge0;

import com.playground.config.PlaygroundProperties;
import com.playground.dto.execution.BatchResult;
import com.playground.dto.execution.ExecutionResult;
import com.playground.dto.execution.ExecutionResult.Status;
import com.playground.dto.execution.LanguageInfo;
import com.playground.exception.EngineUnavailableException;
import com.playground.exception.TooBusyException;
import com.playground.executor.ProcessExecutor;
import com.playground.runner.CRunner;
import com.playground.runner.CppRunner;
import com.playground.runner.JavaRunner;
import com.playground.runner.JavaScriptRunner;
import com.playground.runner.LanguageRunner;
import com.playground.runner.PythonRunner;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Runs the Judge0 engine against a fake Judge0 server that follows the documented API:
 * base64 fields (wrapped like Ruby's encode64), "In Queue" before the result, batch endpoints, auth header.
 * The fake "program" echoes stdin in upper case; markers in the source trigger other outcomes.
 */
class Judge0ExecutionEngineTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String TOKEN = "s3cret";

    private HttpServer server;
    private final Map<String, Map<String, Object>> submissions = new ConcurrentHashMap<>();
    private final Map<String, AtomicInteger> polls = new ConcurrentHashMap<>();
    private final List<Integer> batchSizes = new CopyOnWriteArrayList<>();
    private final List<String> authHeaders = new CopyOnWriteArrayList<>();
    private volatile boolean queueFull;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/languages", ex -> {
            authHeaders.add(ex.getRequestHeaders().getFirst("X-Auth-Token"));
            send(ex, 200, """
                    [{"id":49,"name":"C (GCC 8.3.0)"},{"id":50,"name":"C (GCC 9.2.0)"},
                     {"id":54,"name":"C++ (GCC 9.2.0)"},{"id":62,"name":"Java (OpenJDK 13.0.1)"},
                     {"id":70,"name":"Python (2.7.17)"},{"id":71,"name":"Python (3.8.1)"},
                     {"id":63,"name":"JavaScript (Node.js 12.14.0)"},{"id":46,"name":"Bash (5.0.0)"}]""");
        });
        server.createContext("/submissions/batch", this::batch);
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private Judge0ExecutionEngine engine(int maxBatchSize, String url) {
        PlaygroundProperties.Judge0 j0 = new PlaygroundProperties.Judge0(url, null, TOKEN,
                2, 5, 128_000, maxBatchSize, 10, 50, 2, null);
        PlaygroundProperties props = new PlaygroundProperties("judge0", 0, 0, 0, 0, 0, 0, null, null, j0);
        ProcessExecutor pe = new ProcessExecutor(props);
        List<LanguageRunner> runners = List.of(new PythonRunner(pe, props), new JavaRunner(pe, props),
                new CRunner(pe, props), new CppRunner(pe, props), new JavaScriptRunner(pe, props));
        return new Judge0ExecutionEngine(runners, props, new Judge0Client(j0), 10);
    }

    private Judge0ExecutionEngine engine(int maxBatchSize) {
        return engine(maxBatchSize, "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @Test
    void resolvesNewestMatchingLanguagesInDisplayOrder() {
        List<LanguageInfo> langs = engine(20).languages();
        assertThat(langs).extracting(LanguageInfo::id).containsExactly("java", "c", "cpp", "python", "javascript");
        assertThat(langs).allMatch(LanguageInfo::available);
        assertThat(langs.get(1).version()).isEqualTo("C (GCC 9.2.0) on Judge0");
        assertThat(langs.get(3).version()).isEqualTo("Python (3.8.1) on Judge0");
        assertThat(authHeaders).containsOnly(TOKEN);
    }

    @Test
    void runsEachInputAsOneSubmissionInOrderAcrossBatches() {
        BatchResult r = engine(2).runAll("python", "print(input().upper())", List.of("a", "b", "c", "d", "e"));
        assertThat(r.compiled()).isTrue();
        assertThat(r.runs()).extracting(ExecutionResult::stdout).containsExactly("A\n", "B\n", "C\n", "D\n", "E\n");
        assertThat(r.runs()).allMatch(x -> x.status() == Status.SUCCESS && x.exitCode() == 0 && x.runTimeMs() == 12);
        assertThat(batchSizes).containsExactly(2, 2, 1);
        // Every submission was polled at least twice: once "In Queue", then finished.
        assertThat(polls.values()).allMatch(n -> n.get() >= 2);
        Map<String, Object> sent = submissions.values().iterator().next();
        assertThat(sent).containsEntry("language_id", 71).containsEntry("cpu_time_limit", 2.0)
                .containsEntry("wall_time_limit", 5.0).containsEntry("memory_limit", 128_000);
    }

    @Test
    void decodesLongWrappedBase64Output() {
        String big = "x".repeat(500);
        BatchResult r = engine(20).runAll("c", "int main(){}", List.of(big));
        assertThat(r.runs().getFirst().stdout()).isEqualTo(big.toUpperCase() + "\n");
    }

    @Test
    void compileErrorIsReportedOnce() {
        BatchResult r = engine(20).runAll("cpp", "COMPILE_ERROR", List.of("1", "2"));
        assertThat(r.compiled()).isFalse();
        assertThat(r.compileOutput()).isEqualTo("main.cpp:1:1: error: 'COMPILE_ERROR' does not name a type");
    }

    @Test
    void mapsTimeLimitAndRuntimeErrors() {
        ExecutionResult tle = engine(20).runAll("javascript", "LOOP", List.of("")).runs().getFirst();
        assertThat(tle.status()).isEqualTo(Status.TIMEOUT);
        assertThat(tle.stderr()).isEqualTo("Time limit exceeded (2s CPU, 5s total)");
        assertThat(tle.exitCode()).isNull();

        ExecutionResult crash = engine(20).runAll("c", "CRASH", List.of("")).runs().getFirst();
        assertThat(crash.status()).isEqualTo(Status.RUNTIME_ERROR);
        assertThat(crash.stderr()).isEqualTo("Runtime Error (SIGSEGV): Exited with signal 11");
    }

    @Test
    void javaClassMustBeNamedMain() {
        BatchResult r = engine(20).runAll("java", "public class Solution { public static void main(String[] a) {} }", List.of(""));
        assertThat(r.compiled()).isFalse();
        assertThat(r.compileOutput()).contains("must be named Main").contains("Solution");
        assertThat(submissions).isEmpty();

        assertThat(engine(20).runAll("java", "public class Main { public static void main(String[] a) {} }", List.of("hi"))
                .runs().getFirst().stdout()).isEqualTo("HI\n");
        // No public class: javac accepts any class names in Main.java.
        assertThat(engine(20).runAll("java", "class Node {} class Main { public static void main(String[] a) {} }", List.of("ok"))
                .compiled()).isTrue();
    }

    @Test
    void fullJudge0QueueBecomesTooBusy() {
        Judge0ExecutionEngine engine = engine(20);
        queueFull = true;
        assertThatThrownBy(() -> engine.runAll("python", "print(1)", List.of("")))
                .isInstanceOf(TooBusyException.class);
    }

    @Test
    void unreachableJudge0IsReported() {
        Judge0ExecutionEngine engine = engine(20, "http://127.0.0.1:1");
        assertThat(engine.languages()).noneMatch(LanguageInfo::available);
        assertThat(engine.languages().getFirst().version()).startsWith("Judge0 unavailable:");
        assertThatThrownBy(() -> engine.runAll("python", "print(1)", List.of("")))
                .isInstanceOf(EngineUnavailableException.class)
                .hasMessageContaining("not reachable");
        assertThatThrownBy(() -> engine.runAll("cobol", "x", List.of("")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ------------------------------------------------------------------ fake Judge0

    private void batch(HttpExchange ex) throws IOException {
        authHeaders.add(ex.getRequestHeaders().getFirst("X-Auth-Token"));
        URI uri = ex.getRequestURI();
        if ("POST".equals(ex.getRequestMethod())) {
            if (queueFull) {
                send(ex, 503, "{\"error\":\"queue is full\"}");
                return;
            }
            assertThat(uri.getQuery()).contains("base64_encoded=true");
            JsonNode body = JSON.readTree(ex.getRequestBody().readAllBytes());
            List<Map<String, Object>> out = new ArrayList<>();
            int n = 0;
            for (JsonNode s : body.get("submissions")) {
                String token = UUID.randomUUID().toString();
                @SuppressWarnings("unchecked")
                Map<String, Object> m = JSON.convertValue(s, Map.class);
                submissions.put(token, m);
                polls.put(token, new AtomicInteger());
                out.add(Map.of("token", token));
                n++;
            }
            batchSizes.add(n);
            send(ex, 201, JSON.writeValueAsString(out));
            return;
        }
        String tokens = query(uri.getQuery(), "tokens");
        List<Map<String, Object>> results = new ArrayList<>();
        for (String t : tokens.split(",")) {
            int poll = polls.get(t).incrementAndGet();
            results.add(poll == 1 ? Map.of("token", t, "status", status(1, "In Queue")) : result(t, submissions.get(t)));
        }
        send(ex, 200, JSON.writeValueAsString(Map.of("submissions", results)));
    }

    private static Map<String, Object> result(String token, Map<String, Object> sub) {
        String code = decode((String) sub.get("source_code"));
        String stdin = sub.get("stdin") == null ? "" : decode((String) sub.get("stdin"));
        Map<String, Object> r = new java.util.HashMap<>(Map.of("token", token, "time", "0.012", "memory", 3100));
        if (code.contains("COMPILE_ERROR")) {
            r.put("status", status(6, "Compilation Error"));
            r.put("compile_output", ruby64("main.cpp:1:1: error: 'COMPILE_ERROR' does not name a type\n"));
        } else if (code.contains("LOOP")) {
            r.put("status", status(5, "Time Limit Exceeded"));
        } else if (code.contains("CRASH")) {
            r.put("status", status(7, "Runtime Error (SIGSEGV)"));
            r.put("message", ruby64("Exited with signal 11"));
            r.put("exit_code", 139);
        } else {
            r.put("status", status(3, "Accepted"));
            r.put("stdout", ruby64(stdin.toUpperCase() + "\n"));
            r.put("exit_code", 0);
        }
        return r;
    }

    private static Map<String, Object> status(int id, String description) {
        return Map.of("id", id, "description", description);
    }

    /** Ruby's Base64.encode64 inserts a newline every 60 characters, as Judge0 does. */
    private static String ruby64(String s) {
        String b = Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < b.length(); i += 60) {
            sb.append(b, i, Math.min(b.length(), i + 60)).append('\n');
        }
        return sb.toString();
    }

    private static String decode(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }

    private static String query(String q, String key) {
        for (String part : q.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv[0].equals(key)) return java.net.URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
        }
        return "";
    }

    private static void send(HttpExchange ex, int code, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(code, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }
}
