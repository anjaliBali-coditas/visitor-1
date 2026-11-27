package com.coditas.visitor.audit;

import org.springframework.stereotype.Service;

/** Records who did what (check-in, time edits, cancellations, ...). Runs inside the caller's transaction. */
@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public void log(Long actorId, String action, String entityType, Long entityId, String details) {
        repository.save(new AuditLog(actorId, action, entityType, entityId, details));
    }
}
