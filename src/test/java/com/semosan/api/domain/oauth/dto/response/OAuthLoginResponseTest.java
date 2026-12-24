package com.semosan.api.domain.oauth.dto.response;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthLoginResponseTest {

    // 앱이 isNewUser 키로 읽으므로 직렬화 과정에서 is 접두어가 빠지면 안 된다.
    @Test
    void serializesIsNewUserWithIsPrefix() throws Exception {
        OAuthLoginResponse response = new OAuthLoginResponse(1L, "access", "refresh", false, true);

        String json = new ObjectMapper().writeValueAsString(response);

        assertThat(json).contains("\"isNewUser\":true").doesNotContain("\"newUser\"");
    }
}
