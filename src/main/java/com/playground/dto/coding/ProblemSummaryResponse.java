package com.playground.dto.coding;

import com.playground.model.Difficulty;

/** One row of a topic's problem list. */
public record ProblemSummaryResponse(Long id, String title, Difficulty difficulty, boolean solved) {
}
