package com.pyeongtaek.carbon.entity.krems;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "krems_stat_monthly", schema = "g1",
        uniqueConstraints = @UniqueConstraint(columnNames = {"plant_seq", "sum_dt"}))
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class KremsStatMonthly {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plant_seq", nullable = false)
    private Integer plantSeq;

    @Column(name = "modem_seq")
    private Integer modemSeq;

    @Column(name = "cid_seq")
    private Integer cidSeq;

    @Column(name = "sum_dt", nullable = false)
    private LocalDateTime sumDt;

    @Column(name = "phase_type", length = 5)
    private String phaseType;

    @Column(name = "pow_gen", precision = 16, scale = 4)
    private BigDecimal powGen;

    @Column(name = "pow_accum_gen", precision = 20, scale = 4)
    private BigDecimal powAccumGen;

    @Column(name = "pv_volt", precision = 10, scale = 4)
    private BigDecimal pvVolt;

    @Column(name = "pv_ampe", precision = 10, scale = 4)
    private BigDecimal pvAmpe;

    @Column(name = "pv_pow", precision = 14, scale = 4)
    private BigDecimal pvPow;

    @Column(name = "cur_pow", precision = 14, scale = 4)
    private BigDecimal curPow;

    @Column(precision = 8, scale = 4)
    private BigDecimal factor;

    @Column(precision = 8, scale = 4)
    private BigDecimal frequency;

    @Column(name = "out_volt", precision = 10, scale = 4)
    private BigDecimal outVolt;

    @Column(name = "out_ampe", precision = 10, scale = 4)
    private BigDecimal outAmpe;

    @Column(name = "line_volt_rs", precision = 10, scale = 4)
    private BigDecimal lineVoltRs;

    @Column(name = "line_volt_st", precision = 10, scale = 4)
    private BigDecimal lineVoltSt;

    @Column(name = "line_volt_tr", precision = 10, scale = 4)
    private BigDecimal lineVoltTr;

    @Column(name = "line_amp_r", precision = 10, scale = 4)
    private BigDecimal lineAmpR;

    @Column(name = "line_amp_s", precision = 10, scale = 4)
    private BigDecimal lineAmpS;

    @Column(name = "line_amp_t", precision = 10, scale = 4)
    private BigDecimal lineAmpT;

    @Column(name = "cr_dt")
    private LocalDateTime crDt;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
