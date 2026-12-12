package com.playground.dto.subject;

import com.playground.model.Subject;
import com.playground.model.SubjectType;

/**
 * @param itemCount number of questions (MCQ) or problems (coding)
 * @param attempts  MCQ: how many times the current user took the test
 * @param bestScore MCQ: the user's best number of correct answers (null if never attempted)
 * @param solved    coding: problems the user has solved
 */
public record SubjectResponse(Long id, String name, String description, SubjectType type,
                              long itemCount, long attempts, Long bestScore, long solved) {

    public static SubjectResponse of(Subject s, long itemCount) {
        return new SubjectResponse(s.getId(), s.getName(), s.getDescription(), s.getType(), itemCount, 0, null, 0);
    }
}
