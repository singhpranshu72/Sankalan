package com.playground.dto.coding;

import com.playground.model.CodingSubmission;
import com.playground.model.Verdict;

import java.time.Instant;

public record SubmissionResponse(Long id, String language, Verdict verdict, int passed, int total, Instant submittedAt,
                                 String code) {

    public static SubmissionResponse from(CodingSubmission s) {
        return new SubmissionResponse(s.getId(), s.getLanguage(), s.getVerdict(), s.getPassed(), s.getTotal(),
                s.getSubmittedAt(), s.getCode());
    }
}
