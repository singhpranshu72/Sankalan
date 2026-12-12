package com.playground.dto.mcq;

import java.util.List;

public record TestResultResponse(Long attemptId, String subjectName, int correct, int wrong, int unattempted, int total,
                                 int timeTakenSeconds, List<ReviewItem> review) {
}
