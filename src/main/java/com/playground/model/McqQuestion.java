package com.playground.model;

import com.playground.model.Subject;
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

import java.time.Instant;

/** A four-option multiple choice question. {@code correctOption} is 0..3 (A..D). */
@Entity
@Table(name = "mcq_questions")
public class McqQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Subject subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Column(nullable = false, length = 500) private String optionA;
    @Column(nullable = false, length = 500) private String optionB;
    @Column(nullable = false, length = 500) private String optionC;
    @Column(nullable = false, length = 500) private String optionD;

    @Column(nullable = false)
    private int correctOption;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected McqQuestion() {
    }

    public McqQuestion(Subject subject) {
        this.subject = subject;
    }

    public void update(String text, String a, String b, String c, String d, int correct, String explanation) {
        this.questionText = text;
        this.optionA = a;
        this.optionB = b;
        this.optionC = c;
        this.optionD = d;
        this.correctOption = correct;
        this.explanation = explanation;
    }

    public Long getId() { return id; }
    public Subject getSubject() { return subject; }
    public String getQuestionText() { return questionText; }
    public String getOptionA() { return optionA; }
    public String getOptionB() { return optionB; }
    public String getOptionC() { return optionC; }
    public String getOptionD() { return optionD; }
    public int getCorrectOption() { return correctOption; }
    public String getExplanation() { return explanation; }

    /** The four options in order A..D. */
    public java.util.List<String> getOptions() {
        return java.util.List.of(optionA, optionB, optionC, optionD);
    }
}
