package com.pyeongtaek.reward.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pyeongtaek.reward.controller.RewardController;
import com.pyeongtaek.reward.enums.ResultCode;
import com.pyeongtaek.reward.security.JwtTokenProvider;
import com.pyeongtaek.reward.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class ApiDefenseTest {
    @Test void malformedJsonIsTypeErrorAndLogged() throws Exception {
        var rewards=mock(RewardService.class);
        var mvc=MockMvcBuilders.standaloneSetup(new RewardController(rewards))
            .setControllerAdvice(new ApiExceptionHandler(rewards,mock(AuthService.class)))
            .addFilters(new RewardRequestCacheFilter()).build();
        mvc.perform(post("/api/G6/rewardData").contentType(MediaType.APPLICATION_JSON).content("{broken"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.resultCode").value("2"));
        verify(rewards).saveRawFailLog(eq("{broken"),anyString(),eq(ResultCode.TYPE_MISMATCH),anyString());
        verify(rewards,never()).receive(any(),any());
    }
    @Test void rewardCdIsRequiredAndLimitedTo20() throws Exception {
        var rewards=mock(RewardService.class);
        var mvc=MockMvcBuilders.standaloneSetup(new RewardController(rewards))
            .setControllerAdvice(new ApiExceptionHandler(rewards,mock(AuthService.class))).build();
        String body="{\"rewId\":\"r1\",\"actId\":\"G40101\",\"actData\":\"act\",\"didId\":\"did:example:synthetic-user-0002\","
            +"\"lnkTgt\":\"G4\",\"grntDvn\":\"01\",%s\"amt\":\"10\",\"regDt\":\"20260910120000000\"}";
        mvc.perform(post("/api/G6/rewardData").contentType(MediaType.APPLICATION_JSON).content(body.formatted("")))
            .andExpect(jsonPath("$.resultCode").value("1"));
        mvc.perform(post("/api/G6/rewardData").contentType(MediaType.APPLICATION_JSON)
                .content(body.formatted("\"rewardCd\":\"ABCDEFGHIJKLMNOPQRSTU\",")))
            .andExpect(jsonPath("$.resultCode").value("3"));
        verify(rewards,never()).receive(any(),any());
    }
    @Test void authenticationFailureStillReturnsProtocolResponseWhenDbIsDown() throws Exception {
        var rewards=mock(RewardService.class);
        doThrow(new IllegalStateException("DB unavailable")).when(rewards).saveAuthFailLog(anyString(),anyString(),anyString());
        var security=new SecurityConfig(mock(JwtTokenProvider.class),new ObjectMapper(),rewards);
        var request=new MockHttpServletRequest("POST","/api/G6/rewardData");request.setContent("{}".getBytes());
        var response=new MockHttpServletResponse();
        ReflectionTestUtils.invokeMethod(security,"writeUnauthorized",request,response);
        assertEquals(200,response.getStatus());assertTrue(response.getContentAsString().contains("\"resultCode\":\"4\""));
    }
}
