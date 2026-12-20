package com.playground.engine;

import com.playground.dto.execution.BatchResult;
import com.playground.dto.execution.LanguageInfo;

import java.util.List;

/**
 * Something that compiles and runs user code. Exactly one engine is active, chosen by
 * {@code playground.engine}: {@code judge0} (default) or {@code local}.
 */
public interface ExecutionEngine {

    /** Short name for logs and diagnostics, e.g. "judge0". */
    String name();

    /** Languages shown in the UI, with availability on this engine. */
    List<LanguageInfo> languages();

    /**
     * Compiles the code and runs it once per input. Input validation (blank or oversized code)
     * has already been done by the caller.
     *
     * @throws IllegalArgumentException                   unknown or unavailable language
     * @throws com.playground.exception.TooBusyException   too many runs in progress (HTTP 429)
     * @throws com.playground.exception.EngineUnavailableException the engine can't be reached (HTTP 503)
     */
    BatchResult runAll(String language, String code, List<String> inputs);
}
