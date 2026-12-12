package com.playground.service;

import com.playground.dto.mcq.AttemptResponse;
import com.playground.dto.mcq.QuestionRequest;
import com.playground.dto.mcq.QuestionResponse;
import com.playground.dto.mcq.ReviewItem;
import com.playground.dto.mcq.TestQuestion;
import com.playground.dto.mcq.TestResponse;
import com.playground.dto.mcq.TestResultResponse;
import com.playground.dto.mcq.TestSubmitRequest;
import com.playground.exception.NotFoundException;
import com.playground.model.McqAttempt;
import com.playground.model.McqQuestion;
import com.playground.model.Subject;
import com.playground.model.SubjectType;
import com.playground.repository.McqAttemptRepository;
import com.playground.repository.McqQuestionRepository;
import com.playground.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class McqService {

    /** Seconds allotted per question in a test. */
    private static final int SECONDS_PER_QUESTION = 60;

    private final SubjectService subjects;
    private final McqQuestionRepository questions;
    private final McqAttemptRepository attempts;
    private final UserRepository users;

    public McqService(SubjectService subjects, McqQuestionRepository questions,
                      McqAttemptRepository attempts, UserRepository users) {
        this.subjects = subjects;
        this.questions = questions;
        this.attempts = attempts;
        this.users = users;
    }

    // ---------- admin: question bank ----------

    @Transactional(readOnly = true)
    public List<QuestionResponse> listQuestions(Long subjectId) {
        subjects.require(subjectId, SubjectType.MCQ);
        return questions.findBySubjectIdOrderByIdAsc(subjectId).stream().map(QuestionResponse::from).toList();
    }

    @Transactional
    public QuestionResponse addQuestion(Long subjectId, QuestionRequest req) {
        McqQuestion q = new McqQuestion(subjects.require(subjectId, SubjectType.MCQ));
        apply(q, req);
        return QuestionResponse.from(questions.save(q));
    }

    @Transactional
    public QuestionResponse updateQuestion(Long id, QuestionRequest req) {
        McqQuestion q = questions.findById(id).orElseThrow(() -> new NotFoundException("Question not found"));
        apply(q, req);
        return QuestionResponse.from(q);
    }

    @Transactional
    public void deleteQuestion(Long id) {
        questions.deleteById(id);
    }

    // ---------- taking a test ----------

    @Transactional(readOnly = true)
    public TestResponse getTest(Long subjectId) {
        Subject s = subjects.require(subjectId, SubjectType.MCQ);
        List<TestQuestion> qs = questions.findBySubjectIdOrderByIdAsc(subjectId).stream().map(TestQuestion::from).toList();
        return new TestResponse(s.getId(), s.getName(), qs.size() * SECONDS_PER_QUESTION, qs);
    }

    /** Scores the answers, records the attempt and returns a full review. */
    @Transactional
    public TestResultResponse submit(Long subjectId, TestSubmitRequest req, Long userId) {
        Subject s = subjects.require(subjectId, SubjectType.MCQ);
        List<McqQuestion> qs = questions.findBySubjectIdOrderByIdAsc(subjectId);
        if (qs.isEmpty()) {
            throw new IllegalArgumentException("This subject has no questions yet");
        }
        Map<Long, Integer> answers = req.answers() == null ? Map.of() : req.answers();
        int correct = 0, wrong = 0, unattempted = 0;
        List<ReviewItem> review = new ArrayList<>();
        for (McqQuestion q : qs) {
            Integer sel = answers.get(q.getId());
            if (sel == null || sel < 0 || sel > 3) {
                sel = null;
                unattempted++;
            } else if (sel == q.getCorrectOption()) {
                correct++;
            } else {
                wrong++;
            }
            review.add(new ReviewItem(q.getId(), q.getQuestionText(), q.getOptions(), sel, q.getCorrectOption(), q.getExplanation()));
        }
        int time = Math.max(0, Math.min(req.timeTakenSeconds(), 24 * 3600));
        McqAttempt a = attempts.save(new McqAttempt(users.getReferenceById(userId), s,
                correct, wrong, unattempted, qs.size(), time));
        return new TestResultResponse(a.getId(), s.getName(), correct, wrong, unattempted, qs.size(), time, review);
    }

    @Transactional(readOnly = true)
    public List<AttemptResponse> myAttempts(Long subjectId, Long userId) {
        return attempts.findTop20ByUserIdAndSubjectIdOrderBySubmittedAtDesc(userId, subjectId).stream()
                .map(AttemptResponse::from).toList();
    }

    private static void apply(McqQuestion q, QuestionRequest r) {
        List<String> o = r.options().stream().map(String::strip).toList();
        String expl = r.explanation() == null || r.explanation().isBlank() ? null : r.explanation().strip();
        q.update(r.questionText().strip(), o.get(0), o.get(1), o.get(2), o.get(3), r.correctOption(), expl);
    }
}
