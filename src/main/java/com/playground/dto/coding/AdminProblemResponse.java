package com.playground.dto.coding;

import com.playground.model.CodingProblem;
import com.playground.model.Difficulty;

import java.util.List;

/** A problem as seen by admins: includes hidden test cases. */
public record AdminProblemResponse(Long id, Long subjectId, String title, String description, Difficulty difficulty,
                                   List<TestCaseDto> testCases) {

    public static AdminProblemResponse from(CodingProblem p, List<TestCaseDto> testCases) {
        return new AdminProblemResponse(p.getId(), p.getSubject().getId(), p.getTitle(), p.getDescription(),
                p.getDifficulty(), testCases);
    }
}
