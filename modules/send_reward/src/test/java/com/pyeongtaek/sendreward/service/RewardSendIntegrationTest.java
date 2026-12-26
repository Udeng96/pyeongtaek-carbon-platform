package com.pyeongtaek.sendreward.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.sendreward.config.CityCubeProperties;
import com.pyeongtaek.sendreward.dto.citycube.ReqPointEarn;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties={"citycube.auth-url=http://127.0.0.1:18090", "citycube.api-url=http://127.0.0.1:18090",
    "citycube.client-id=sample-client", "citycube.scope=sample-scope", "citycube.tenant-cd=sample-tenant","spring.datasource.url=${TEST_DB_URL}","spring.datasource.username=reward_test",
    "spring.datasource.password=test", "citycube.client-secret=test", "citycube.username=test", "citycube.password=test",
    "citycube.service-cd=", "send.schedule=-", "send.batch-size=2", "send.retry-interval-ms=0"})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named="TEST_DB_URL",matches="jdbc:postgresql://127[.]0[.]0[.]1:.*")
class RewardSendIntegrationTest {
    @Autowired RewardSendService service;
    @Autowired RewardBatchLock lock;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired CityCubeProperties props;
    @Autowired ObjectMapper mapper;
    @MockBean CityCubeClient client;
    @SpyBean RewardSendLogService logs;
    @BeforeEach void resetData() {
        jdbc.execute("TRUNCATE reward.reward_send_log, reward.reward_activity RESTART IDENTITY");
        props.setServiceCd("");
    }
    long insert(String code) { return insert(code,"G4"); }
    long insert(String code,String lnkTgt) {
        return jdbc.queryForObject("INSERT INTO reward.reward_activity(rew_id,act_id,act_data,did_id,lnk_tgt,grnt_dvn,amt,reg_dt,reward_cd) VALUES('r'||nextval('reward.test_ids'),'G40101','test','did:example:synthetic-user-0002',?,'1',10,now(),?) RETURNING id",Long.class,lnkTgt,code);
    }
    CityCubeClient.EarnResult response(int status) {
        return new CityCubeClient.EarnResult(status,null,null,"{\"status\":"+status+"}","G5 응답");
    }
    @Test void notLinkedServiceReturnsSuccessWithoutCallingG5() {
        long id=insert("RECYCLE_REWARD","G1");
        var result=service.send(id);
        assertEquals("SUCCESS",result.status()); assertEquals(226,result.httpStatus());
        assertEquals("리워드 서비스 준비중입니다",result.message());
        assertEquals(1,result.attempts()); assertNull(result.txId());
        assertEquals("SERVICE_NOT_READY",jdbc.queryForObject("SELECT error_code FROM reward.reward_send_log",String.class));
        verifyNoInteractions(client);
    }

    @Test void linkedG3IsSentToG5() {
        long id=insert("CHECK_HEALTH","G3");
        when(client.earn(any())).thenReturn(new CityCubeClient.EarnResult(200,null,777L,"{\"txId\":777}",null));
        var result=service.send(id);
        assertEquals("SUCCESS",result.status()); assertEquals(777L,result.txId());
        assertEquals("G3",jdbc.queryForObject("SELECT request_body::json->>'serviceCd' FROM reward.reward_send_log",String.class));
        verify(client,times(1)).earn(any());
    }

