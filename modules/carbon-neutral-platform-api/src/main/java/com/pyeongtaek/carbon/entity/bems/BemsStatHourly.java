package com.pyeongtaek.carbon.entity.bems;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bems_stat_hourly", schema = "g1",
        uniqueConstraints = @UniqueConstraint(columnNames = {"complex_code", "val_date", "stat_type"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class BemsStatHourly {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "complex_code", length = 20, nullable = false)
    private String complexCode;

    @Column(name = "val_date", length = 8, nullable = false)
    private String valDate;

    @Column(name = "stat_type", length = 20, nullable = false)
    private String statType;

    @Column(name = "val_0",  precision = 16, scale = 4) private BigDecimal val0;
    @Column(name = "val_1",  precision = 16, scale = 4) private BigDecimal val1;
    @Column(name = "val_2",  precision = 16, scale = 4) private BigDecimal val2;
    @Column(name = "val_3",  precision = 16, scale = 4) private BigDecimal val3;
    @Column(name = "val_4",  precision = 16, scale = 4) private BigDecimal val4;
    @Column(name = "val_5",  precision = 16, scale = 4) private BigDecimal val5;
    @Column(name = "val_6",  precision = 16, scale = 4) private BigDecimal val6;
    @Column(name = "val_7",  precision = 16, scale = 4) private BigDecimal val7;
    @Column(name = "val_8",  precision = 16, scale = 4) private BigDecimal val8;
    @Column(name = "val_9",  precision = 16, scale = 4) private BigDecimal val9;
    @Column(name = "val_10", precision = 16, scale = 4) private BigDecimal val10;
    @Column(name = "val_11", precision = 16, scale = 4) private BigDecimal val11;
    @Column(name = "val_12", precision = 16, scale = 4) private BigDecimal val12;
    @Column(name = "val_13", precision = 16, scale = 4) private BigDecimal val13;
    @Column(name = "val_14", precision = 16, scale = 4) private BigDecimal val14;
    @Column(name = "val_15", precision = 16, scale = 4) private BigDecimal val15;
    @Column(name = "val_16", precision = 16, scale = 4) private BigDecimal val16;
    @Column(name = "val_17", precision = 16, scale = 4) private BigDecimal val17;
    @Column(name = "val_18", precision = 16, scale = 4) private BigDecimal val18;
    @Column(name = "val_19", precision = 16, scale = 4) private BigDecimal val19;
    @Column(name = "val_20", precision = 16, scale = 4) private BigDecimal val20;
    @Column(name = "val_21", precision = 16, scale = 4) private BigDecimal val21;
    @Column(name = "val_22", precision = 16, scale = 4) private BigDecimal val22;
    @Column(name = "val_23", precision = 16, scale = 4) private BigDecimal val23;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
