package com.playground.controller;

import com.playground.dto.execution.ExecutionRequest;
import com.playground.dto.execution.ExecutionResult;
import com.playground.dto.execution.LanguageInfo;
import com.playground.service.CodeExecutionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PlaygroundController {

    private final CodeExecutionService service;

    public PlaygroundController(CodeExecutionService service) {
        this.service = service;
    }

    @GetMapping("/languages")
    public List<LanguageInfo> languages() {
        return service.languages();
    }

    @PostMapping("/execute")
    public ExecutionResult execute(@Valid @RequestBody ExecutionRequest request) {
        return service.execute(request);
    }
}
