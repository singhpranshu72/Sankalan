package com.playground.repository;

import com.playground.model.McqAttempt;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface McqAttemptRepository extends JpaRepository<McqAttempt, Long> {

    List<McqAttempt> findTop20ByUserIdAndSubjectIdOrderBySubmittedAtDesc(Long userId, Long subjectId);

    /** Rows of [subjectId, bestCorrect, attemptCount] for one user. */
    @Query("select a.subject.id, max(a.correct), count(a) from McqAttempt a where a.user.id = :userId group by a.subject.id")
    List<Object[]> statsForUser(Long userId);
}
