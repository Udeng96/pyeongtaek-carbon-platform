package com.pyeongtaek.sendreward.enums;

/**
 * 시도별 적립 송신 판정. 성공만 Y이며 나머지는 N이다.
 */
public enum SendResult {

    /** 전송 직전 선기록. 이 상태로 남아 있으면 전송 여부를 모르는 건이다. */
    SENDING,

    /** 200 성공 · 226 멱등(이미 적립됨). g5_yn 을 Y 로 바꾼다. */
    SUCCESS,

    /** 408 · 429 · 424 · 5XX · 타임아웃/네트워크 오류. 최초 포함 총 3회까지만 시도한다. */
    RETRY,

    /** 그 밖의 거절(400 · 404 · 406 등). 재전송해도 결과가 같아 g5_yn 을 N 으로 두고 REJECTED로 종료한다. 원인은 이력에 남는다. */
    FAIL,

    /** 400 적립 한도 초과. g5_yn 을 N 으로 두고 REJECTED로 종료한다. */
    LIMIT,

    /** 404 유저를 찾을 수 없습니다(미가입 회원). g5_yn 을 N 으로 두고 REJECTED로 종료한다. */
    NO_USER
}
