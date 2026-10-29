package com.pyeongtaek.sendreward.dto.citycube;

/** G5 최종 결과. responseBody는 실제 응답만 담고, 무응답은 null 및 errorCode로 구분한다. */
public record RewardDelivery(Long activityId, String status, int attempts, Integer httpStatus,
                             String errorCode, Long txId, String responseBody, String message) {
    public boolean succeeded() { return "SUCCESS".equals(status); }
}
