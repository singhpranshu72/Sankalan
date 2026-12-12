package com.playground.dto.coding;

import com.playground.model.TestCase;
import jakarta.validation.constraints.NotNull;

/** @param sample true = shown to students; false = hidden, used only for judging */
public record TestCaseDto(@NotNull String input, @NotNull String expectedOutput, boolean sample) {

    public static TestCaseDto from(TestCase t) {
        return new TestCaseDto(t.getInput(), t.getExpectedOutput(), t.isSample());
    }
}
