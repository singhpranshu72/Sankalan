package com.playground.repository;

import com.playground.model.Subject;
import com.playground.model.SubjectType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubjectRepository extends JpaRepository<Subject, Long> {

    List<Subject> findByTypeOrderByNameAsc(SubjectType type);

    boolean existsByNameIgnoreCaseAndType(String name, SubjectType type);
}
