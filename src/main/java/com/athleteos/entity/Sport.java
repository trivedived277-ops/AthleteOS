package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "sports")
public class Sport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "name", length = 100)
    private String name;
    public String getName() { return name; }
    public void setName(String value) { this.name = value; }

    @Column(name = "description", length = 500)
    private String description;
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
