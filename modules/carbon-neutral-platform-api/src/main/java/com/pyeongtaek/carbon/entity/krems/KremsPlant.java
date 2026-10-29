package com.pyeongtaek.carbon.entity.krems;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "krems_plant", schema = "g1")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class KremsPlant {

    @Id
    @Column(name = "plant_seq")
    private Integer plantSeq;

    @Column(name = "plant_nm", length = 200)
    private String plantNm;

    @Column(length = 200)
    private String addr;

    @Column(name = "addr_detail", length = 300)
    private String addrDetail;

    @Column(precision = 12, scale = 8)
    private BigDecimal latitude;

    @Column(precision = 12, scale = 8)
    private BigDecimal longitude;

    @Column(length = 200)
    private String email;

    @Column(name = "plan_no", length = 50)
    private String planNo;

    @Column(name = "energy_src", length = 20)
    private String energySrc;

    @Column(name = "energy_type", length = 20)
    private String energyType;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
