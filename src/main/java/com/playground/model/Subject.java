package com.playground.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/** A subject (MCQ) or topic (coding) that groups questions/problems. */
@Entity
@Table(name = "subjects", uniqueConstraints = @UniqueConstraint(columnNames = {"name", "type"}))
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SubjectType type;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Subject() {
    }

    public Subject(String name, String description, SubjectType type) {
        this.name = name;
        this.description = description;
        this.type = type;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public SubjectType getType() { return type; }
    public Instant getCreatedAt() { return createdAt; }
}
