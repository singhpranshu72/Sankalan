package com.playground.repository;

import com.playground.model.CodingProblem;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CodingProblemRepository extends JpaRepository<CodingProblem, Long> {

    List<CodingProblem> findBySubjectIdOrderByIdAsc(Long subjectId);

    long countBySubjectId(Long subjectId);

    /** Rows of [subjectId, problemCount]. */
    @Query("select p.subject.id, count(p) from CodingProblem p group by p.subject.id")
    List<Object[]> countPerSubject();
}
