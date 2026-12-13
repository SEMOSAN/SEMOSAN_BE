package com.semosan.api.domain.admin.service;

import com.semosan.api.domain.admin.dto.request.AdminMountainThemeActiveRequest;
import com.semosan.api.domain.admin.dto.response.AdminMountainThemeResponse;
import com.semosan.api.domain.mountain.entity.MountainThemeSetting;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import com.semosan.api.domain.mountain.repository.MountainThemeSettingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminMountainThemeServiceTest {

    @Mock
    private MountainThemeSettingRepository mountainThemeSettingRepository;

    @InjectMocks
    private AdminMountainThemeService adminMountainThemeService;

    @Test
    void getThemesReturnsEveryThemeWithActiveFlag() {
        when(mountainThemeSettingRepository.findByIsActiveTrue())
                .thenReturn(List.of(MountainThemeSetting.create(MountainTheme.SNOW, true)));

        List<AdminMountainThemeResponse> result = adminMountainThemeService.getThemes();

        assertThat(result).containsExactly(
                new AdminMountainThemeResponse(MountainTheme.SUNRISE, false),
                new AdminMountainThemeResponse(MountainTheme.SNOW, true)
        );
    }

    @Test
    void updateActiveChangesExistingSetting() {
        MountainThemeSetting setting = MountainThemeSetting.create(MountainTheme.SUNRISE, false);
        when(mountainThemeSettingRepository.findById(MountainTheme.SUNRISE)).thenReturn(Optional.of(setting));

        adminMountainThemeService.updateActive(MountainTheme.SUNRISE, new AdminMountainThemeActiveRequest(true));

        assertThat(setting.isActive()).isTrue();
        verify(mountainThemeSettingRepository, never()).save(any());
    }

    @Test
    void updateActiveCreatesSettingWhenMissing() {
        when(mountainThemeSettingRepository.findById(MountainTheme.SNOW)).thenReturn(Optional.empty());

        adminMountainThemeService.updateActive(MountainTheme.SNOW, new AdminMountainThemeActiveRequest(true));

        ArgumentCaptor<MountainThemeSetting> captor = ArgumentCaptor.forClass(MountainThemeSetting.class);
        verify(mountainThemeSettingRepository).save(captor.capture());
        assertThat(captor.getValue().getTheme()).isEqualTo(MountainTheme.SNOW);
        assertThat(captor.getValue().isActive()).isTrue();
    }
}
