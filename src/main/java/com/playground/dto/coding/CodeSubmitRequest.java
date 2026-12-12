package com.playground.dto.coding;

import jakarta.validation.constraints.NotBlank;

public record CodeSubmitRequest(@NotBlank String language, @NotBlank String code) {
}
