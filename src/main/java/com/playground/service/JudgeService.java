package com.playground.service;

import com.playground.dto.coding.JudgeResult;
import com.playground.dto.coding.TestCaseResult;
import com.playground.dto.execution.BatchResult;
import com.playground.dto.execution.ExecutionResult;
import com.playground.model.TestCase;
import com.playground.model.Verdict;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** Compiles a submission once and checks it against every test case. */
@Service
public class JudgeService {

    private final CodeExecutionService executor;

    public JudgeService(CodeExecutionService executor) {
        this.executor = executor;
    }

    public JudgeResult judge(String language, String code, List<TestCase> tests) {
        BatchResult batch = executor.runAll(language, code, tests.stream().map(TestCase::getInput).toList());
        if (!batch.compiled()) {
            return new JudgeResult(Verdict.COMPILATION_ERROR, 0, tests.size(), batch.compileOutput(), List.of());
        }

        List<TestCaseResult> results = new ArrayList<>();
        Verdict overall = Verdict.ACCEPTED;
        int passed = 0;
        for (int i = 0; i < tests.size(); i++) {
            TestCase t = tests.get(i);
            ExecutionResult r = i < batch.runs().size() ? batch.runs().get(i) : null;
            String status;
            if (r == null) {
                status = "SKIPPED";
            } else {
                Verdict v = switch (r.status()) {
                    case SUCCESS -> outputsMatch(t.getExpectedOutput(), r.stdout()) ? Verdict.ACCEPTED : Verdict.WRONG_ANSWER;
                    case TIMEOUT -> Verdict.TIME_LIMIT_EXCEEDED;
                    case RUNTIME_ERROR -> Verdict.RUNTIME_ERROR;
                    default -> Verdict.INTERNAL_ERROR;
                };
                if (v == Verdict.ACCEPTED) {
                    passed++;
                    status = "PASSED";
                } else {
                    status = v.name();
                    if (overall == Verdict.ACCEPTED) overall = v;
                }
            }
            boolean show = t.isSample();
            results.add(new TestCaseResult(i + 1, t.isSample(), status, r == null ? 0 : r.runTimeMs(),
                    show ? t.getInput() : null,
                    show ? t.getExpectedOutput() : null,
                    show && r != null ? r.stdout() : null,
                    show && r != null ? r.stderr() : null));
        }
        return new JudgeResult(overall, passed, tests.size(), batch.compileOutput(), results);
    }

    /** Compares outputs ignoring trailing whitespace on each line, trailing blank lines and CRLF vs LF. */
    static boolean outputsMatch(String expected, String actual) {
        return normalize(expected).equals(normalize(actual));
    }

    private static String normalize(String s) {
        if (s == null) return "";
        String[] lines = s.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line.stripTrailing()).append('\n');
        }
        return sb.toString().strip();
    }
}
