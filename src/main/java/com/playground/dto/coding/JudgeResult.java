package com.playground.dto.coding;

import com.playground.model.Verdict;

import java.util.List;

/** Outcome of judging a submission against all test cases. */
public record JudgeResult(Verdict verdict, int passed, int total, String compileOutput, List<TestCaseResult> tests) {
}
