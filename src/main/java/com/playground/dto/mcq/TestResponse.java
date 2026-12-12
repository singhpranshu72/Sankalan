package com.playground.dto.mcq;

import java.util.List;

public record TestResponse(Long subjectId, String subjectName, int durationSeconds, List<TestQuestion> questions) {
}
