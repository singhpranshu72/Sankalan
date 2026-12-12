package com.playground.runner;

import com.playground.config.PlaygroundProperties;
import com.playground.executor.ProcessExecutor;
import com.playground.executor.ProcessExecutor.ProcessResult;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Base class for languages driven by an external toolchain (gcc, python, node...).
 * Subclasses describe the source file name, an optional compile command and the run command.
 */
public abstract class AbstractProcessRunner implements LanguageRunner {

    protected static final boolean WINDOWS = System.getProperty("os.name").toLowerCase().contains("win");

    protected final ProcessExecutor executor;
    protected final PlaygroundProperties props;

    protected AbstractProcessRunner(ProcessExecutor executor, PlaygroundProperties props) {
        this.executor = executor;
        this.props = props;
    }

    protected abstract String sourceFileName();

    /** Compile command, or null for interpreted languages. */
    protected List<String> compileCommand(Path source, Path workDir) {
        return null;
    }

    protected abstract List<String> runCommand(Path source, Path workDir);

    /** Command used to probe the toolchain version, e.g. {@code gcc --version}. */
    protected abstract List<String> versionCommand();

    @Override
    public Optional<String> detectVersion() {
        try {
            ProcessResult r = executor.run(versionCommand(), Path.of("."), null, 10);
            String text = (r.stdout() + "\n" + r.stderr()).strip();
            if (r.exitCode() != 0 || text.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(text.lines().findFirst().orElse(text));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Override
    public CompileResult compile(String code, Path workDir) throws Exception {
        Path source = workDir.resolve(sourceFileName());
        Files.writeString(source, code);

        List<String> compile = compileCommand(source, workDir);
        if (compile == null) {
            return new CompileResult(true, "", 0, runCommand(source, workDir));
        }
        ProcessResult c = executor.run(compile, workDir, null, props.compileTimeoutSeconds());
        String output = cleanPaths((c.stdout() + c.stderr()).strip(), workDir);
        if (c.timedOut()) {
            return new CompileResult(false, "Compilation timed out", c.elapsedMs(), null);
        }
        boolean ok = c.exitCode() == 0;
        return new CompileResult(ok, output, c.elapsedMs(), ok ? runCommand(source, workDir) : null);
    }

    /** Hides the server's temp directory from diagnostics shown to users. */
    public static String cleanPaths(String text, Path workDir) {
        String dir = workDir.toAbsolutePath().toString();
        return text.replace(dir + File.separator, "").replace(dir, ".");
    }

    protected static String exe(String name) {
        return WINDOWS ? name + ".exe" : name;
    }
}
