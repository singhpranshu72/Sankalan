package com.playground.engine.judge0;

import com.playground.config.PlaygroundProperties;
import com.playground.engine.judge0.Judge0Api.BatchRequest;
import com.playground.engine.judge0.Judge0Api.BatchResults;
import com.playground.engine.judge0.Judge0Api.Language;
import com.playground.engine.judge0.Judge0Api.Result;
import com.playground.engine.judge0.Judge0Api.Submission;
import com.playground.exception.EngineUnavailableException;
import com.playground.exception.TooBusyException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Thin HTTP client for the Judge0 REST API. Translates transport and HTTP errors into app exceptions. */
public class Judge0Client {

    private static final String RESULT_FIELDS = "token,stdout,stderr,compile_output,message,exit_code,status,time,memory";

    private final RestClient http;
    private final String baseUrl;

    public Judge0Client(PlaygroundProperties.Judge0 cfg) {
        HttpClient jdk = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(cfg.connectTimeoutSeconds()))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(jdk);
        factory.setReadTimeout(Duration.ofSeconds(30));
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(cfg.url())
                .requestFactory(factory)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE);
        if (cfg.authToken() != null && !cfg.authToken().isBlank()) {
            builder.defaultHeader(cfg.authHeader(), cfg.authToken());
        }
        this.http = builder.build();
        this.baseUrl = cfg.url();
    }

    /** {@code GET /languages}: every language this Judge0 instance supports. */
    public List<Language> languages() {
        return call(() -> http.get().uri("/languages").retrieve()
                .body(new ParameterizedTypeReference<List<Language>>() { }));
    }

    /** {@code POST /submissions/batch?base64_encoded=true}: queues the submissions and returns their tokens in order. */
    public List<String> createBatch(List<Submission> submissions) {
        List<Map<String, Object>> created = call(() -> http.post()
                .uri("/submissions/batch?base64_encoded=true")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new BatchRequest(submissions))
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() { }));
        if (created == null || created.size() != submissions.size()) {
            throw new EngineUnavailableException("Judge0 returned an unexpected response to a batch submission");
        }
        List<String> tokens = new ArrayList<>();
        for (Map<String, Object> item : created) {
            Object token = item.get("token");
            if (token == null) {
                // Per-submission validation errors, e.g. {"memory_limit": ["must be less than or equal to 256000"]}
                throw new EngineUnavailableException("Judge0 rejected the submission: " + item);
            }
            tokens.add(token.toString());
        }
        return tokens;
    }

    /** {@code GET /submissions/batch?tokens=...}: current state of the given submissions, in token order. */
    public List<Result> getBatch(List<String> tokens) {
        BatchResults res = call(() -> http.get()
                .uri(b -> b.path("/submissions/batch")
                        .queryParam("tokens", String.join(",", tokens))
                        .queryParam("base64_encoded", "true")
                        .queryParam("fields", RESULT_FIELDS)
                        .build())
                .retrieve()
                .body(BatchResults.class));
        if (res == null || res.submissions() == null) {
            throw new EngineUnavailableException("Judge0 returned an empty batch result");
        }
        return res.submissions();
    }

    private <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (ResourceAccessException e) {
            throw new EngineUnavailableException("Judge0 is not reachable at " + baseUrl, e);
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            if (code == HttpStatus.SERVICE_UNAVAILABLE.value() || code == HttpStatus.TOO_MANY_REQUESTS.value()) {
                // Judge0 answers 503 when its queue (MAX_QUEUE_SIZE) is full.
                throw new TooBusyException("The code execution server is busy, please retry in a moment");
            }
            if (code == HttpStatus.UNAUTHORIZED.value() || code == HttpStatus.FORBIDDEN.value()) {
                throw new EngineUnavailableException("Judge0 rejected the request: check playground.judge0.auth-token", e);
            }
            throw new EngineUnavailableException("Judge0 error " + code + ": " + e.getResponseBodyAsString(), e);
        }
    }
}
