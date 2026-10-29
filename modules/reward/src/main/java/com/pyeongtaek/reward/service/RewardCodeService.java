package com.pyeongtaek.reward.service;

import com.pyeongtaek.reward.dto.common.ApiResponse;
import com.pyeongtaek.reward.dto.reward.ResRewardCode;
import com.pyeongtaek.reward.enums.ResultCode;
import com.pyeongtaek.reward.repository.RewardCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RewardCodeService {

    private final RewardCodeRepository rewardCodeRepository;

    /** serviceCd 가 없으면 resultCode 1. 등록되지 않은 서비스 코드는 빈 목록이다. */
    @Transactional(readOnly = true)
    public ApiResponse<List<ResRewardCode>> findByServiceCd(String serviceCd) {
        if (!StringUtils.hasText(serviceCd)) {
            return ApiResponse.fail(ResultCode.REQUIRED_MISSING);
        }
        return ApiResponse.success(rewardCodeRepository.findByServiceCdOrderByRewardCd(serviceCd).stream()
                .map(ResRewardCode::from)
                .toList());
    }
}
