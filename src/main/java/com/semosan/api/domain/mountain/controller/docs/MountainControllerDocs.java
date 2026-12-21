package com.semosan.api.domain.mountain.controller.docs;

import com.semosan.api.common.response.ApiResponse;
import com.semosan.api.common.response.PageResponse;
import com.semosan.api.domain.mountain.dto.response.LikedMountainResponse;
import com.semosan.api.domain.mountain.dto.response.MountainDetailResponse;
import com.semosan.api.domain.mountain.dto.response.MountainLikeToggleResponse;
import com.semosan.api.domain.mountain.dto.response.MountainListResponse;
import com.semosan.api.domain.mountain.dto.response.MountainMapListResponse;
import com.semosan.api.domain.mountain.dto.response.MountainRecommendationResponse;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Tag(name = "Mountain", description = "산 관련 API")
public interface MountainControllerDocs {

    @Operation(
            summary = "산 목록 조회",
            description = "등록된 모든 산의 목록을 조회합니다. "
                    + "theme 을 주면 해당 시즌 테마의 명소만 지정된 노출 순서로 반환하며 이때 sort 는 무시됩니다. "
                    + "테마가 꺼져 있어도 조회는 가능합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "산 목록 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "정의되지 않은 theme 값 (COM_400)"
            )
    })
    ResponseEntity<ApiResponse<PageResponse<MountainListResponse>>> getMountains(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "시즌 테마 필터 (SUNRISE, SNOW). 생략하면 전체 목록")
            @RequestParam(required = false) MountainTheme theme,
            @PageableDefault(size = 10) Pageable pageable
    );

    @Operation(
            summary = "산 검색",
            description = "산 이름 또는 주소로 검색합니다. "
                    + "theme 을 주면 검색 결과 중 해당 시즌 테마의 명소만 반환합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "산 검색 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "키워드가 비어 있거나 정의되지 않은 theme 값 (COM_400)"
            )
    })
    ResponseEntity<ApiResponse<PageResponse<MountainListResponse>>> searchMountains(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "검색 키워드 (산 이름 또는 주소)", required = true)
            @RequestParam String keyword,
            @Parameter(description = "시즌 테마 필터 (SUNRISE, SNOW). 생략하면 필터 없음")
            @RequestParam(required = false) MountainTheme theme,
            @PageableDefault(size = 10) Pageable pageable
    );

    @Operation(
            summary = "지도 영역 내 산 조회 (홈 화면)",
            description = "지도 화면에 표시할 산 목록을 BBox(남서/북동 좌표) 기준으로 조회합니다. "
                    + "영역을 칸으로 나눠 칸마다 우선순위가 가장 높은 산만 반환하므로, 확대할수록 나머지 산이 나옵니다. "
                    + "다녀온 산과 켜져 있는 시즌 테마의 산은 우선순위와 상관없이 항상 포함됩니다. "
                    + "로그인한 사용자의 등산 기록을 기반으로 visited, visitCount, imageUrl이 채워집니다. "
                    + "activeThemes 는 현재 켜져 있는 시즌 테마(SUNRISE, SNOW)이며 꺼져 있으면 빈 배열입니다. "
                    + "여러 개면 앞에 있는 테마가 우선입니다. "
                    + "각 산의 themes 에는 그 산이 속한 테마 중 켜져 있는 것만 담깁니다. "
                    + "BBox 4개 좌표가 모두 비어있으면 서울 기본 영역이 적용됩니다. "
                    + "1~3개만 채워진 부분 입력은 의도가 모호하므로 400 으로 거부합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "지도 영역 내 산 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "BBox 4개 좌표 중 일부만 보낸 경우 (MTN_400_1)"
            )
    })
    ResponseEntity<ApiResponse<MountainMapListResponse>> getMountainsForMap(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "BBox 남서쪽 꼭짓점의 위도 (사각형 아래쪽 변, 예: 37.413)")
            @RequestParam(required = false) Double swLat,
            @Parameter(description = "BBox 남서쪽 꼭짓점의 경도 (사각형 왼쪽 변, 예: 126.764)")
            @RequestParam(required = false) Double swLng,
            @Parameter(description = "BBox 북동쪽 꼭짓점의 위도 (사각형 위쪽 변, 예: 37.715)")
            @RequestParam(required = false) Double neLat,
            @Parameter(description = "BBox 북동쪽 꼭짓점의 경도 (사각형 오른쪽 변, 예: 127.184)")
            @RequestParam(required = false) Double neLng
    );

    @Operation(
            summary = "레벨 맞춤 산 추천 (홈 화면)",
            description = "로그인 사용자의 온보딩/신체 정보로 체력 레벨을 산정하고, "
                    + "KOMOUNT 코스 점수 기준으로 산 3개를 추천합니다. "
                    + "온보딩을 완료하지 않은 사용자에게는 요청 좌표에서 가까운 산 10개 중 우선순위가 높은 3개를 추천합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "레벨 맞춤 산 추천 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400",
                    description = "lat 또는 lng 파라미터 누락",
                    content = @Content(schema = @Schema(implementation = ApiResponse.class))
            )
    })
    ResponseEntity<ApiResponse<List<MountainRecommendationResponse>>> getRecommendedMountains(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "사용자 현재 위치 위도 (필수)", required = true, example = "37.4533700")
            @RequestParam Double lat,
            @Parameter(description = "사용자 현재 위치 경도 (필수)", required = true, example = "126.9571678")
            @RequestParam Double lng
    );

    @Operation(
            summary = "좋아요한 산 목록 조회",
            description = "로그인한 사용자가 좋아요한 산 목록을 조회합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "좋아요한 산 목록 조회 성공"
            )
    })
    ResponseEntity<ApiResponse<PageResponse<LikedMountainResponse>>> getLikedMountains(
            @AuthenticationPrincipal Long userId,
            @PageableDefault(size = 10) Pageable pageable
    );

    @Operation(
            summary = "산 상세 정보 조회",
            description = "산의 상세 정보를 조회합니다. 코스, 교통, 편의시설, 맛집, 리뷰 정보를 포함합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "산 상세 정보 조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "산을 찾을 수 없음",
                    content = @Content(schema = @Schema(implementation = ApiResponse.class))
            )
    })
    ResponseEntity<ApiResponse<MountainDetailResponse>> getMountainDetail(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "산 ID", required = true)
            @PathVariable Long mountainId
    );

    @Operation(
            summary = "산 좋아요 토글",
            description = "로그인한 사용자가 산 좋아요를 누르거나 취소합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200",
                    description = "산 좋아요 토글 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404",
                    description = "산을 찾을 수 없음",
                    content = @Content(schema = @Schema(implementation = ApiResponse.class))
            )
    })
    ResponseEntity<ApiResponse<MountainLikeToggleResponse>> toggleMountainLike(
            @AuthenticationPrincipal Long userId,
            @Parameter(description = "산 ID", required = true)
            @PathVariable Long mountainId
    );
}
