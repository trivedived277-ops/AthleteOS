package com.athleteos.repository;

import com.athleteos.entity.AuditLog;
import com.athleteos.enums.AuditOutcome;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findTop100ByOrderByCreatedAtDescIdDesc();
    List<AuditLog> findTop100ByOutcomeOrderByCreatedAtDescIdDesc(AuditOutcome outcome);
    List<AuditLog> findTop100ByActionContainingIgnoreCaseOrderByCreatedAtDescIdDesc(String action);
    List<AuditLog> findTop100ByOutcomeAndActionContainingIgnoreCaseOrderByCreatedAtDescIdDesc(AuditOutcome outcome, String action);
}
