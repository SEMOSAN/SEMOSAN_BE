package com.semosan.api.domain.user.dto.command;

import com.semosan.api.domain.user.entity.User;

// OAuth 유저 조회/가입 결과. isNewUser는 이번 요청으로 계정이 새로 생성됐을 때만 true입니다.
public record OAuthUserResult(
        User user,
        boolean isNewUser
) {
}
