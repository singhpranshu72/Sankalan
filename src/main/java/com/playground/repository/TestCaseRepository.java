package com.playground.repository;

import com.playground.model.TestCase;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TestCaseRepository extends JpaRepository<TestCase, Long> {

    List<TestCase> findByProblemIdOrderByIdAsc(Long problemId);

    @Modifying
    @Query("delete from TestCase t where t.problem.id = :problemId")
    void deleteByProblemId(Long problemId);
}
