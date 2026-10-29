package com.pyeongtaek.carbon.service;

import com.pyeongtaek.carbon.dto.auth.ReqLogin;
import com.pyeongtaek.carbon.dto.auth.ReqRefreshToken;
import com.pyeongtaek.carbon.dto.auth.ResTokens;
import com.pyeongtaek.carbon.dto.auth.ResUserInfo;
import com.pyeongtaek.carbon.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final JwtTokenProvider jwtTokenProvider;

    public ResTokens login(ReqLogin req) {
        String accessToken = jwtTokenProvider.createAccessToken(req.getUser_id());
        String refreshToken = jwtTokenProvider.createRefreshToken(req.getUser_id());
        return new ResTokens(accessToken, refreshToken);
    }

    public void logout(String userId) {
        // JWT 특성상 클라이언트에서 토큰 폐기
    }

    public ResTokens refresh(ReqRefreshToken req) {
        String token = req.getRefresh_token();
        if (!jwtTokenProvider.validateToken(token)) {
            throw new IllegalArgumentException("유효하지 않은 refresh token입니다.");
        }
        String userId = jwtTokenProvider.getUserId(token);
        String newAccessToken = jwtTokenProvider.createAccessToken(userId);
        String newRefreshToken = jwtTokenProvider.createRefreshToken(userId);
        return new ResTokens(newAccessToken, newRefreshToken);
    }

    public ResUserInfo getMe(String userId) {
        return new ResUserInfo(userId, null, null, "Y", null);
    }
}
