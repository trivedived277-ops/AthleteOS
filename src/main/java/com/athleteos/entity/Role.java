package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "roles")
public class Role {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }

    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "name", nullable = false, unique = true, length = 30)
    private RoleName name;
    public RoleName getName() { return name; }
    public void setName(RoleName value) { this.name = value; }

}
