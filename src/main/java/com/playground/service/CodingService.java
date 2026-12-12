package com.playground.service;

import com.playground.dto.coding.AdminProblemResponse;
import com.playground.dto.coding.CodeSubmitRequest;
import com.playground.dto.coding.JudgeResult;
import com.playground.dto.coding.ProblemRequest;
import com.playground.dto.coding.ProblemResponse;
import com.playground.dto.coding.ProblemSummaryResponse;
import com.playground.dto.coding.SampleDto;
import com.playground.dto.coding.SubmissionResponse;
import com.playground.dto.coding.TestCaseDto;
import com.playground.exception.NotFoundException;
import com.playground.model.CodingProblem;
import com.playground.model.CodingSubmission;
import com.playground.model.SubjectType;
import com.playground.model.TestCase;
import com.playground.repository.CodingProblemRepository;
import com.playground.repository.CodingSubmissionRepository;
import com.playground.repository.TestCaseRepository;
import com.playground.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class CodingService {

    private final SubjectService subjects;
    private final CodingProblemRepository problems;
    private final TestCaseRepository testCases;
    private final CodingSubmissionRepository submissions;
    private final UserRepository users;
    private final JudgeService judge;

    public CodingService(SubjectService subjects, CodingProblemRepository problems, TestCaseRepository testCases,
                         CodingSubmissionRepository submissions, UserRepository users, JudgeService judge) {
        this.subjects = subjects;
        this.problems = problems;
        this.testCases = testCases;
        this.submissions = submissions;
        this.users = users;
        this.judge = judge;
    }

    // ---------- browse & solve ----------

    @Transactional(readOnly = true)
    public List<ProblemSummaryResponse> listProblems(Long subjectId, Long userId) {
        subjects.require(subjectId, SubjectType.CODING);
        Set<Long> solved = new HashSet<>(submissions.solvedProblemIds(userId, subjectId));
        return problems.findBySubjectIdOrderByIdAsc(subjectId).stream()
                .map(p -> new ProblemSummaryResponse(p.getId(), p.getTitle(), p.getDifficulty(), solved.contains(p.getId())))
                .toList();
    }

    /** Student view: only sample test cases are included. */
    @Transactional(readOnly = true)
    public ProblemResponse getProblem(Long id) {
        CodingProblem p = find(id);
        List<SampleDto> samples = testCases.findByProblemIdOrderByIdAsc(id).stream()
                .filter(TestCase::isSample)
                .map(t -> new SampleDto(t.getInput(), t.getExpectedOutput()))
                .toList();
        return new ProblemResponse(p.getId(), p.getSubject().getId(), p.getSubject().getName(), p.getTitle(),
                p.getDescription(), p.getDifficulty(), samples);
    }

    /**
     * Judges the code against all test cases and records the submission.
     * Deliberately not one transaction: judging can take seconds and shouldn't hold a DB connection.
     */
    public JudgeResult submit(Long problemId, CodeSubmitRequest req, Long userId) {
        CodingProblem p = find(problemId);
        List<TestCase> tests = testCases.findByProblemIdOrderByIdAsc(problemId);
        if (tests.isEmpty()) {
            throw new IllegalArgumentException("This problem has no test cases yet");
        }
        JudgeResult result = judge.judge(req.language(), req.code(), tests);
        submissions.save(new CodingSubmission(users.getReferenceById(userId), p, req.language(), req.code(),
                result.verdict(), result.passed(), result.total()));
        return result;
    }

    @Transactional(readOnly = true)
    public List<SubmissionResponse> mySubmissions(Long problemId, Long userId) {
        return submissions.findTop20ByUserIdAndProblemIdOrderBySubmittedAtDesc(userId, problemId).stream()
                .map(SubmissionResponse::from).toList();
    }

    // ---------- admin ----------

    @Transactional(readOnly = true)
    public AdminProblemResponse getForAdmin(Long id) {
        return adminView(find(id));
    }

    @Transactional
    public AdminProblemResponse create(Long subjectId, ProblemRequest req) {
        CodingProblem p = new CodingProblem(subjects.require(subjectId, SubjectType.CODING));
        p.update(req.title().strip(), req.description().strip(), req.difficulty());
        problems.save(p);
        saveTests(p, req.testCases());
        return adminView(p);
    }

    /** Replaces the problem's details and its whole set of test cases. */
    @Transactional
    public AdminProblemResponse update(Long id, ProblemRequest req) {
        CodingProblem p = find(id);
        p.update(req.title().strip(), req.description().strip(), req.difficulty());
        testCases.deleteByProblemId(id);
        saveTests(p, req.testCases());
        return adminView(p);
    }

    @Transactional
    public void delete(Long id) {
        problems.deleteById(id);
    }

    // ---------- helpers ----------

    private void saveTests(CodingProblem p, List<TestCaseDto> dtos) {
        testCases.saveAll(dtos.stream().map(t -> new TestCase(p, t.input(), t.expectedOutput(), t.sample())).toList());
    }

    private AdminProblemResponse adminView(CodingProblem p) {
        List<TestCaseDto> tcs = testCases.findByProblemIdOrderByIdAsc(p.getId()).stream().map(TestCaseDto::from).toList();
        return AdminProblemResponse.from(p, tcs);
    }

    private CodingProblem find(Long id) {
        return problems.findById(id).orElseThrow(() -> new NotFoundException("Problem not found"));
    }
}
