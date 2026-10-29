package com.pyeongtaek.carbon.entity.petlang;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "petlang_machine_status", schema = "g4")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class PetlangMachineStatus {

    @Id
    @Column(name = "machine_code", length = 20)
    private String machineCode;

    @Column(name = "is_operational", nullable = false)
    private Boolean isOperational;

    @Column(name = "is_full", nullable = false)
    private Boolean isFull;

    @Column(name = "is_error", nullable = false)
    private Boolean isError;

    @Column(name = "current_load_rate")
    private Integer currentLoadRate;

    @Column(name = "last_status_at")
    private LocalDateTime lastStatusAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
