package com.athleteos.service;

import com.athleteos.entity.AuditLog;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.repository.AuditLogRepository;
import com.athleteos.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final AuditLogRepository auditLogs;
    private final UserRepository users;

    public AuditLogService(AuditLogRepository auditLogs, UserRepository users) {
        this.auditLogs = auditLogs;
        this.users = users;
    }

    @Transactional
    public void record(Long userId, String action, String resourceType, Long resourceId, AuditOutcome outcome) {
        AuditLog entry = new AuditLog();
        entry.setUserId(userId);
        entry.setAction(truncate(action, 100));
        entry.setResourceType(truncate(resourceType, 100));
        entry.setResourceId(resourceId);
        entry.setOutcome(outcome);
        auditLogs.save(entry);
    }

    public void recordSafely(Long userId, String action, String resourceType, Long resourceId, AuditOutcome outcome) {
        try {
            record(userId, action, resourceType, resourceId, outcome);
        } catch (Exception ex) {
            log.warn("Failed to persist audit log for action {}: {}", action, ex.getMessage());
        }
    }

    public void recordByEmailSafely(String email, String action, String resourceType, Long resourceId, AuditOutcome outcome) {
        try {
            Long userId = users.findByEmailIgnoreCase(email).map(u -> u.getId()).orElse(null);
            record(userId, action, resourceType, resourceId, outcome);
        } catch (Exception ex) {
            log.warn("Failed to persist audit log for action {}: {}", action, ex.getMessage());
        }
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
