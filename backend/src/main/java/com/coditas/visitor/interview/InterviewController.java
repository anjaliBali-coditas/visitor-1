package com.coditas.visitor.interview;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.coditas.visitor.interview.InterviewDtos.CancelRequest;
import com.coditas.visitor.interview.InterviewDtos.DaySummary;
import com.coditas.visitor.interview.InterviewDtos.InterviewResponse;
import com.coditas.visitor.interview.InterviewDtos.RescheduleRequest;
import com.coditas.visitor.interview.InterviewDtos.ScheduleRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/interviews")
public class InterviewController {

    private final InterviewService service;

    public InterviewController(InterviewService service) {
        this.service = service;
    }

    /** TA / Reception: all interviews; Interviewer: only their own. Dates default to today. */
    @GetMapping
    public List<InterviewResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) InterviewStatus status,
            @RequestParam(required = false) Long interviewerId,
            @RequestParam(required = false) String q) {
        return service.list(from, to, status, interviewerId, q);
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('TA','RECEPTION')")
    public DaySummary summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.summary(date);
    }

    @GetMapping("/{id}")
    public InterviewResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    /** Reception looks up the candidate by the interview id they show (typed or scanned from QR). */
    @GetMapping("/code/{code}")
    public InterviewResponse getByCode(@PathVariable String code) {
        return service.getByCode(code);
    }

    @PostMapping
    @PreAuthorize("hasRole('TA')")
    @ResponseStatus(HttpStatus.CREATED)
    public InterviewResponse schedule(@Valid @RequestBody ScheduleRequest req) {
        return service.schedule(req);
    }

    @PutMapping("/{id}/reschedule")
    @PreAuthorize("hasRole('TA')")
    public InterviewResponse reschedule(@PathVariable Long id, @Valid @RequestBody RescheduleRequest req) {
        return service.reschedule(id, req);
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('TA')")
    public InterviewResponse cancel(@PathVariable Long id, @Valid @RequestBody(required = false) CancelRequest req) {
        return service.cancel(id, req == null ? null : req.reason());
    }

    @PostMapping("/{id}/no-show")
    @PreAuthorize("hasAnyRole('TA','RECEPTION')")
    public InterviewResponse noShow(@PathVariable Long id) {
        return service.markNoShow(id);
    }

    @PostMapping("/{id}/resend-invite")
    @PreAuthorize("hasRole('TA')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendInvite(@PathVariable Long id) {
        service.resendInvite(id);
    }
}
