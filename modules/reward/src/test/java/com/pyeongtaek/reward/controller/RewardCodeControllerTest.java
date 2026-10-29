package com.pyeongtaek.reward.controller;

import com.pyeongtaek.reward.entity.RewardCode;
import com.pyeongtaek.reward.repository.RewardCodeRepository;
import com.pyeongtaek.reward.service.RewardCodeService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.util.List;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;

class RewardCodeControllerTest {
    RewardCodeRepository codes=mock(RewardCodeRepository.class);
    MockMvc mvc=MockMvcBuilders.standaloneSetup(new RewardCodeController(new RewardCodeService(codes))).build();

    @Test void returnsCodesAndLimitsOfServiceCd() throws Exception {
        when(codes.findByServiceCdOrderByRewardCd("G3")).thenReturn(List.of(RewardCode.builder()
            .serviceCd("G3").rewardCd("FIRST_REG_TREE").rewardNm("최초등록").amtMax(1000L).onceAmtMax(1000L)
            .dayCntMax(1).monthCntMax(1).totalCntMax(1).dayAmtMax(1000L).monthAmtMax(1000L).payAmt(1000L).yearAmtMax(24000L).yearCntMax(2).useYn("Y").build()));
        mvc.perform(get("/api/G6/rewardCode").param("serviceCd","G3"))
            .andExpect(jsonPath("$.resultCode").value("0"))
            .andExpect(jsonPath("$.result[0].rewardCd").value("FIRST_REG_TREE"))
            .andExpect(jsonPath("$.result[0].totalCntMax").value(1))
            .andExpect(jsonPath("$.result[0].monthAmtMax").value(1000))
            .andExpect(jsonPath("$.result[0].payAmt").value(1000))
            .andExpect(jsonPath("$.result[0].yearAmtMax").value(24000));
    }
    @Test void serviceCdIsRequired() throws Exception {
        mvc.perform(get("/api/G6/rewardCode")).andExpect(jsonPath("$.resultCode").value("1"));
        verifyNoInteractions(codes);
    }
    @Test void unlimitedCodeKeepsAllLimitsNull() throws Exception {
        when(codes.findByServiceCdOrderByRewardCd("G4")).thenReturn(List.of(RewardCode.builder()
                .serviceCd("G4").rewardCd("RECYCLE_REWARD").rewardNm("PET 병 투입").useYn("Y").build()));
        var response = mvc.perform(get("/api/G6/rewardCode").param("serviceCd", "G4"))
                .andExpect(jsonPath("$.resultCode").value("0")).andReturn();
        var code = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(response.getResponse().getContentAsString()).get("result").get(0);
        for (String field : List.of("amtMax", "onceAmtMax", "dayCntMax", "monthCntMax", "totalCntMax",
                "dayAmtMax", "monthAmtMax", "payAmt", "yearAmtMax", "yearCntMax")) {
            org.junit.jupiter.api.Assertions.assertTrue(code.has(field) && code.get(field).isNull(), field);
        }
    }
}
