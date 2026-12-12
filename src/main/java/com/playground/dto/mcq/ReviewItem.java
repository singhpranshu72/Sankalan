package com.playground.dto.mcq;

import java.util.List;

/** One question in the post-test review. {@code selected} is null if unanswered. */
public record ReviewItem(Long id, String questionText, List<String> options,
                         Integer selected, int correctOption, String explanation) {
}
