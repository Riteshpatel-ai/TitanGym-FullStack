package com.titangym.ecommerce.repository;

import com.titangym.ecommerce.model.DataMigrationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface DataMigrationRepository extends JpaRepository<DataMigrationEntity, String> {

    /**
     * Plain insert (never an upsert or merge): when another instance already holds this id, the primary key makes it
     * fail with a DataIntegrityViolationException, which is the "already applied" signal.
     */
    @Modifying
    @Query(value = "insert into data_migrations (id, applied_at) values (:id, :appliedAt)", nativeQuery = true)
    int insertMarker(@Param("id") String id, @Param("appliedAt") Instant appliedAt);
}
