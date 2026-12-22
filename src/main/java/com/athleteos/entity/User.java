package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "full_name", length = 120)
    private String fullName;
    public String getFullName() { return fullName; }
    public void setFullName(String value) { this.fullName = value; }

    @Column(name = "email", length = 254)
    private String email;
    public String getEmail() { return email; }
    public void setEmail(String value) { this.email = value; }

    @Column(name = "password_hash", length = 255)
    private String passwordHash;
    @com.fasterxml.jackson.annotation.JsonIgnore
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String value) { this.passwordHash = value; }

    @Column(name = "enabled")
    private boolean enabled = true;
    public boolean getEnabled() { return enabled; }
    public void setEnabled(boolean value) { this.enabled = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    @ManyToMany
    @JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"), inverseJoinColumns = @JoinColumn(name = "role_id"))
    private java.util.Set<Role> roles = new java.util.HashSet<>();
    public java.util.Set<Role> getRoles() { return roles; }
    public void setRoles(java.util.Set<Role> roles) { this.roles = roles; }
}
