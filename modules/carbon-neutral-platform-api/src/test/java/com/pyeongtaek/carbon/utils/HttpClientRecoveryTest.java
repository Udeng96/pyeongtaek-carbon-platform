package com.pyeongtaek.carbon.utils;

import com.pyeongtaek.carbon.dto.ptsc.PtscResponse;
import com.pyeongtaek.carbon.dto.ptsc.PtscPagedResult;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.ResourceAccessException;
import java.net.*;
import java.time.Duration;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class HttpClientRecoveryTest {
    private com.pyeongtaek.carbon.service.ApiCallAuditService audit() {
        return new com.pyeongtaek.carbon.service.ApiCallAuditService(
                org.mockito.Mockito.mock(com.pyeongtaek.carbon.repository.ApiCollectionCallLogRepository.class));
    }
    final ParameterizedTypeReference<PtscResponse<PtscPagedResult<Map<String,Object>>>> type=new ParameterizedTypeReference<>() {};
    @Test void nonRespondingProviderHasBoundedReadTimeout() throws Exception {
        // The listening socket accepts connections in its backlog but never sends an HTTP response.
        try(var socket=new ServerSocket(0,1,InetAddress.getLoopbackAddress())) {
            var client=new HttpClient(RestClient.builder(),Duration.ofMillis(200),Duration.ofMillis(150), audit());
            assertTimeoutPreemptively(Duration.ofSeconds(3),()->assertThrows(ResourceAccessException.class,
                ()->client.doGet("http://localhost:"+socket.getLocalPort()+"/stalled",()->"test",()->{},type)));
        }
    }
    @Test void bodyUnauthorizedRefreshesTokenOnceAndRecovers() throws Exception {
        var requests=new java.util.concurrent.atomic.AtomicInteger();
        var invalidations=new java.util.concurrent.atomic.AtomicInteger();
        var server=com.sun.net.httpserver.HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
        server.createContext("/stats", exchange -> {
            int n=requests.incrementAndGet();
            String body=n==1 ? "{\"resultCode\":\"401\",\"result\":null}" : "{\"resultCode\":\"200\",\"result\":{\"total_cnt\":1,\"list\":[{\"val_0\":25}]}}";
            byte[] bytes=body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            var result=new HttpClient(RestClient.builder(), audit()).doGet("http://localhost:"+server.getAddress().getPort()+"/stats",()->"test",invalidations::incrementAndGet,type);
            assertEquals(1,invalidations.get());assertEquals(2,requests.get());assertEquals(1,result.getTotalCnt());
            assertEquals(25,result.getList().get(0).get("val_0"));
        } finally {server.stop(0);}
    }
    @Test void malformedEnvelopeIsFailureRatherThanEmptyData() throws Exception {
        var server=com.sun.net.httpserver.HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(),0),0);
        server.createContext("/empty", exchange -> {
            exchange.getResponseHeaders().set("Content-Type","application/json");
            exchange.sendResponseHeaders(200,2);
            exchange.getResponseBody().write("{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            exchange.close();
        });
        server.start();
        try {
            var client=new HttpClient(RestClient.builder(), audit());
            assertThrows(IllegalStateException.class,()->client.doGet(
                "http://localhost:"+server.getAddress().getPort()+"/empty",()->"test",()->{},type));
        } finally { server.stop(0); }
    }
}
