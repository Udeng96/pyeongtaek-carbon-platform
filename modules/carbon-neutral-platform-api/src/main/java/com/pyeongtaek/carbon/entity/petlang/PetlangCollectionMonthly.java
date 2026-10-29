package com.pyeongtaek.carbon.entity.petlang;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "petlang_collection_monthly", schema = "g4")
@IdClass(PetlangCollectionMonthlyId.class)
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class PetlangCollectionMonthly {

    @Id
    @Column(name = "machine_code", length = 50)
    private String machineCode;

    @Id
    @Column(name = "collection_year_month", length = 6)
    private String collectionYearMonth;  // 예: "202509"

    @Column(name = "total_quantity", nullable = false)
    private Integer totalQuantity;

    @Column(name = "total_weight", nullable = false)
    private Integer totalWeight;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
