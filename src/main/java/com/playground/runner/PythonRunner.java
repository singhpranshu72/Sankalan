package com.playground.runner;

import com.playground.config.PlaygroundProperties;
import com.playground.executor.ProcessExecutor;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;

/** Python 3 via the CPython interpreter. */
@Component
public class PythonRunner extends AbstractProcessRunner {

    public PythonRunner(ProcessExecutor executor, PlaygroundProperties props) {
        super(executor, props);
    }

    private String python() {
        return props.command("python", WINDOWS ? "python" : "python3");
    }

    @Override public String id() { return "python"; }
    @Override public String displayName() { return "Python 3"; }
    @Override public String editorMode() { return "python"; }
    @Override protected String sourceFileName() { return "main.py"; }
    @Override protected List<String> versionCommand() { return List.of(python(), "--version"); }

    @Override
    protected List<String> runCommand(Path source, Path workDir) {
        return List.of(python(), "-u", source.getFileName().toString());
    }

    @Override
    public String template() {
        return """
                def fib(n):
                    a, b = 0, 1
                    for _ in range(n):
                        a, b = b, a + b
                    return a

                print("Hello from Python!")
                print([fib(i) for i in range(10)])
                """;
    }
}
