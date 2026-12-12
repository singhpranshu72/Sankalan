package com.playground.model;

import com.playground.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;

@Entity
@Table(name = "coding_submissions")
public class CodingSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "problem_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private CodingProblem problem;

    @Column(nullable = false, length = 20)
    private String language;

    @Column(nullable = false, columnDefinition = "MEDIUMTEXT")
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Verdict verdict;

    @Column(nullable = false) private int passed;
    @Column(nullable = false) private int total;
    @Column(nullable = false) private Instant submittedAt = Instant.now();

    protected CodingSubmission() {
    }

    public CodingSubmission(User user, CodingProblem problem, String language, String code,
                            Verdict verdict, int passed, int total) {
        this.user = user;
        this.problem = problem;
        this.language = language;
        this.code = code;
        this.verdict = verdict;
        this.passed = passed;
        this.total = total;
    }

    public Long getId() { return id; }
    public String getLanguage() { return language; }
    public String getCode() { return code; }
    public Verdict getVerdict() { return verdict; }
    public int getPassed() { return passed; }
    public int getTotal() { return total; }
    public Instant getSubmittedAt() { return submittedAt; }
}
