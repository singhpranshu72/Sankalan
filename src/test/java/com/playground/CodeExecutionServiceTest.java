package com.playground;

import com.playground.dto.execution.ExecutionRequest;
import com.playground.dto.execution.ExecutionResult;
import com.playground.dto.execution.ExecutionResult.Status;
import com.playground.dto.execution.LanguageInfo;
import com.playground.service.CodeExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@ActiveProfiles("test")
@SpringBootTest(properties = "playground.run-timeout-seconds=3")
class CodeExecutionServiceTest {

    @Autowired
    CodeExecutionService service;

    private ExecutionResult run(String lang, String code, String stdin) {
        boolean available = service.languages().stream()
                .anyMatch(l -> l.id().equals(lang) && l.available());
        assumeTrue(available, lang + " toolchain not installed");
        return service.execute(new ExecutionRequest(lang, code, stdin));
    }

    @Test
    void allTemplatesRun() {
        for (LanguageInfo l : service.languages()) {
            if (!l.available()) continue;
            ExecutionResult r = service.execute(new ExecutionRequest(l.id(), l.template(), "World\n"));
            assertThat(r.status()).as(l.id() + ": " + r).isEqualTo(Status.SUCCESS);
            assertThat(r.stdout()).as(l.id()).containsIgnoringCase("hello");
        }
    }

    @Test
    void javaReadsStdin() {
        ExecutionResult r = run("java", """
                public class Echo { public static void main(String[] a) {
                    System.out.println(new java.util.Scanner(System.in).nextInt() * 2); } }
                """, "21");
        assertThat(r.stdout().strip()).isEqualTo("42");
    }

    @Test
    void javaCompileError() {
        ExecutionResult r = run("java", "public class Main { void x() { int y = } }", null);
        assertThat(r.status()).isEqualTo(Status.COMPILATION_ERROR);
        assertThat(r.compileOutput()).contains("Main.java");
    }

    @Test
    void cCompileError() {
        ExecutionResult r = run("c", "int main() { return x; }", null);
        assertThat(r.status()).isEqualTo(Status.COMPILATION_ERROR);
    }

    @Test
    void pythonRuntimeError() {
        ExecutionResult r = run("python", "print(1/0)", null);
        assertThat(r.status()).isEqualTo(Status.RUNTIME_ERROR);
        assertThat(r.stderr()).contains("ZeroDivisionError");
    }

    @Test
    void infiniteLoopTimesOut() {
        ExecutionResult r = run("javascript", "while(true){}", null);
        assertThat(r.status()).isEqualTo(Status.TIMEOUT);
    }
}
