package com.playground.controller;

import com.playground.dto.mcq.AttemptResponse;
import com.playground.dto.mcq.QuestionRequest;
import com.playground.dto.mcq.QuestionResponse;
import com.playground.dto.mcq.TestResponse;
import com.playground.dto.mcq.TestResultResponse;
import com.playground.dto.mcq.TestSubmitRequest;
import com.playground.security.AppUserPrincipal;
import com.playground.service.McqService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class McqController {

    private final McqService mcqService;

    public McqController(McqService mcqService) {
        this.mcqService = mcqService;
    }

    // ---------- admin: question bank ----------

    @GetMapping("/api/admin/mcq/subjects/{subjectId}/questions")
    public List<QuestionResponse> listQuestions(@PathVariable Long subjectId) {
        return mcqService.listQuestions(subjectId);
    }

    @PostMapping("/api/admin/mcq/subjects/{subjectId}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public QuestionResponse addQuestion(@PathVariable Long subjectId, @Valid @RequestBody QuestionRequest req) {
        return mcqService.addQuestion(subjectId, req);
    }

    @PutMapping("/api/admin/mcq/questions/{id}")
    public QuestionResponse updateQuestion(@PathVariable Long id, @Valid @RequestBody QuestionRequest req) {
        return mcqService.updateQuestion(id, req);
    }

    @DeleteMapping("/api/admin/mcq/questions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteQuestion(@PathVariable Long id) {
        mcqService.deleteQuestion(id);
    }

    // ---------- students (and admins previewing): take a test ----------

    @GetMapping("/api/mcq/subjects/{subjectId}/test")
    public TestResponse test(@PathVariable Long subjectId) {
        return mcqService.getTest(subjectId);
    }

    @PostMapping("/api/mcq/subjects/{subjectId}/submit")
    public TestResultResponse submit(@PathVariable Long subjectId, @RequestBody TestSubmitRequest req,
                                     @AuthenticationPrincipal AppUserPrincipal user) {
        return mcqService.submit(subjectId, req, user.getId());
    }

    @GetMapping("/api/mcq/subjects/{subjectId}/attempts")
    public List<AttemptResponse> myAttempts(@PathVariable Long subjectId, @AuthenticationPrincipal AppUserPrincipal user) {
        return mcqService.myAttempts(subjectId, user.getId());
    }
}
