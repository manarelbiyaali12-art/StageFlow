package dev.stageflow.admin;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    /** Joins the caller's transaction: if the business action rolls back, so does its audit line. */
    @Transactional(propagation = Propagation.REQUIRED)
    public void log(Long actorId, String action, String targetType, Long targetId, String details) {
        repository.save(new AuditLog(actorId, action, targetType, targetId, details));
    }
}
