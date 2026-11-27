package com.coditas.visitor.candidate;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.coditas.visitor.audit.AuditService;
import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.interview.InterviewDtos.InterviewResponse;
import com.coditas.visitor.interview.InterviewService;
import com.coditas.visitor.security.CurrentUser;
import com.coditas.visitor.user.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Candidate records - managed by the TA team. */
@RestController
@RequestMapping("/api/candidates")
@PreAuthorize("hasRole('TA')")
public class CandidateController {

    public record CandidateRequest(
            @NotBlank @Size(max = 120) String fullName,
            @NotBlank @Email @Size(max = 160) String email,
            @Pattern(regexp = "^$|^[+0-9][0-9 \\-]{6,19}$", message = "Invalid phone number") String phone,
            @Size(max = 500) String resumeUrl,
            @Size(max = 2000) String notes) {}

    public record CandidateResponse(Long id, String fullName, String email, String phone, String resumeUrl,
                                    String notes, Instant createdAt) {
        static CandidateResponse from(Candidate c) {
            return new CandidateResponse(c.getId(), c.getFullName(), c.getEmail(), c.getPhone(), c.getResumeUrl(),
                    c.getNotes(), c.getCreatedAt());
        }
    }

    private final CandidateRepository repository;
    private final UserRepository users;
    private final InterviewService interviewService;
    private final AuditService audit;

    public CandidateController(CandidateRepository repository, UserRepository users,
                               InterviewService interviewService, AuditService audit) {
        this.repository = repository;
        this.users = users;
        this.interviewService = interviewService;
        this.audit = audit;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<CandidateResponse> list(@RequestParam(required = false) String q,
                                        @RequestParam(defaultValue = "100") int limit) {
        PageRequest page = PageRequest.of(0, Math.clamp(limit, 1, 500));
        List<Candidate> result = q == null || q.isBlank()
                ? repository.findAllByOrderByCreatedAtDesc(page)
                : repository.search(q.trim(), page);
        return result.stream().map(CandidateResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public CandidateResponse get(@PathVariable Long id) {
        return CandidateResponse.from(find(id));
    }

    @GetMapping("/{id}/interviews")
    public List<InterviewResponse> interviews(@PathVariable Long id) {
        return interviewService.forCandidate(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public CandidateResponse create(@Valid @RequestBody CandidateRequest req) {
        Candidate c = new Candidate(req.fullName().trim(), req.email().trim().toLowerCase(), trim(req.phone()),
                trim(req.resumeUrl()), trim(req.notes()), users.getReferenceById(CurrentUser.id()));
        c = repository.save(c);
        audit.log(CurrentUser.id(), "CANDIDATE_CREATED", "CANDIDATE", c.getId(), c.getEmail());
        return CandidateResponse.from(c);
    }

    @PutMapping("/{id}")
    @Transactional
    public CandidateResponse update(@PathVariable Long id, @Valid @RequestBody CandidateRequest req) {
        Candidate c = find(id);
        c.setFullName(req.fullName().trim());
        c.setEmail(req.email().trim().toLowerCase());
        c.setPhone(trim(req.phone()));
        c.setResumeUrl(trim(req.resumeUrl()));
        c.setNotes(trim(req.notes()));
        audit.log(CurrentUser.id(), "CANDIDATE_UPDATED", "CANDIDATE", id, c.getEmail());
        return CandidateResponse.from(c);
    }

    private Candidate find(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Candidate"));
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
