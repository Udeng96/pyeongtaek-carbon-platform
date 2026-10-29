package com.pyeongtaek.carbon.entity.bems;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bems_complex", schema = "g1")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class BemsComplex {

    @Id
    @Column(name = "complex_code", length = 20)
    private String complexCode;

    @Column(length = 200)
    private String name;

    @Column(length = 500)
    private String addr;

    @Column(precision = 18, scale = 14)
    private BigDecimal lat;

    @Column(precision = 18, scale = 14)
    private BigDecimal lon;

    @Column(precision = 12, scale = 2)
    private BigDecimal area;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
