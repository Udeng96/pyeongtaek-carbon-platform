package com.pyeongtaek.carbon.entity.petlang;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 수거로봇 대장. 로봇당 1행, 받을 때마다 덮어쓴다. 위치 이력은 쌓지 않는다.
 *
 * <p>대장을 따로 두는 이유는 데이터가 오래 수신되지 않은 로봇이 외부 응답 목록에서
 * 빠지기 때문이다. 저장하지 않으면 그 로봇이 화면에서 통째로 사라진다.
 */
@Entity
@Table(name = "review_only_robot", schema = "review_only")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class PetlangRobot {

    @Id
    @Column(name = "robot_code", length = 50)
    private String robotCode;

    /** 마지막으로 받은 위치. 위치를 받지 못한 로봇은 null 이다. */
    private Double latitude;

    private Double longitude;

    @Column(name = "robot_status", length = 20)
    private String robotStatus;

    private Integer battery;

    private Boolean charging;

    private Boolean docked;

    /** 페트랑이 준 갱신 시각. 오래되면 위치가 현재가 아니다. */
    @Column(name = "reported_at")
    private LocalDateTime reportedAt;

    /** 우리가 받은 시각. 오래되면 페트랑 목록에서 빠진 로봇이다. */
    @Column(name = "synced_at", nullable = false)
    private LocalDateTime syncedAt;
}
