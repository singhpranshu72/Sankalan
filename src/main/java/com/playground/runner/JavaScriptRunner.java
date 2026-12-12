package com.playground.runner;

import com.playground.config.PlaygroundProperties;
import com.playground.executor.ProcessExecutor;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;

/** JavaScript via Node.js. */
@Component
public class JavaScriptRunner extends AbstractProcessRunner {

    public JavaScriptRunner(ProcessExecutor executor, PlaygroundProperties props) {
        super(executor, props);
    }

    private String node() {
        return props.command("node", "node");
    }

    @Override public String id() { return "javascript"; }
    @Override public String displayName() { return "JavaScript (Node.js)"; }
    @Override public String editorMode() { return "javascript"; }
    @Override protected String sourceFileName() { return "main.js"; }
    @Override protected List<String> versionCommand() { return List.of(node(), "--version"); }

    @Override
    protected List<String> runCommand(Path source, Path workDir) {
        return List.of(node(), source.getFileName().toString());
    }

    @Override
    public String template() {
        return """
                const nums = [5, 3, 8, 1, 9, 2];
                console.log("Hello from JavaScript!");
                console.log("Sorted:", [...nums].sort((a, b) => a - b));
                console.log("Sum:", nums.reduce((a, b) => a + b, 0));
                """;
    }
}
