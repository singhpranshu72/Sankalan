package com.playground.controller;

import com.playground.dto.subject.SubjectRequest;
import com.playground.dto.subject.SubjectResponse;
import com.playground.model.SubjectType;
import com.playground.security.AppUserPrincipal;
import com.playground.service.SubjectService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** MCQ subjects and coding topics. Write operations live under /api/admin (ADMIN role only). */
@RestController
public class SubjectController {

    private final SubjectService subjectService;

    public SubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping("/api/subjects")
    public List<SubjectResponse> list(@RequestParam SubjectType type, @AuthenticationPrincipal AppUserPrincipal user) {
        return subjectService.list(type, user.getId());
    }

    @GetMapping("/api/subjects/{id}")
    public SubjectResponse get(@PathVariable Long id) {
        return subjectService.get(id);
    }

    @PostMapping("/api/admin/subjects")
    @ResponseStatus(HttpStatus.CREATED)
    public SubjectResponse create(@Valid @RequestBody SubjectRequest req) {
        return subjectService.create(req);
    }

    @PutMapping("/api/admin/subjects/{id}")
    public SubjectResponse update(@PathVariable Long id, @Valid @RequestBody SubjectRequest req) {
        return subjectService.update(id, req);
    }

    @DeleteMapping("/api/admin/subjects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        subjectService.delete(id);
    }
}
