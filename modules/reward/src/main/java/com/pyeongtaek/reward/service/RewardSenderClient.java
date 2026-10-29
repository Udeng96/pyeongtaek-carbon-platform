package com.pyeongtaek.reward.service;

import com.pyeongtaek.reward.dto.reward.RewardDelivery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/** 같은 서버의 send_reward를 동기 호출한다. 실패 시 여기서 재호출하지 않는다. */
@lombok.extern.slf4j.Slf4j
@Service
public class RewardSenderClient {
    private final RestClient client;
    public RewardSenderClient(@Value("${reward.sender.base-url:http://127.0.0.1:8083}") String url,
                              @Value("${reward.sender.read-timeout-ms:240000}") int timeout) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(timeout);
        client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public RewardDelivery send(Long id) {
        try {
            RewardDelivery result = client.post().uri("/api/send/activities/{id}", id)
                    .retrieve().body(RewardDelivery.class);
            if (result == null || !id.equals(result.activityId()) || result.status() == null
                    || !java.util.Set.of("PENDING","PROCESSING","SUCCESS","REJECTED","EXHAUSTED").contains(result.status())) {
                throw new IllegalStateException("송신 모듈 응답 불일치");
            }
            return result;
        } catch (Exception e) {
            boolean timeout = false;
            for (Throwable cause=e; cause!=null; cause=cause.getCause()) {
                timeout |= cause instanceof java.net.SocketTimeoutException || cause instanceof java.net.http.HttpTimeoutException;
            }
            log.warn("[RewardSender] send_reward 호출 실패 - 접수번호={}, 유형={}, 사유={}",
                    id, timeout ? "SENDER_TIMEOUT" : "SENDER_UNAVAILABLE", e.toString());
            // 송신 모듈은 여전히 처리 중일 수 있다. 적립 실패로 단정하거나 새 건을 만들지 않는다.
            return new RewardDelivery(id,"PROCESSING",0,null,timeout ? "SENDER_TIMEOUT" : "SENDER_UNAVAILABLE",
                    null,null,timeout ? "송신 모듈 응답 시간 초과; 결과 미확정" : "송신 모듈 응답 확인 불가");
        }
    }
}
