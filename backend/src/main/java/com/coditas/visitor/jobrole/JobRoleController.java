package com.coditas.visitor.jobrole;

import java.time.Instant;
import java.util.List;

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
import com.coditas.visitor.security.CurrentUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Job roles and their allotted interview time. Anyone logged in can read; only TA can change. */
@RestController
@RequestMapping("/api/job-roles")
public class JobRoleController {

    public record JobRoleRequest(
            @NotBlank @Size(max = 120) String title,
            @Size(max = 120) String department,
            @NotNull @Min(value = 5, message = "Minimum 5 minutes") @Max(value = 480, message = "Maximum 480 minutes") Integer slotMinutes,
            @Size(max = 1000) String description,
            Boolean active) {}

    public record JobRoleResponse(Long id, String title, String department, int slotMinutes, String description,
                                  boolean active, Instant updatedAt) {
        static JobRoleResponse from(JobRole r) {
            return new JobRoleResponse(r.getId(), r.getTitle(), r.getDepartment(), r.getSlotMinutes(),
                    r.getDescription(), r.isActive(), r.getUpdatedAt());
        }
    }

    private final JobRoleRepository repository;
    private final AuditService audit;

    public JobRoleController(JobRoleRepository repository, AuditService audit) {
        this.repository = repository;
        this.audit = audit;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<JobRoleResponse> list(@RequestParam(defaultValue = "false") boolean activeOnly) {
        List<JobRole> roles = activeOnly ? repository.findByActiveTrueOrderByTitleAsc() : repository.findAllByOrderByTitleAsc();
        return roles.stream().map(JobRoleResponse::from).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public JobRoleResponse get(@PathVariable Long id) {
        return JobRoleResponse.from(find(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('TA')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public JobRoleResponse create(@Valid @RequestBody JobRoleRequest req) {
        if (repository.existsByTitleIgnoreCase(req.title().trim())) {
            throw ApiException.conflict("A job role with this title already exists");
        }
        JobRole role = new JobRole(req.title().trim(), trim(req.department()), req.slotMinutes(), trim(req.description()));
        if (req.active() != null) {
            role.setActive(req.active());
        }
        role = repository.save(role);
        audit.log(CurrentUser.id(), "JOB_ROLE_CREATED", "JOB_ROLE", role.getId(),
                role.getTitle() + " slot=" + role.getSlotMinutes() + "m");
        return JobRoleResponse.from(role);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('TA')")
    @Transactional
    public JobRoleResponse update(@PathVariable Long id, @Valid @RequestBody JobRoleRequest req) {
        JobRole role = find(id);
        String title = req.title().trim();
        if (!role.getTitle().equalsIgnoreCase(title) && repository.existsByTitleIgnoreCase(title)) {
            throw ApiException.conflict("A job role with this title already exists");
        }
        role.setTitle(title);
        role.setDepartment(trim(req.department()));
        role.setSlotMinutes(req.slotMinutes());
        role.setDescription(trim(req.description()));
        if (req.active() != null) {
            role.setActive(req.active());
        }
        audit.log(CurrentUser.id(), "JOB_ROLE_UPDATED", "JOB_ROLE", id,
                title + " slot=" + req.slotMinutes() + "m active=" + role.isActive());
        return JobRoleResponse.from(role);
    }

    private JobRole find(Long id) {
        return repository.findById(id).orElseThrow(() -> ApiException.notFound("Job role"));
    }

    private static String trim(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
