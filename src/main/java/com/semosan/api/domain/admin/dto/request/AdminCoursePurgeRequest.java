package com.semosan.api.domain.admin.dto.request;

import jakarta.validation.constraints.NotBlank;

/**
 * 영구 삭제 확인용으로 관리자가 직접 입력한 코스명. 실제 코스명과 정확히 같아야 지운다.
 */
public record AdminCoursePurgeRequest(
        @NotBlank String confirmName
) {
}
