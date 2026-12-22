package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "audit_logs")
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "user_id")
    private Long userId;
    public Long getUserId() { return userId; }
    public void setUserId(Long value) { this.userId = value; }

    @Column(name = "action", length = 100)
    private String action;
    public String getAction() { return action; }
    public void setAction(String value) { this.action = value; }

    @Column(name = "resource_type", length = 100)
    private String resourceType;
    public String getResourceType() { return resourceType; }
    public void setResourceType(String value) { this.resourceType = value; }

    @Column(name = "resource_id")
    private Long resourceId;
    public Long getResourceId() { return resourceId; }
    public void setResourceId(Long value) { this.resourceId = value; }


    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "outcome", length = 20)
    private AuditOutcome outcome;
    public AuditOutcome getOutcome() { return outcome; }
    public void setOutcome(AuditOutcome value) { this.outcome = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
