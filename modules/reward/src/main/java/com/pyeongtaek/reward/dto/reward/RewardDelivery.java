package com.pyeongtaek.reward.dto.reward;

/** G5 최종 결과. responseBody는 실제 응답만 담고, 무응답은 null 및 errorCode로 구분한다. */
public record RewardDelivery(Long activityId, String status, int attempts, Integer httpStatus,
                             String errorCode, Long txId, String responseBody, String message) {
    public RewardDelivery {
        if ("SUCCESS".equals(status) && Integer.valueOf(200).equals(httpStatus)) {
            message = "적립 성공";
        }
    }

    public boolean succeeded() { return "SUCCESS".equals(status); }
}
