package com.pyeongtaek.carbon.entity.bems;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bems_stat_monthly", schema = "g1",
        uniqueConstraints = @UniqueConstraint(columnNames = {"complex_code", "val_date", "stat_type"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class BemsStatMonthly {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "complex_code", length = 20, nullable = false)
    private String complexCode;

    @Column(name = "val_date", length = 6, nullable = false)
    private String valDate;

    @Column(name = "stat_type", length = 20, nullable = false)
    private String statType;

    @Column(precision = 20, scale = 6)
    private BigDecimal val;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
