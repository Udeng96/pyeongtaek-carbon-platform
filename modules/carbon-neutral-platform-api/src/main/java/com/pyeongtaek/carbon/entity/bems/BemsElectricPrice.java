package com.pyeongtaek.carbon.entity.bems;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bems_electric_price", schema = "g1")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class BemsElectricPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 10)
    private String type;

    @Column(length = 20)
    private String power;

    @Column(length = 10)
    private String volt;

    @Column(name = "select_type", length = 20)
    private String selectType;

    @Column(length = 5)
    private String season;

    private Integer section;

    private Integer level;

    @Column(name = "default_price", precision = 12, scale = 2)
    private BigDecimal defaultPrice;

    @Column(name = "unit_cost", precision = 12, scale = 4)
    private BigDecimal unitCost;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
