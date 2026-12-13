package com.semosan.api.domain.admin.controller.docs;

import com.semosan.api.common.response.ApiResponse;
import com.semosan.api.domain.admin.dto.request.AdminMountainThemeActiveRequest;
import com.semosan.api.domain.admin.dto.response.AdminMountainThemeResponse;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@Tag(name = "Admin Mountain Theme", description = "관리자 산 시즌 테마 관리 API")
public interface AdminMountainThemeControllerDocs {

    @Operation(
            summary = "산 테마 설정 조회",
            description = "시즌 테마(SUNRISE, SNOW)별 노출 여부를 조회합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")
    })
    ResponseEntity<ApiResponse<List<AdminMountainThemeResponse>>> getThemes();

    @Operation(
            summary = "산 테마 노출 on/off",
            description = "시즌 테마의 노출 여부를 변경합니다. "
                    + "켜면 홈 지도 응답의 activeThemes 와 산별 themes 에 즉시 반영됩니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "노출 상태 변경 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "정의되지 않은 테마 값")
    })
    ResponseEntity<ApiResponse<Void>> updateActive(
            @Parameter(description = "테마 (SUNRISE, SNOW)")
            @PathVariable MountainTheme theme,
            @Valid @RequestBody AdminMountainThemeActiveRequest request
    );
}
