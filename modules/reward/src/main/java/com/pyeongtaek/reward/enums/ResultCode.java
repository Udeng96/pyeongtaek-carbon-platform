package com.pyeongtaek.reward.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * G4 연계 응답 코드. desc 는 명세상 20자 제한이므로 짧게 유지한다.
 * 상세 사유는 응답에 담지 않고 reward_receive_log.result_desc 에만 남긴다.
 */
@Getter
@RequiredArgsConstructor
public enum ResultCode {

    SUCCESS("0", "호출성공"),
    REQUIRED_MISSING("1", "필수값 누락"),
    TYPE_MISMATCH("2", "데이터 타입 오류"),
    LENGTH_EXCEEDED("3", "데이터 길이 초과"),
    UNAUTHORIZED("4", "인증 실패"),
    DUPLICATE("5", "중복 데이터"),
    INVALID_CODE("6", "등록되지 않은 코드"),
    AMOUNT_EXCEEDED("7", "적립 금액 초과"),
    G5_REJECTED("8", "G5 적립 거절"),
    SERVER_ERROR("9", "서버 오류");

    private final String code;
    private final String desc;
}
