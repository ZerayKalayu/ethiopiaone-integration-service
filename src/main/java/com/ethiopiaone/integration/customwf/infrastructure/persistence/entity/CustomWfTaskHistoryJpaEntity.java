package com.ethiopiaone.integration.customwf.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "custom_wf_task_history")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CustomWfTaskHistoryJpaEntity {

    @Id
    @Column(name = "history_id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "instance_key", nullable = false, length = 64)
    private String instanceKey;

    @Column(name = "element_id", nullable = false, length = 255)
    private String elementId;

    @Column(name = "task_name", length = 255)
    private String taskName;

    @Column(name = "business_key", length = 255)
    private String businessKey;

    @Column(name = "form_key", length = 255)
    private String formKey;

    @Column(name = "completed_by", nullable = false, length = 100)
    private String completedBy;

    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "variables", nullable = false)
    private Map<String, Object> variables;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;
}
