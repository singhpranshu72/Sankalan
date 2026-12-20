package com.playground.service;

import com.playground.config.PlaygroundProperties;
import com.playground.dto.execution.BatchResult;
import com.playground.dto.execution.ExecutionRequest;
import com.playground.dto.execution.ExecutionResult;
import com.playground.dto.execution.LanguageInfo;
import com.playground.engine.ExecutionEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Entry point for running user code. Validates the request and hands it to the active
 * {@link ExecutionEngine} (Judge0 by default, see {@code playground.engine}).
 */
@Service
public class CodeExecutionService {

    private static final Logger log = LoggerFactory.getLogger(CodeExecutionService.class);

    private final ExecutionEngine engine;
    private final PlaygroundProperties props;

    public CodeExecutionService(ExecutionEngine engine, PlaygroundProperties props) {
        this.engine = engine;
        this.props = props;
        log.info("Code execution engine: {}", engine.name());
    }

    public String engineName() {
        return engine.name();
    }

    public List<LanguageInfo> languages() {
        return engine.languages();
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

    /** Compiles the code and runs it once per input (used by the judge). */
    public BatchResult runAll(String language, String code, List<String> inputs) {
        if (language == null || language.isBlank()) {
            throw new IllegalArgumentException("Language is required");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Code is empty");
        }
        if (code.length() > props.maxCodeLength()) {
            throw new IllegalArgumentException("Code exceeds " + props.maxCodeLength() + " characters");
        }
        for (String in : inputs) {
            if (in != null && in.length() > props.maxStdinLength()) {
                throw new IllegalArgumentException("Input exceeds " + props.maxStdinLength() + " characters");
            }
        }
        return engine.runAll(language, code, inputs);
    }
}
