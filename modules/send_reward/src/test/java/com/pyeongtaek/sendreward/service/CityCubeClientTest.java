package com.pyeongtaek.sendreward.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.sendreward.config.CityCubeProperties;
import com.pyeongtaek.sendreward.dto.citycube.ReqPointEarn;
import org.junit.jupiter.api.*;
import org.springframework.web.client.RestClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class CityCubeClientTest {
    CityCubeTokenService tokens = mock(CityCubeTokenService.class);
    CityCubeClient client;
    MockRestServiceServer server;
    ReqPointEarn req = ReqPointEarn.builder().tenantCd("gyept").userDid("did:example:synthetic-user-0002").serviceCd("G4")
            .amt(10).time(1000).extRefKey("r1").transferId(1L).build();
    @BeforeEach void setup() {
        var builder = RestClient.builder().baseUrl("http://127.0.0.1:18090");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new CityCubeClient(new CityCubeProperties(), tokens, new SimpleClientHttpRequestFactory(),new ObjectMapper());
        ReflectionTestUtils.setField(client,"apiClient",builder.build());
        when(tokens.getToken()).thenReturn("old"); when(tokens.reissue()).thenReturn("new");
    }
    @Test void unauthorizedIsRecordedWithoutHiddenRetry() {
        server.expect(requestTo("http://127.0.0.1:18090/user/open/v1/point/earn"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("{\"message\":\"denied\"}"));
        var result=client.earn(req); assertEquals(401,result.httpStatus());
        assertEquals("denied",result.failReason());verify(tokens).invalidate();verify(tokens,never()).reissue();server.verify();
    }
    @Test void serverErrorWithoutCodePreservesMessageAndBody() {
        String body="{\"status\":500,\"message\":\"unknown exception\"}";
        server.expect(requestTo("http://127.0.0.1:18090/user/open/v1/point/earn"))
                .andRespond(withServerError().body(body).contentType(MediaType.APPLICATION_JSON));
        var result=client.earn(req);assertEquals(500,result.httpStatus());assertNull(result.errorCode());
        assertEquals(body,result.body()); assertEquals("unknown exception",result.failReason());server.verify();
    }
    @Test void tokenFailureIsDistinguishedAndNeverCallsEarn() {
        when(tokens.getToken()).thenThrow(org.springframework.web.client.HttpClientErrorException.create(
                HttpStatus.BAD_REQUEST,"Bad credentials",HttpHeaders.EMPTY,new byte[0],null));
        var result=client.earn(req);assertEquals(400,result.httpStatus());
        assertEquals("TOKEN_ISSUE_FAILED",result.errorCode());assertNull(result.body());server.verify();
    }
    @Test void empty226IsSuccessResponse() {
        server.expect(requestTo("http://127.0.0.1:18090/user/open/v1/point/earn"))
                .andRespond(withStatus(HttpStatus.IM_USED));
        assertEquals(226,client.earn(req).httpStatus());server.verify();
    }
    @Test void socketTimeoutGetsExplicitCodeAndNoFabricatedResponse() {
        server.expect(requestTo("http://127.0.0.1:18090/user/open/v1/point/earn"))
                .andRespond(withException(new java.net.SocketTimeoutException("read timeout")));
        var result=client.earn(req); assertEquals("TIMEOUT",result.errorCode());
        assertNull(result.httpStatus());assertNull(result.body());assertTrue(result.failReason().contains("응답 시간 초과"));
    }
    @Test void connectionFailureIsNetworkError() {
        server.expect(requestTo("http://127.0.0.1:18090/user/open/v1/point/earn"))
                .andRespond(withException(new java.net.ConnectException("refused")));
        var result=client.earn(req); assertEquals("NETWORK_ERROR",result.errorCode());assertNull(result.httpStatus());
    }
    @Test void tokenTimeoutIsSeparateAndDoesNotExposeCredentials() {
        when(tokens.getToken()).thenThrow(new org.springframework.web.client.ResourceAccessException("secret",new java.net.SocketTimeoutException()));
        var result=client.earn(req);assertEquals("TOKEN_TIMEOUT",result.errorCode());assertNull(result.body());
        assertFalse(result.failReason().contains("secret"));server.verify();
    }
}
