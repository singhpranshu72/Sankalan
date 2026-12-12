package com.playground.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Input/expected-output pair. Sample cases are shown to students; hidden ones only used for judging. */
@Entity
@Table(name = "coding_test_cases")
public class TestCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private CodingProblem problem;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String input;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String expectedOutput;

    @Column(nullable = false)
    private boolean sample;

    protected TestCase() {
    }

    public TestCase(CodingProblem problem, String input, String expectedOutput, boolean sample) {
        this.problem = problem;
        this.input = input;
        this.expectedOutput = expectedOutput;
        this.sample = sample;
    }

    public Long getId() { return id; }
    public String getInput() { return input; }
    public String getExpectedOutput() { return expectedOutput; }
    public boolean isSample() { return sample; }
}
