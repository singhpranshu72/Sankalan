package com.playground.model;

import com.playground.model.Subject;
import com.playground.model.User;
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

/** One submitted MCQ test. */
@Entity
@Table(name = "mcq_attempts")
public class McqAttempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Subject subject;

    @Column(nullable = false) private int correct;
    @Column(nullable = false) private int wrong;
    @Column(nullable = false) private int unattempted;
    @Column(nullable = false) private int total;
    @Column(nullable = false) private int timeTakenSeconds;
    @Column(nullable = false) private Instant submittedAt = Instant.now();

    protected McqAttempt() {
    }

    public McqAttempt(User user, Subject subject, int correct, int wrong, int unattempted, int total, int timeTakenSeconds) {
        this.user = user;
        this.subject = subject;
        this.correct = correct;
        this.wrong = wrong;
        this.unattempted = unattempted;
        this.total = total;
        this.timeTakenSeconds = timeTakenSeconds;
    }

    public Long getId() { return id; }
    public int getCorrect() { return correct; }
    public int getWrong() { return wrong; }
    public int getUnattempted() { return unattempted; }
    public int getTotal() { return total; }
    public int getTimeTakenSeconds() { return timeTakenSeconds; }
    public Instant getSubmittedAt() { return submittedAt; }
}
