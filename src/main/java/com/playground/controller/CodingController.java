package com.playground.controller;

import com.playground.dto.coding.AdminProblemResponse;
import com.playground.dto.coding.CodeSubmitRequest;
import com.playground.dto.coding.JudgeResult;
import com.playground.dto.coding.ProblemRequest;
import com.playground.dto.coding.ProblemResponse;
import com.playground.dto.coding.ProblemSummaryResponse;
import com.playground.dto.coding.SubmissionResponse;
import com.playground.security.AppUserPrincipal;
import com.playground.service.CodingService;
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
public class CodingController {

    private final CodingService codingService;

    public CodingController(CodingService codingService) {

        this.codingService = codingService;
    }

    // ---------- browse & solve ----------

    @GetMapping("/api/coding/subjects/{subjectId}/problems")
    public List<ProblemSummaryResponse> list(@PathVariable Long subjectId, @AuthenticationPrincipal AppUserPrincipal user) {
        return codingService.listProblems(subjectId, user.getId());
    }

    @GetMapping("/api/coding/problems/{id}")
    public ProblemResponse get(@PathVariable Long id) {
        return codingService.getProblem(id);
    }

    @PostMapping("/api/coding/problems/{id}/submit")
    public JudgeResult submit(@PathVariable Long id, @Valid @RequestBody CodeSubmitRequest req,
                              @AuthenticationPrincipal AppUserPrincipal user) {
        return codingService.submit(id, req, user.getId());
    }

    @GetMapping("/api/coding/problems/{id}/submissions")
    public List<SubmissionResponse> mySubmissions(@PathVariable Long id, @AuthenticationPrincipal AppUserPrincipal user) {
        return codingService.mySubmissions(id, user.getId());
    }

    // ---------- admin ----------

    @GetMapping("/api/admin/coding/problems/{id}")
    public AdminProblemResponse adminGet(@PathVariable Long id) {
        return codingService.getForAdmin(id);
    }

    @PostMapping("/api/admin/coding/subjects/{subjectId}/problems")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProblemResponse create(@PathVariable Long subjectId, @Valid @RequestBody ProblemRequest req) {
        return codingService.create(subjectId, req);
    }

    @PutMapping("/api/admin/coding/problems/{id}")
    public AdminProblemResponse update(@PathVariable Long id, @Valid @RequestBody ProblemRequest req) {
        return codingService.update(id, req);
    }

    @DeleteMapping("/api/admin/coding/problems/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        codingService.delete(id);
    }
}
