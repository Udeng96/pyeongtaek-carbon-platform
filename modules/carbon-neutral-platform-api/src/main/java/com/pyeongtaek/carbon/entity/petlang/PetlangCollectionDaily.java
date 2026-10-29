package com.pyeongtaek.carbon.entity.petlang;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "petlang_collection_daily", schema = "g4")
@IdClass(PetlangCollectionDailyId.class)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class PetlangCollectionDaily {

    @Id
    @Column(name = "machine_code", length = 50)
    private String machineCode;

    @Id
    @Column(name = "collection_date")
    private LocalDate collectionDate;

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity;

    @Column(name = "total_weight", nullable = false)
    private Integer totalWeight;

    @Column(name = "carbon_reduction_tco2eq", insertable = false, updatable = false)
    private java.math.BigDecimal carbonReductionTco2eq;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
