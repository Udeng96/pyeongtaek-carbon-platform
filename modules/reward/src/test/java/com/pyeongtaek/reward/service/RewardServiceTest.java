package com.pyeongtaek.reward.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.reward.dto.reward.ReqRewardData;
import com.pyeongtaek.reward.entity.RewardActivity;
import com.pyeongtaek.reward.entity.RewardCode;
import com.pyeongtaek.reward.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataIntegrityViolationException;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class RewardServiceTest {
    ObjectMapper mapper = new ObjectMapper();
    RewardActivityRepository activities = mock(RewardActivityRepository.class);
    RewardReceiveLogRepository logs = mock(RewardReceiveLogRepository.class);
    RewardSenderClient sender=mock(RewardSenderClient.class);
    RewardService service=new RewardService(activities,logs,sender,mapper);

    ReqRewardData request(String amt, String date, String rewardCd) throws Exception {
        return mapper.readValue("""
            {"rewId":"r1","actId":"G40101","actData":"활동","didId":"did:example:synthetic-user-0002",
             "lnkTgt":"G4","grntDvn":"1","rewardCd":"%s","amt":"%s","regDt":"%s"}
            """.formatted(rewardCd, amt, date), ReqRewardData.class);
    }
    String result(ReqRewardData request) {
        return mapper.valueToTree(service.receive(request, "127.0.0.1")).get("resultCode").asText();
    }
    @BeforeEach void init() {
        when(activities.findByRewId(anyString())).thenReturn(List.of());
        when(activities.save(any())).thenAnswer(i -> { RewardActivity a=i.getArgument(0); a.setId(1L); return a; });
        when(sender.send(1L)).thenReturn(new com.pyeongtaek.reward.dto.reward.RewardDelivery(1L,"SUCCESS",1,200,null,123L,"{}",null));
    }
    @ParameterizedTest @ValueSource(strings={"0", "-1", "+1", "1.5", "abc", "9223372036854775808"})
    void invalidAmountIsRejected(String amt) throws Exception {
        assertEquals("2", result(request(amt,"20260910120000000", "")));
        verify(activities,never()).save(any()); verify(logs).save(any());
    }
    @ParameterizedTest @ValueSource(strings={"20260230120000000", "20260910240000000", "20261301120000000"})
    void invalidCalendarDateIsRejected(String date) throws Exception {
        assertEquals("2",result(request("10",date,""))); verify(activities,never()).save(any());
    }
    @Test void oldRegDtFormatIsRejected() throws Exception {
        assertEquals("2",result(request("10","20260910 12:00:00",""))); verify(activities,never()).save(any());
    }
    @Test void leapDayAcceptedWithRewardCode() throws Exception {
        assertEquals("0",result(request("10","20240229120000000","CHECK_HEALTH")));
        verify(activities).save(argThat(a -> "CHECK_HEALTH".equals(a.getRewardCd()) && "N".equals(a.getG5Yn())));
    }
    @Test void otherIntegrityViolationIsNotDuplicate() throws Exception {
        doThrow(new DataIntegrityViolationException("not null")).when(activities).save(any());
        assertEquals("9", result(request("10","20260910120000000","")));
    }
    @Test void noLocalCodeOrAmountCeilingPreventsForwarding() throws Exception {
        assertEquals("0",result(request("100000","20260921120000000","NOT_IN_MASTER")));
        verify(sender).send(1L);
        verify(activities).save(argThat(a->"PENDING".equals(a.getSendStatus()) && a.getSendAttempts()==0));
    }
    @Test void upstreamRejectionIsReturnedAndLogged() throws Exception {
        when(sender.send(1L)).thenReturn(new com.pyeongtaek.reward.dto.reward.RewardDelivery(1L,"REJECTED",1,400,"INVALID",null,"{\"message\":\"한도 초과\"}","한도 초과"));
        assertEquals("8",result(request("1000","20260921120000000","RECYCLE_REWARD")));
        verify(logs).save(argThat(l->l.getResponseBody().contains("REJECTED") && l.getResponseBody().contains("한도 초과")));
    }
    @Test void exhaustedTimeoutIsNotReportedAsSuccess() throws Exception {
        when(sender.send(1L)).thenReturn(new com.pyeongtaek.reward.dto.reward.RewardDelivery(1L,"EXHAUSTED",3,null,"TIMEOUT",null,null,"응답 시간 초과"));
        assertEquals("9",result(request("1000","20260921120000000","RECYCLE_REWARD")));
    }
    RewardActivity existing() {
        return RewardActivity.builder().id(4L).rewId("r1").actId("G40101").actData("활동").didId("did:example:synthetic-user-0002")
            .lnkTgt("G4").grntDvn("1").rewardCd("RECYCLE_REWARD").amt(10L)
            .regDt(java.time.LocalDateTime.of(2026,9,21,12,0)).build();
    }
    @Test void identicalRetryUsesExistingIdInsteadOfInserting() throws Exception {
        when(activities.findByRewId("r1")).thenReturn(List.of(existing()));
        when(sender.send(4L)).thenReturn(new com.pyeongtaek.reward.dto.reward.RewardDelivery(4L,"SUCCESS",1,200,null,123L,"{}",null));
        assertEquals("0",result(request("10","20260921120000000","RECYCLE_REWARD")));
        verify(activities,never()).save(any());verify(sender).send(4L);
    }
    @Test void changedPayloadWithSameKeyIsRejectedWithoutSending() throws Exception {
        when(activities.findByRewId("r1")).thenReturn(List.of(existing()));
        assertEquals("5",result(request("20","20260921120000000","RECYCLE_REWARD")));
        verify(activities,never()).save(any());verifyNoInteractions(sender);
    }
    @Test void uniqueRaceLoadsCommittedWinnerAndReturnsItsDelivery() throws Exception {
        when(activities.findByRewId("r1")).thenReturn(List.of(),List.of(existing()));
        var cause=new org.hibernate.exception.ConstraintViolationException("duplicate",new SQLException("duplicate","23505"),"uq_reward_activity_rew_act");
        doThrow(new DataIntegrityViolationException("duplicate",cause)).when(activities).save(any());
        when(sender.send(4L)).thenReturn(new com.pyeongtaek.reward.dto.reward.RewardDelivery(4L,"SUCCESS",1,200,null,123L,"{}",null));
        assertEquals("0",result(request("10","20260921120000000","RECYCLE_REWARD")));
        verify(sender).send(4L);
    }
}
