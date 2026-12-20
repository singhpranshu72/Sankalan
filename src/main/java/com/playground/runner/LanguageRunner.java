package com.playground.runner;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * A pluggable compiler/interpreter for one language. Spring picks up every bean
 * implementing this interface, so adding a language is just adding a class.
 *
 * Compilation and execution are separate so a program can be compiled once and
 * then run against many inputs (e.g. judging test cases).
 */
public interface LanguageRunner {

    /** Display order of languages in the UI. */
    List<String> ORDER = List.of("java", "c", "cpp", "python", "javascript");

    /** Sorts runners into {@link #ORDER}; unknown ids go last. */
    static List<LanguageRunner> ordered(List<LanguageRunner> runners) {
        return runners.stream().sorted(Comparator.comparingInt(r -> {
            int i = ORDER.indexOf(r.id());
            return i < 0 ? Integer.MAX_VALUE : i;
        })).toList();
    }

    String id();

    String displayName();

    /** Monaco editor language id. */
    String editorMode();

    String template();

    /** Detects the installed toolchain version; empty if it is not available. */
    Optional<String> detectVersion();

    /** Writes the source into workDir and compiles it (a no-op for interpreted languages). */
    CompileResult compile(String code, Path workDir) throws Exception;

    /**
     * @param success    false if compilation failed
     * @param output     compiler diagnostics (may be non-empty on success: warnings)
     * @param timeMs     compile time
     * @param runCommand command that runs the compiled program from workDir
     */
    record CompileResult(boolean success, String output, long timeMs, List<String> runCommand) {
    }
}
