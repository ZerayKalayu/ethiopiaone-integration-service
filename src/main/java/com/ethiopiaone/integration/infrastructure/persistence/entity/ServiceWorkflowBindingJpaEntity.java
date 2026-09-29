package com.ethiopiaone.integration.infrastructure.persistence.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(
        name = "service_workflow_binding",
        indexes = {
                @Index(name = "idx_service_workflow_binding_category",
                        columnList = "service_category"),
                @Index(name = "idx_swb_package",
                        columnList = "package_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceWorkflowBindingJpaEntity {

    @Id
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "service_id", nullable = false, unique = true)
    private UUID serviceId;

    @Column(name = "service_name", length = 255)
    private String serviceName;

    @Column(name = "service_category", length = 100)
    private String serviceCategory;

    @Column(name = "bpmn_process_id", nullable = false, length = 255)
    private String bpmnProcessId;

    @Column(name = "process_definition_key")
    private Long processDefinitionKey;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "lifecycle_status", nullable = false, length = 20)
    private String lifecycleStatus;

    @Column(name = "package_id")
    private Long packageId;

    @Column(name = "service_type", length = 50)
    private String serviceType;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false, nullable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
