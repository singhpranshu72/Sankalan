package com.playground.dto.mcq;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** @param correctOption index of the right answer, 0..3 (A..D) */
public record QuestionRequest(
        @NotBlank String questionText,
        @NotNull @Size(min = 4, max = 4, message = "must have exactly 4 options") List<@NotBlank @Size(max = 500) String> options,
        @Min(0) @Max(3) int correctOption,
        String explanation) {
}
