package com.playground.runner;

import com.playground.config.PlaygroundProperties;
import com.playground.executor.ProcessExecutor;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;

/** C++ via G++. */
@Component
public class CppRunner extends AbstractProcessRunner {

    public CppRunner(ProcessExecutor executor, PlaygroundProperties props) {
        super(executor, props);
    }

    private String gpp() {
        return props.command("gpp", "g++");
    }

    @Override public String id() { return "cpp"; }
    @Override public String displayName() { return "C++ (G++)"; }
    @Override public String editorMode() { return "cpp"; }
    @Override protected String sourceFileName() { return "main.cpp"; }
    @Override protected List<String> versionCommand() { return List.of(gpp(), "--version"); }

    @Override
    protected List<String> compileCommand(Path source, Path workDir) {
        return List.of(gpp(), "-O2", "-Wall", source.getFileName().toString(), "-o", exe("main"));
    }

    @Override
    protected List<String> runCommand(Path source, Path workDir) {
        return List.of(workDir.resolve(exe("main")).toString());
    }

    @Override
    public String template() {
        return """
                #include <iostream>
                #include <vector>
                #include <string>

                int main() {
                    std::vector<std::string> langs = {"C", "C++", "Java", "Python"};
                    std::cout << "Hello from C++!" << std::endl;
                    for (const auto& l : langs) {
                        std::cout << " - " << l << std::endl;
                    }
                    return 0;
                }
                """;
    }
}
