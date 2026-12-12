package com.playground.dto.mcq;

import com.playground.model.McqQuestion;

import java.util.List;

/** A question as seen by admins, including the answer. */
public record QuestionResponse(Long id, String questionText, List<String> options, int correctOption, String explanation) {

    public static QuestionResponse from(McqQuestion q) {
        return new QuestionResponse(q.getId(), q.getQuestionText(), q.getOptions(), q.getCorrectOption(), q.getExplanation());
    }
}
