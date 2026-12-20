package com.playground.runner;

import com.playground.config.PlaygroundProperties;
import com.playground.executor.ProcessExecutor;
import org.springframework.stereotype.Component;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Java support built on the OpenJDK compiler (javac) embedded through the
 * {@code javax.tools} API: source is compiled in-process, then the resulting
 * bytecode runs in a separate, memory-limited JVM so user code can't affect the server.
 */
@Component
public class JavaRunner extends AbstractProcessRunner {

    private static final Pattern PUBLIC_CLASS =
            Pattern.compile("public\\s+(?:(?:final|abstract|sealed|strictfp)\\s+)*(?:class|record|enum|interface)\\s+([A-Za-z_$][\\w$]*)");
    private static final Pattern ANY_CLASS =
            Pattern.compile("(?:class|record|enum)\\s+([A-Za-z_$][\\w$]*)");

    private final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

    public JavaRunner(ProcessExecutor executor, PlaygroundProperties props) {
        super(executor, props);
    }

    @Override public String id() { return "java"; }
    @Override public String displayName() { return "Java (OpenJDK javac)"; }
    @Override public String editorMode() { return "java"; }

    // Unused: compilation is done in-process below.
    @Override protected String sourceFileName() { return "Main.java"; }
    @Override protected List<String> versionCommand() { return List.of(); }
    @Override protected List<String> runCommand(Path source, Path workDir) { return List.of(); }

    @Override
    public Optional<String> detectVersion() {
        return compiler == null ? Optional.empty() : Optional.of("OpenJDK javac " + Runtime.version());
    }

    @Override
    public CompileResult compile(String code, Path workDir) throws Exception {
        if (compiler == null) {
            return new CompileResult(false, "No Java compiler available: the server must run on a JDK, not a JRE.", 0, null);
        }
        // Java 25+ allows a bare `void main()` (implicit class) - then the file name decides the class.
        String className = findMainClass(code);
        Path source = workDir.resolve(className + ".java");
        Files.writeString(source, code);

        long start = System.nanoTime();
        StringWriter diagnostics = new StringWriter();
        boolean ok;
        try (StandardJavaFileManager fm = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = fm.getJavaFileObjects(source.toFile());
            List<String> options = List.of("-d", workDir.toString(), "-encoding", "UTF-8", "-proc:none");
            ok = compiler.getTask(diagnostics, fm, null, options, null, units).call();
        }
        long compileMs = (System.nanoTime() - start) / 1_000_000;
        String compileOutput = cleanPaths(diagnostics.toString().strip(), workDir);
        if (!ok) {
            return new CompileResult(false, compileOutput, compileMs, null);
        }

        String java = Path.of(System.getProperty("java.home"), "bin", exe("java")).toString();
        List<String> cmd = List.of(java,
                "-Xmx256m", "-Xss16m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1",
                "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8",
                "-cp", workDir.toString(), className);
        return new CompileResult(true, compileOutput, compileMs, cmd);
    }

    /** Name of the class holding main: the first public type, else the first class; "Main" if none. */
    public static String findMainClass(String code) {
        Optional<String> pub = findPublicClass(code);
        if (pub.isPresent()) return pub.get();
        Matcher m = ANY_CLASS.matcher(stripComments(code));
        if (m.find()) return m.group(1);
        return "Main";
    }

    /** Name of the public top-level type, if any (it must match the file name). */
    public static Optional<String> findPublicClass(String code) {
        Matcher m = PUBLIC_CLASS.matcher(stripComments(code));
        return m.find() ? Optional.of(m.group(1)) : Optional.empty();
    }

    private static String stripComments(String code) {
        return code.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    @Override
    public String template() {
        return """
                import java.util.*;

                public class Main {
                    public static void main(String[] args) {
                        System.out.println("Hello from Java!");

                        Scanner sc = new Scanner(System.in);
                        if (sc.hasNextLine()) {
                            System.out.println("You typed: " + sc.nextLine());
                        }

                        List<Integer> squares = new ArrayList<>();
                        for (int i = 1; i <= 5; i++) squares.add(i * i);
                        System.out.println("Squares: " + squares);
                    }
                }
                """;
    }
}
