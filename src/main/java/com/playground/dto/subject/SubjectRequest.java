package com.playground.dto.subject;

import com.playground.model.SubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** @param type ignored on update (a subject's type can't change) */
public record SubjectRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @NotNull SubjectType type) {
}
