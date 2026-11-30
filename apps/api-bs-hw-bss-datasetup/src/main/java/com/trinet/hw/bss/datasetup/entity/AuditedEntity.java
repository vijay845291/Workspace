package com.trinet.hw.bss.datasetup.entity;

import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import java.time.LocalDateTime;
import lombok.Getter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** created_by / created_at / updated_by / updated_at, filled by Spring Data auditing. */
@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class AuditedEntity {
    @CreatedBy private String createdBy;
    @CreatedDate private LocalDateTime createdAt;
    @LastModifiedBy private String updatedBy;
    @LastModifiedDate private LocalDateTime updatedAt;
}
