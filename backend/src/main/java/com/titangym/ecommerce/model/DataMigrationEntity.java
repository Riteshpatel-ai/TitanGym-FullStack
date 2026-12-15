package com.titangym.ecommerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * One row per one-time data change that has been applied (for example the D5 price conversion). The primary key is
 * the guard: a second insert of the same id fails, so a change can never be applied twice.
 */
@Entity
@Table(name = "data_migrations")
public class DataMigrationEntity {

    @Id
    @Column(name = "id", length = 100, nullable = false)
    private String id;

    @Column(name = "applied_at", nullable = false)
    private Instant appliedAt;

    protected DataMigrationEntity() {
    }

    public String getId() {
        return id;
    }

    public Instant getAppliedAt() {
        return appliedAt;
    }
}