    @Test void successIsYAndSameActivityIsNotSentAgain() {
        long id=insert("RECYCLE_REWARD");
        when(client.earn(any())).thenReturn(new CityCubeClient.EarnResult(200,null,123L,"{\"txId\":123}",null));
        var result=service.send(id);
        assertEquals("SUCCESS",result.status()); assertEquals(123L,result.txId());
        assertEquals("Y",jdbc.queryForObject("SELECT g5_yn FROM reward.reward_activity",String.class));
        assertEquals(result,service.send(id)); verify(client,times(1)).earn(any());
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={400,401,403,404,406})
    void definiteRejectionsStopAfterOneAttemptAndRemainN(int status) {
        long id=insert("RECYCLE_REWARD"); when(client.earn(any())).thenReturn(response(status));
        var outcome=service.send(id);
        assertEquals("REJECTED",outcome.status()); assertEquals(1,outcome.attempts());
        assertEquals(status,outcome.httpStatus());
        assertEquals("N",jdbc.queryForObject("SELECT g5_yn FROM reward.reward_activity",String.class));
        assertEquals(outcome,service.send(id)); verify(client,times(1)).earn(any());
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(ints={408,424,429,500,502,503})
    void transientErrorsExhaustAtThreeIncludingLaterRequests(int status) {
        long id=insert("RECYCLE_REWARD"); when(client.earn(any())).thenReturn(response(status));
        var result=service.send(id);
        assertEquals("EXHAUSTED",result.status()); assertEquals(3,result.attempts());
        assertEquals(result,service.send(id)); verify(client,times(3)).earn(any());
        assertEquals("N",jdbc.queryForObject("SELECT g5_yn FROM reward.reward_activity",String.class));
        assertEquals(1,jdbc.queryForObject("SELECT count(DISTINCT request_body) FROM reward.reward_send_log",Integer.class));
        assertEquals(3,jdbc.queryForObject("SELECT send_attempts FROM reward.reward_activity",Integer.class));
    }
    @Test void timeoutHasNoInventedHttpResponseAndCanRecover() {
        long id=insert("RECYCLE_REWARD");
        when(client.earn(any())).thenReturn(new CityCubeClient.EarnResult(null,"TIMEOUT",null,null,"응답 시간 초과"),response(200));
        assertEquals("SUCCESS",service.send(id).status());
        assertNull(jdbc.queryForObject("SELECT http_status FROM reward.reward_send_log WHERE attempt_no=1",Integer.class));
        assertNull(jdbc.queryForObject("SELECT response_body FROM reward.reward_send_log WHERE attempt_no=1",String.class));
        assertEquals("TIMEOUT",jdbc.queryForObject("SELECT error_code FROM reward.reward_send_log WHERE attempt_no=1",String.class));
        assertEquals(1,jdbc.queryForObject("SELECT count(DISTINCT earn_time) FROM reward.reward_send_log",Integer.class));
    }
    @Test void noResponseExhaustsWithoutMarkingSuccess() {
        long id=insert("RECYCLE_REWARD");
        when(client.earn(any())).thenReturn(new CityCubeClient.EarnResult(null,"NETWORK_ERROR",null,null,"네트워크 오류로 응답 없음"));
        var result=service.send(id); assertEquals("EXHAUSTED",result.status());
        assertEquals("NETWORK_ERROR",result.errorCode()); assertNull(result.responseBody());
        verify(client,times(3)).earn(any());
    }
    @Test void blankCodeIsLocalRejection() {
        long id=insert(null);
        assertEquals("REJECTED",service.send(id).status()); verifyNoInteractions(client);
        assertEquals("N",jdbc.queryForObject("SELECT g5_yn FROM reward.reward_activity",String.class));
    }
    @Test void longErrorCodeDoesNotRollbackAndBodyIsPreserved() {
        long id=insert("RECYCLE_REWARD"); String code="EXTERNAL_POLICY_CODE_LONGER_THAN_TWENTY";
        String body="{\"code\":\""+code+"\"}";
        when(client.earn(any())).thenReturn(new CityCubeClient.EarnResult(400,code,null,body,"거절"));
        assertEquals("REJECTED",service.send(id).status());
        assertEquals(body,jdbc.queryForObject("SELECT response_body FROM reward.reward_send_log",String.class));
        assertEquals(code.substring(0,20),jdbc.queryForObject("SELECT error_code FROM reward.reward_send_log",String.class));
    }
    @Test void startFailureNeverCallsG5() {
        long id=insert("RECYCLE_REWARD");
        doThrow(new IllegalStateException("DB unavailable")).when(logs).startAttempt(any(),anyInt(),anyLong(),anyString());
        assertThrows(IllegalStateException.class,()->service.send(id)); verifyNoInteractions(client);
        assertEquals(0,jdbc.queryForObject("SELECT send_attempts FROM reward.reward_activity",Integer.class));
    }
    @Test void lostResultCommitReusesOriginalAndRemainingAttemptBudget() {
        long id=insert("RECYCLE_REWARD"); when(client.earn(any())).thenReturn(response(200),response(226));
        doThrow(new IllegalStateException("DB unavailable")).doCallRealMethod().when(logs)
                .finishAttempt(anyLong(),eq(id),any(),any());
        assertThrows(IllegalStateException.class,()->service.send(id));
        assertEquals("SENDING",jdbc.queryForObject("SELECT send_result FROM reward.reward_send_log",String.class));
        assertEquals("SUCCESS",service.send(id).status());
        assertEquals(1,jdbc.queryForObject("SELECT count(DISTINCT request_body) FROM reward.reward_send_log",Integer.class));
        verify(client,times(2)).earn(any());
    }
    @Test void missingThirdResultDoesNotSendFourthTime() {
        long id=insert("RECYCLE_REWARD"); when(client.earn(any())).thenReturn(response(500));
        doAnswer(invocation->{
            long logId=invocation.getArgument(0);
            if(jdbc.queryForObject("SELECT attempt_no FROM reward.reward_send_log WHERE log_id=?",Integer.class,logId)==3)
                throw new IllegalStateException("third commit lost");
            return invocation.callRealMethod();
        }).when(logs).finishAttempt(anyLong(),eq(id),any(),any());
        assertThrows(IllegalStateException.class,()->service.send(id));
        var outcome=service.send(id); assertEquals("EXHAUSTED",outcome.status());
        assertEquals("RESULT_UNKNOWN",outcome.errorCode()); verify(client,times(3)).earn(any());
    }
    @Test void committedAttemptIsVisibleBeforeExternalCall() {
        long id=insert("RECYCLE_REWARD");
        when(client.earn(any())).thenAnswer(invocation->{
            try(var connection=dataSource.getConnection();var statement=connection.createStatement();
                var rows=statement.executeQuery("SELECT send_attempts FROM reward.reward_activity WHERE id="+id)) {
                assertTrue(rows.next()); assertEquals(1,rows.getInt(1));
            }
            return response(200);
        });
        assertEquals("SUCCESS",service.send(id).status());
    }
    @Test void sameActivityConcurrentCallsDoNotSendTwice() throws Exception {
        long id=insert("RECYCLE_REWARD"); var entered=new CountDownLatch(1);var release=new CountDownLatch(1);
        var executor=Executors.newSingleThreadExecutor();
        when(client.earn(any())).thenAnswer(invocation->{ entered.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return response(200); });
        try {
            var first=executor.submit(()->service.send(id));assertTrue(entered.await(10,TimeUnit.SECONDS));
            assertEquals("PROCESSING",service.send(id).status());release.countDown();
            assertEquals("SUCCESS",first.get(10,TimeUnit.SECONDS).status());verify(client,times(1)).earn(any());
        } finally { release.countDown();executor.shutdownNow(); }
    }
    @Test void concurrencyLimitDoesNotConsumePendingAttempts() throws Exception {
        long[] ids={insert("RECYCLE_REWARD"),insert("RECYCLE_REWARD"),insert("RECYCLE_REWARD"),insert("RECYCLE_REWARD"),insert("RECYCLE_REWARD")};
        var entered=new CountDownLatch(4);var release=new CountDownLatch(1);
        var executor=Executors.newFixedThreadPool(4);
        when(client.earn(any())).thenAnswer(invocation->{entered.countDown();assertTrue(release.await(10,TimeUnit.SECONDS));return response(200);});
        try {
            var tasks=new java.util.ArrayList<Future<com.pyeongtaek.sendreward.dto.citycube.RewardDelivery>>();
            for(int i=0;i<4;i++){long id=ids[i];tasks.add(executor.submit(()->service.send(id)));}
            assertTrue(entered.await(10,TimeUnit.SECONDS));
            assertEquals("SENDER_BUSY",service.send(ids[4]).errorCode());
            assertEquals(0,jdbc.queryForObject("SELECT send_attempts FROM reward.reward_activity WHERE id=?",Integer.class,ids[4]));
            release.countDown();for(var task:tasks)assertEquals("SUCCESS",task.get(10,TimeUnit.SECONDS).status());
            assertEquals(4,jdbc.queryForObject("SELECT count(DISTINCT earn_time) FROM reward.reward_send_log",Integer.class));
        } finally {release.countDown();executor.shutdownNow();}
    }
}
