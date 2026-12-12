package com.playground.dto.coding;

import com.playground.model.Difficulty;

import java.util.List;

/** A problem as seen by students: only sample test cases are included. */
public record ProblemResponse(Long id, Long subjectId, String subjectName, String title, String description,
                              Difficulty difficulty, List<SampleDto> samples) {
}
