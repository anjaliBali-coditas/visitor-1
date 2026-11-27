package com.coditas.visitor.publicapi;

import java.time.Instant;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.coditas.visitor.common.ApiException;
import com.coditas.visitor.interview.Interview;
import com.coditas.visitor.interview.InterviewRepository;
import com.coditas.visitor.interview.InterviewStatus;
import com.coditas.visitor.qr.QrCodeService;
import com.coditas.visitor.visit.Visit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/**
 * Candidate access (no login). A candidate opens their personal link from the invite email
 * (/candidate/{token}) or looks the interview up with interview id + email.
 */
@RestController
@RequestMapping("/api/public/interviews")
public class PublicInterviewController {

    public record LookupRequest(@NotBlank String code, @NotBlank String email) {}

    public record CandidateView(String accessToken, String code, InterviewStatus status, String candidateName,
                                String jobRoleTitle, Instant scheduledStart, Instant scheduledEnd, String location,
                                String interviewerName, Instant checkInTime, Instant expectedCheckOutTime,
                                Instant checkOutTime) {
        static CandidateView from(Interview i) {
            Visit v = i.getVisit();
            return new CandidateView(i.getAccessToken(), i.getCode(), i.getStatus(), i.getCandidate().getFullName(),
                    i.getJobRole().getTitle(), i.getScheduledStart(), i.getScheduledEnd(), i.getLocation(),
                    i.getInterviewer().getFullName(),
                    v == null ? null : v.getCheckInTime(),
                    v == null ? null : v.getExpectedCheckOutTime(),
                    v == null ? null : v.getCheckOutTime());
        }
    }

    private final InterviewRepository interviews;
    private final QrCodeService qr;

    public PublicInterviewController(InterviewRepository interviews, QrCodeService qr) {
        this.interviews = interviews;
        this.qr = qr;
    }

    @GetMapping("/{token}")
    @Transactional(readOnly = true)
    public CandidateView byToken(@PathVariable String token) {
        return CandidateView.from(findByToken(token));
    }

    /** Both the interview id and the candidate's email must match. */
    @PostMapping("/lookup")
    @Transactional(readOnly = true)
    public CandidateView lookup(@Valid @RequestBody LookupRequest req) {
        return interviews.findByCodeIgnoreCase(req.code().trim())
                .filter(i -> i.getCandidate().getEmail().equalsIgnoreCase(req.email().trim()))
                .map(CandidateView::from)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                        "No interview matches this Interview ID and email"));
    }

    /** QR code (PNG) of the interview id - shown on the candidate page for reception to scan. */
    @GetMapping(value = "/{token}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> qrCode(@PathVariable String token) {
        Interview i = findByToken(token);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(qr.png(i.getCode(), 300));
    }

    private Interview findByToken(String token) {
        if (token == null || token.length() != 64) {
            throw ApiException.notFound("Interview");
        }
        return interviews.findByAccessToken(token).orElseThrow(() -> ApiException.notFound("Interview"));
    }
}
