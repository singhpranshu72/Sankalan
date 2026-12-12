package com.playground.repository;

import com.playground.model.CodingSubmission;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CodingSubmissionRepository extends JpaRepository<CodingSubmission, Long> {

    List<CodingSubmission> findTop20ByUserIdAndProblemIdOrderBySubmittedAtDesc(Long userId, Long problemId);

    /** Ids of problems the user has an ACCEPTED submission for, within one subject. */
    @Query("""
            select distinct s.problem.id from CodingSubmission s
            where s.user.id = :userId and s.problem.subject.id = :subjectId and s.verdict = com.playground.model.Verdict.ACCEPTED
            """)
    List<Long> solvedProblemIds(Long userId, Long subjectId);

    /** Rows of [subjectId, solvedCount] for one user. */
    @Query("""
            select s.problem.subject.id, count(distinct s.problem.id) from CodingSubmission s
            where s.user.id = :userId and s.verdict = com.playground.model.Verdict.ACCEPTED
            group by s.problem.subject.id
            """)
    List<Object[]> solvedPerSubject(Long userId);
}
