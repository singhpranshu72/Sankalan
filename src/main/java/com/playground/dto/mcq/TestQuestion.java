package com.playground.dto.mcq;

import com.playground.model.McqQuestion;

import java.util.List;

/** A question as seen while taking a test: no answer, no explanation. */
public record TestQuestion(Long id, String questionText, List<String> options) {

    public static TestQuestion from(McqQuestion q) {
        return new TestQuestion(q.getId(), q.getQuestionText(), q.getOptions());
    }
}
