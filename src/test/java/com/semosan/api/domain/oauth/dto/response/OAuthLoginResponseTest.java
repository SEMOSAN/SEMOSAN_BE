package com.semosan.api.domain.oauth.dto.response;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthLoginResponseTest {

    // Spring Boot 4의 HTTP 응답 직렬화와 같은 Jackson 3 매퍼로 검증한다.
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    // 앱이 isNewUser 키로 읽으므로 직렬화 과정에서 is 접두어가 빠지면 안 된다.
    @Test
    void serializesIsNewUserWithIsPrefix() {
        OAuthLoginResponse response = new OAuthLoginResponse(1L, "access", "refresh", false, true);

        JsonNode json = jsonMapper.readTree(jsonMapper.writeValueAsString(response));

        assertThat(json.path("isNewUser").asBoolean()).isTrue();
        assertThat(json.has("newUser")).isFalse();
    }
}
