package com.semosan.api.domain.admin.controller;

import com.semosan.api.common.response.ApiResponse;
import com.semosan.api.common.status.SuccessStatus;
import com.semosan.api.domain.admin.controller.docs.AdminCourseControllerDocs;
import com.semosan.api.domain.admin.dto.request.AdminCourseCreateRequest;
import com.semosan.api.domain.admin.dto.request.AdminCoursePurgeRequest;
import com.semosan.api.domain.admin.dto.response.AdminCourseDeletionImpactResponse;
import com.semosan.api.domain.admin.dto.response.AdminDeletedCourseResponse;
import com.semosan.api.domain.admin.service.AdminCourseService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/courses")
@RequiredArgsConstructor
public class AdminCourseController implements AdminCourseControllerDocs {

    private final AdminCourseService adminCourseService;

    @PostMapping
    @Override
    public ResponseEntity<ApiResponse<Long>> create(
            @Valid @RequestBody AdminCourseCreateRequest request
    ) {
        Long courseId = adminCourseService.create(request);
        return ApiResponse.success(SuccessStatus.ADMIN_COURSE_CREATE_SUCCESS, courseId);
    }

    @GetMapping("/{courseId}/deletion-impact")
    @Override
    public ResponseEntity<ApiResponse<AdminCourseDeletionImpactResponse>> getDeletionImpact(
            @PathVariable Long courseId
    ) {
        return ApiResponse.success(SuccessStatus.ADMIN_COURSE_DELETION_IMPACT_SUCCESS,
                adminCourseService.getDeletionImpact(courseId));
    }

    @GetMapping("/deleted")
    @Override
    public ResponseEntity<ApiResponse<List<AdminDeletedCourseResponse>>> getDeletedCourses() {
        return ApiResponse.success(SuccessStatus.ADMIN_DELETED_COURSE_LIST_SUCCESS,
                adminCourseService.getDeletedCourses());
    }

    @DeleteMapping("/{courseId}")
    @Override
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long courseId) {
        adminCourseService.delete(courseId);
        return ApiResponse.success(SuccessStatus.ADMIN_COURSE_DELETE_SUCCESS);
    }

    @PostMapping("/{courseId}/restore")
    @Override
    public ResponseEntity<ApiResponse<Void>> restore(@PathVariable Long courseId) {
        adminCourseService.restore(courseId);
        return ApiResponse.success(SuccessStatus.ADMIN_COURSE_RESTORE_SUCCESS);
    }

    @PostMapping("/{courseId}/purge")
    @Override
    public ResponseEntity<ApiResponse<Void>> purge(
            @PathVariable Long courseId,
            @Valid @RequestBody AdminCoursePurgeRequest request
    ) {
        adminCourseService.purge(courseId, request.confirmName());
        return ApiResponse.success(SuccessStatus.ADMIN_COURSE_PURGE_SUCCESS);
    }
}
