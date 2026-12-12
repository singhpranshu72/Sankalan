package com.playground.service;

import com.playground.dto.subject.SubjectRequest;
import com.playground.dto.subject.SubjectResponse;
import com.playground.exception.NotFoundException;
import com.playground.model.Subject;
import com.playground.model.SubjectType;
import com.playground.repository.CodingProblemRepository;
import com.playground.repository.CodingSubmissionRepository;
import com.playground.repository.McqAttemptRepository;
import com.playground.repository.McqQuestionRepository;
import com.playground.repository.SubjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SubjectService {

    private final SubjectRepository subjects;
    private final McqQuestionRepository questions;
    private final McqAttemptRepository attempts;
    private final CodingProblemRepository problems;
    private final CodingSubmissionRepository submissions;

    public SubjectService(SubjectRepository subjects, McqQuestionRepository questions, McqAttemptRepository attempts,
                          CodingProblemRepository problems, CodingSubmissionRepository submissions) {
        this.subjects = subjects;
        this.questions = questions;
        this.attempts = attempts;
        this.problems = problems;
        this.submissions = submissions;
    }

    /** All subjects of a type, with item counts and the given user's progress. */
    @Transactional(readOnly = true)
    public List<SubjectResponse> list(SubjectType type, Long userId) {
        Map<Long, Long> counts = toMap(type == SubjectType.MCQ ? questions.countPerSubject() : problems.countPerSubject());
        Map<Long, Object[]> mcqStats = new HashMap<>();
        Map<Long, Long> solved = Map.of();
        if (type == SubjectType.MCQ) {
            attempts.statsForUser(userId).forEach(r -> mcqStats.put((Long) r[0], r));
        } else {
            solved = toMap(submissions.solvedPerSubject(userId));
        }
        Map<Long, Long> solvedFinal = solved;
        return subjects.findByTypeOrderByNameAsc(type).stream().map(s -> {
            Object[] st = mcqStats.get(s.getId());
            return new SubjectResponse(s.getId(), s.getName(), s.getDescription(), s.getType(),
                    counts.getOrDefault(s.getId(), 0L),
                    st == null ? 0 : ((Number) st[2]).longValue(),
                    st == null ? null : ((Number) st[1]).longValue(),
                    solvedFinal.getOrDefault(s.getId(), 0L));
        }).toList();
    }

    @Transactional(readOnly = true)
    public SubjectResponse get(Long id) {
        Subject s = find(id);
        return SubjectResponse.of(s, itemCount(s));
    }

    @Transactional
    public SubjectResponse create(SubjectRequest req) {
        String name = req.name().strip();
        if (subjects.existsByNameIgnoreCaseAndType(name, req.type())) {
            throw new IllegalArgumentException("A subject with this name already exists");
        }
        Subject s = subjects.save(new Subject(name, blankToNull(req.description()), req.type()));
        return SubjectResponse.of(s, 0);
    }

    @Transactional
    public SubjectResponse update(Long id, SubjectRequest req) {
        Subject s = find(id);
        String name = req.name().strip();
        if (!s.getName().equalsIgnoreCase(name) && subjects.existsByNameIgnoreCaseAndType(name, s.getType())) {
            throw new IllegalArgumentException("A subject with this name already exists");
        }
        s.setName(name);
        s.setDescription(blankToNull(req.description()));
        return SubjectResponse.of(s, itemCount(s));
    }

    /** Questions, problems, attempts and submissions are removed by ON DELETE CASCADE. */
    @Transactional
    public void delete(Long id) {
        subjects.delete(find(id));
    }

    /** Loads a subject and checks its type, so MCQ ids can't be used on coding endpoints and vice versa. */
    public Subject require(Long id, SubjectType type) {
        Subject s = find(id);
        if (s.getType() != type) {
            throw new NotFoundException(type == SubjectType.MCQ ? "Subject not found" : "Topic not found");
        }
        return s;
    }

    private Subject find(Long id) {
        return subjects.findById(id).orElseThrow(() -> new NotFoundException("Subject not found"));
    }

    private long itemCount(Subject s) {
        return s.getType() == SubjectType.MCQ ? questions.countBySubjectId(s.getId()) : problems.countBySubjectId(s.getId());
    }

    private static Map<Long, Long> toMap(List<Object[]> rows) {
        Map<Long, Long> m = new HashMap<>();
        rows.forEach(r -> m.put((Long) r[0], ((Number) r[1]).longValue()));
        return m;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
