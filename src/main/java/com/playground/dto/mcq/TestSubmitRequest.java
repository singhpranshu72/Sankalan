package com.playground.dto.mcq;

import java.util.Map;

/** @param answers question id -> selected option index (0..3); unanswered questions may be omitted */
public record TestSubmitRequest(Map<Long, Integer> answers, int timeTakenSeconds) {
}
