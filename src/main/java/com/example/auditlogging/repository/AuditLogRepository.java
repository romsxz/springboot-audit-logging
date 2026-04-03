package com.example.auditlogging.repository;

import com.example.auditlogging.entity.AuditLog;
import com.example.auditlogging.enums.AuditAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByEntityIdAndEntityNameOrderByChangedAtDesc(Long entityId, String entityName);

    List<AuditLog> findByChangedByOrderByChangedAtDesc(String changedBy);

    List<AuditLog> findByActionOrderByChangedAtDesc(AuditAction action);

    List<AuditLog> findAllByOrderByChangedAtDesc();
}
