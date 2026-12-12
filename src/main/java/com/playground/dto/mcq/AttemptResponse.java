package com.playground.dto.mcq;

import com.playground.model.McqAttempt;

import java.time.Instant;

public record AttemptResponse(Long id, int correct, int wrong, int unattempted, int total, int timeTakenSeconds,
                              Instant submittedAt) {

    public static AttemptResponse from(McqAttempt a) {
        return new AttemptResponse(a.getId(), a.getCorrect(), a.getWrong(), a.getUnattempted(), a.getTotal(),
                a.getTimeTakenSeconds(), a.getSubmittedAt());
    }
}
