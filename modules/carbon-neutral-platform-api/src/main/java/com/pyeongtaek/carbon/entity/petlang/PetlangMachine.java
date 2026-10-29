package com.pyeongtaek.carbon.entity.petlang;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "petlang_machine", schema = "g4")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class PetlangMachine {

    @Id
    @Column(name = "machine_code", length = 20)
    private String machineCode;

    @Column(length = 100, nullable = false)
    private String name;

    @Column(length = 200)
    private String location;

    @Column(nullable = false)
    private Double latitude;

    @Column(nullable = false)
    private Double longitude;

    @Column(name = "installation_date")
    private LocalDate installationDate;

    @Column(name = "removal_date")
    private LocalDate removalDate;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}