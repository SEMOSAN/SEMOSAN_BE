package com.semosan.api.domain.admin.controller;

import com.semosan.api.common.response.ApiResponse;
import com.semosan.api.common.status.SuccessStatus;
import com.semosan.api.domain.admin.dto.request.AdminMountainThemeActiveRequest;
import com.semosan.api.domain.admin.dto.response.AdminMountainThemeResponse;
import com.semosan.api.domain.admin.service.AdminMountainThemeService;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminMountainThemeControllerTest {

    @Mock
    private AdminMountainThemeService adminMountainThemeService;

    @InjectMocks
    private AdminMountainThemeController adminMountainThemeController;

    @Test
    void getThemesReturnsSuccessResponse() {
        List<AdminMountainThemeResponse> themes = List.of(
                new AdminMountainThemeResponse(MountainTheme.SUNRISE, true),
                new AdminMountainThemeResponse(MountainTheme.SNOW, false)
        );
        when(adminMountainThemeService.getThemes()).thenReturn(themes);

        ResponseEntity<ApiResponse<List<AdminMountainThemeResponse>>> response =
                adminMountainThemeController.getThemes();

        assertThat(response.getStatusCode())
                .isEqualTo(SuccessStatus.ADMIN_MOUNTAIN_THEME_LIST_SUCCESS.getHttpStatus());
        assertThat(response.getBody().getData()).isSameAs(themes);
    }

    @Test
    void updateActiveDelegatesToService() {
        AdminMountainThemeActiveRequest request = new AdminMountainThemeActiveRequest(true);

        ResponseEntity<ApiResponse<Void>> response =
                adminMountainThemeController.updateActive(MountainTheme.SUNRISE, request);

        assertThat(response.getStatusCode())
                .isEqualTo(SuccessStatus.ADMIN_MOUNTAIN_THEME_UPDATE_SUCCESS.getHttpStatus());
        verify(adminMountainThemeService).updateActive(MountainTheme.SUNRISE, request);
    }
}
