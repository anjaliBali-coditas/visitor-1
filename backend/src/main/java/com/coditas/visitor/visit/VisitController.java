package com.coditas.visitor.visit;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.Resource;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.coditas.visitor.visit.VisitDtos.CheckInForm;
import com.coditas.visitor.visit.VisitDtos.CheckOutRequest;
import com.coditas.visitor.visit.VisitDtos.ExtendRequest;
import com.coditas.visitor.visit.VisitDtos.UpdateTimesRequest;
import com.coditas.visitor.visit.VisitDtos.VisitResponse;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/visits")
public class VisitController {

    private final VisitService service;

    public VisitController(VisitService service) {
        this.service = service;
    }

    /** Reception: verify + photo + check in. multipart/form-data with a "photo" file part and the form fields. */
    @PostMapping(value = "/check-in", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('RECEPTION')")
    @ResponseStatus(HttpStatus.CREATED)
    public VisitResponse checkIn(@Valid @ModelAttribute CheckInForm form, @RequestPart("photo") MultipartFile photo) {
        return service.checkIn(form, photo);
    }

    @PostMapping("/{id}/check-out")
    @PreAuthorize("hasRole('RECEPTION')")
    public VisitResponse checkOut(@PathVariable Long id, @Valid @RequestBody(required = false) CheckOutRequest req) {
        return service.checkOut(id, req);
    }

    /** Reception: correct the recorded check-in / check-out time or the allotted minutes. */
    @PutMapping("/{id}/times")
    @PreAuthorize("hasRole('RECEPTION')")
    public VisitResponse updateTimes(@PathVariable Long id, @Valid @RequestBody UpdateTimesRequest req) {
        return service.updateTimes(id, req);
    }

    /** Reception, or the assigned interviewer, gives extra time. */
    @PostMapping("/{id}/extend")
    @PreAuthorize("hasAnyRole('RECEPTION','INTERVIEWER','TA')")
    public VisitResponse extend(@PathVariable Long id, @Valid @RequestBody ExtendRequest req) {
        return service.extend(id, req.minutes());
    }

    /** Assigned interviewer acknowledges the overrun alert. */
    @PostMapping("/{id}/acknowledge")
    public VisitResponse acknowledge(@PathVariable Long id) {
        return service.acknowledge(id);
    }

    /** Candidates currently inside the office (live reception board). */
    @GetMapping("/active")
    @PreAuthorize("hasAnyRole('TA','RECEPTION')")
    public List<VisitResponse> active() {
        return service.active();
    }

    /** Visit log by check-in date (defaults to today). */
    @GetMapping
    @PreAuthorize("hasAnyRole('TA','RECEPTION')")
    public List<VisitResponse> history(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.history(from, to);
    }

    @GetMapping("/{id}")
    public VisitResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/photo")
    public ResponseEntity<Resource> photo(@PathVariable Long id) {
        VisitService.PhotoFile file = service.photo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .cacheControl(CacheControl.noStore())
                .body(file.resource());
    }
}
