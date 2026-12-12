package com.playground.dto.coding;

import com.playground.model.Difficulty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ProblemRequest(
        @NotBlank @Size(max = 150) String title,
        @NotBlank String description,
        @NotNull Difficulty difficulty,
        @NotEmpty(message = "add at least one test case") List<@Valid TestCaseDto> testCases) {
}
