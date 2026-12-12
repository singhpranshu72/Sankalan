package com.playground.runner;

import com.playground.config.PlaygroundProperties;
import com.playground.executor.ProcessExecutor;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;

/** C via GCC. */
@Component
public class CRunner extends AbstractProcessRunner {

    public CRunner(ProcessExecutor executor, PlaygroundProperties props) {
        super(executor, props);
    }

    private String gcc() {
        return props.command("gcc", "gcc");
    }

    @Override public String id() { return "c"; }
    @Override public String displayName() { return "C (GCC)"; }
    @Override public String editorMode() { return "c"; }
    @Override protected String sourceFileName() { return "main.c"; }
    @Override protected List<String> versionCommand() { return List.of(gcc(), "--version"); }

    @Override
    protected List<String> compileCommand(Path source, Path workDir) {
        return List.of(gcc(), "-O2", "-Wall", source.getFileName().toString(), "-o", exe("main"), "-lm");
    }

    @Override
    protected List<String> runCommand(Path source, Path workDir) {
        return List.of(workDir.resolve(exe("main")).toString());
    }

    @Override
    public String template() {
        return """
                #include <stdio.h>

                int main(void) {
                    char name[100];
                    printf("Hello from C!\\n");
                    if (scanf("%99s", name) == 1) {
                        printf("Nice to meet you, %s\\n", name);
                    }
                    return 0;
                }
                """;
    }
}
