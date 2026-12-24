package com.semosan.api.domain.oauth.dto.response;

import com.semosan.api.common.jwt.TokenIssuance;
import com.semosan.api.domain.user.entity.User;
import com.semosan.api.domain.user.enums.user.OnboardingStatus;
import io.swagger.v3.oas.annotations.media.Schema;

public record OAuthLoginResponse(
        Long userId,
        String accessToken,
        String refreshToken,
        boolean onboardingCompleted,
        @Schema(description = "이번 로그인으로 계정이 새로 생성됐으면 true, 기존 계정 로그인이면 false. 탈퇴 후 재가입도 true")
        boolean isNewUser
) {

    public static OAuthLoginResponse of(User user, TokenIssuance tokens, boolean isNewUser) {
        return new OAuthLoginResponse(
                user.getId(),
                tokens.accessToken(),
                tokens.refreshToken(),
                user.getOnboardingStatus() == OnboardingStatus.COMPLETE,
                isNewUser
        );
    }
}
