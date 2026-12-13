package com.semosan.api.domain.admin.controller;

import com.semosan.api.common.response.ApiResponse;
import com.semosan.api.common.status.SuccessStatus;
import com.semosan.api.domain.admin.controller.docs.AdminMountainThemeControllerDocs;
import com.semosan.api.domain.admin.dto.request.AdminMountainThemeActiveRequest;
import com.semosan.api.domain.admin.dto.response.AdminMountainThemeResponse;
import com.semosan.api.domain.admin.service.AdminMountainThemeService;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/mountain-themes")
@RequiredArgsConstructor
public class AdminMountainThemeController implements AdminMountainThemeControllerDocs {

    private final AdminMountainThemeService adminMountainThemeService;

    @GetMapping
    @Override
    public ResponseEntity<ApiResponse<List<AdminMountainThemeResponse>>> getThemes() {
        return ApiResponse.success(
                SuccessStatus.ADMIN_MOUNTAIN_THEME_LIST_SUCCESS,
                adminMountainThemeService.getThemes()
        );
    }

    @PatchMapping("/{theme}")
    @Override
    public ResponseEntity<ApiResponse<Void>> updateActive(
            @PathVariable MountainTheme theme,
            @Valid @RequestBody AdminMountainThemeActiveRequest request
    ) {
        adminMountainThemeService.updateActive(theme, request);
        return ApiResponse.success(SuccessStatus.ADMIN_MOUNTAIN_THEME_UPDATE_SUCCESS);
    }
}
