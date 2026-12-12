package com.playground.repository;

import com.playground.model.McqQuestion;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface McqQuestionRepository extends JpaRepository<McqQuestion, Long> {

    List<McqQuestion> findBySubjectIdOrderByIdAsc(Long subjectId);

    long countBySubjectId(Long subjectId);

    /** Rows of [subjectId, questionCount]. */
    @Query("select q.subject.id, count(q) from McqQuestion q group by q.subject.id")
    List<Object[]> countPerSubject();
}
