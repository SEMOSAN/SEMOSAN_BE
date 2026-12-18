package com.semosan.api.domain.admin.controller.docs;

import com.semosan.api.common.response.ApiResponse;
import com.semosan.api.domain.admin.dto.request.AdminCourseCreateRequest;
import com.semosan.api.domain.admin.dto.request.AdminCoursePurgeRequest;
import com.semosan.api.domain.admin.dto.response.AdminCourseDeletionImpactResponse;
import com.semosan.api.domain.admin.dto.response.AdminDeletedCourseResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@Tag(name = "Admin Course", description = "관리자 코스 API")
public interface AdminCourseControllerDocs {

    @Operation(
            summary = "코스 생성",
            description = "지도에서 찍은 좌표 목록으로 코스를 만듭니다.\n\n"
                    + "- `distance` 는 요청에 담지 않습니다. 서버가 좌표로 직접 계산합니다 "
                    + "(트래킹 누적 거리와 같은 공식이어야 마일스톤 푸시 지점이 맞습니다).\n"
                    + "- 고도는 저장하지 않습니다. 지도 클릭으로는 위경도만 얻기 때문입니다. "
                    + "그래서 이 코스의 경사도 세그먼트는 빈 배열로 나갑니다.\n"
                    + "- `summitPointIndex` 로 좌표 하나를 정상으로 지정할 수 있습니다. "
                    + "지정하지 않으면 사진 마일스톤이 정상 기준이 아니라 거리 4등분으로 fallback 됩니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "201", description = "코스 생성 성공 (data 는 생성된 courseId)"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400", description = "정상 지점 인덱스가 좌표 범위를 벗어남"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404", description = "산을 찾을 수 없음"
            )
    })
    ResponseEntity<ApiResponse<Long>> create(@Valid @RequestBody AdminCourseCreateRequest request);

    @Operation(
            summary = "코스 삭제 영향도 조회",
            description = "코스를 영구 삭제하면 함께 지워지는 사용자 데이터 건수를 돌려줍니다. "
                    + "어드민은 삭제·영구 삭제 팝업에 이 값을 그대로 보여줍니다.\n\n"
                    + "- `deletable` 이 false 면(진행 중·일시정지 트래킹 존재) 영구 삭제가 거부됩니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200", description = "조회 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404", description = "코스를 찾을 수 없음"
            )
    })
    ResponseEntity<ApiResponse<AdminCourseDeletionImpactResponse>> getDeletionImpact(@PathVariable Long courseId);

    @Operation(
            summary = "삭제된 코스 목록",
            description = "숨긴 코스를 최근에 숨긴 순으로 돌려줍니다. 각 코스의 영구 삭제 영향도(`impact`)를 함께 담습니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200", description = "조회 성공"
            )
    })
    ResponseEntity<ApiResponse<List<AdminDeletedCourseResponse>>> getDeletedCourses();

    @Operation(
            summary = "코스 삭제(숨김)",
            description = "코스를 숨깁니다. 연결된 사용자 데이터는 지우지 않습니다.\n\n"
                    + "- 숨긴 코스는 산 상세 코스 목록, 코스 추천, 트래킹 코스 선택·시작, 코스 좋아요에서 빠집니다.\n"
                    + "- 기존 등산 기록·리뷰·기록 게시글에서는 코스명이 그대로 보입니다. "
                    + "앱의 기록 상세·진행 중 트래킹이 코스 경로를 그려야 해서 코스 상세는 계속 조회됩니다.\n"
                    + "- 진행 중인 트래킹은 그대로 끝낼 수 있습니다.\n"
                    + "- 이미 숨긴 코스면 아무것도 하지 않습니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200", description = "숨김 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404", description = "코스를 찾을 수 없음"
            )
    })
    ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long courseId);

    @Operation(
            summary = "삭제된 코스 복구",
            description = "숨긴 코스를 다시 노출합니다. 숨기지 않은 코스면 아무것도 하지 않습니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200", description = "복구 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404", description = "코스를 찾을 수 없음"
            )
    })
    ResponseEntity<ApiResponse<Void>> restore(@PathVariable Long courseId);

    @Operation(
            summary = "코스 영구 삭제",
            description = "숨긴 코스를 연결된 사용자 데이터와 함께 지웁니다. 되돌릴 수 없습니다.\n\n"
                    + "- 등산 기록(+함께 간 멤버), 기록 게시글(+댓글·좋아요·이미지), 트래킹 세션(+GPS 좌표·사진), "
                    + "리뷰, 난이도 피드백, 코스 좋아요를 한 트랜잭션에서 모두 지운 뒤 코스를 지웁니다. MinIO 이미지 파일은 지우지 않습니다.\n"
                    + "- `confirmName` 이 코스명과 정확히 같아야 합니다.\n"
                    + "- 숨기지 않은 코스는 409(ADM_409_3), 진행 중·일시정지 트래킹이 있으면 409(ADM_409_2)로 거부합니다."
    )
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "200", description = "영구 삭제 성공"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "400", description = "입력한 코스명이 일치하지 않음"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "404", description = "코스를 찾을 수 없음"
            ),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(
                    responseCode = "409", description = "숨기지 않은 코스, 트래킹 진행 중, 또는 삭제 중 데이터가 새로 연결됨"
            )
    })
    ResponseEntity<ApiResponse<Void>> purge(
            @PathVariable Long courseId,
            @Valid @RequestBody AdminCoursePurgeRequest request
    );
}
