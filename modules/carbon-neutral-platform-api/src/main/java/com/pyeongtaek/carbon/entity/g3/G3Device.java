package com.pyeongtaek.carbon.entity.g3;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "g3_device", schema = "g3")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class G3Device {

    @Id
    @Column(name = "dvc_pk_id", length = 64)
    private String dvcPkId;

    @Column(name = "dvc_nm", length = 100)
    private String dvcNm;

    @Column(name = "model_id", length = 50)
    private String modelId;

    @Column(name = "dvc_st", length = 10)
    private String dvcSt;

    @Column(name = "dvc_use_yn", length = 2)
    private String dvcUseYn;

    @Column(name = "last_active_time", length = 30)
    private String lastActiveTime;

    @Column(name = "coordx")
    private Double coordx;

    @Column(name = "coordy")
    private Double coordy;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;
}
