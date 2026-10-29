package com.pyeongtaek.reward.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * IF-G6CP-G4-R001 액세스 토큰 발급 이력. 발급 실패도 남긴다.
 * 토큰 검증은 JWT 자체로 하므로 이 테이블은 조회하지 않는다.
 */
@Entity
@Table(name = "token_issue_log", schema = "reward")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class TokenIssueLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Long logId;

    /** 명세는 10자지만, 초과해서 받은 값도 그대로 기록하려고 넓게 잡는다. */
    @Column(name = "user_id", length = 50)
    private String userId;

    @Column(name = "token", length = 128)
    private String token;

    @Column(name = "issued_at", nullable = false)
    private LocalDateTime issuedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "result_code", nullable = false, length = 10)
    private String resultCode;

    @Column(name = "result_desc", length = 200)
    private String resultDesc;

    @Column(name = "client_ip", length = 45)
    private String clientIp;
}
