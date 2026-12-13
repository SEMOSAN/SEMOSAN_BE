package com.semosan.api.domain.admin.service;

import com.semosan.api.domain.admin.dto.request.AdminMountainThemeActiveRequest;
import com.semosan.api.domain.admin.dto.response.AdminMountainThemeResponse;
import com.semosan.api.domain.mountain.entity.MountainThemeSetting;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import com.semosan.api.domain.mountain.repository.MountainThemeSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AdminMountainThemeService {

    private final MountainThemeSettingRepository mountainThemeSettingRepository;

    @Transactional(readOnly = true)
    public List<AdminMountainThemeResponse> getThemes() {
        Set<MountainTheme> activeThemes = mountainThemeSettingRepository.findByIsActiveTrue().stream()
                .map(MountainThemeSetting::getTheme)
                .collect(Collectors.toSet());
        return Arrays.stream(MountainTheme.values())
                .sorted(MountainTheme.BY_PRIORITY)
                .map(theme -> new AdminMountainThemeResponse(theme, activeThemes.contains(theme)))
                .toList();
    }

    @Transactional
    public void updateActive(MountainTheme theme, AdminMountainThemeActiveRequest request) {
        mountainThemeSettingRepository.findById(theme)
                .ifPresentOrElse(
                        setting -> setting.updateActive(request.isActive()),
                        () -> mountainThemeSettingRepository.save(
                                MountainThemeSetting.create(theme, request.isActive())
                        )
                );
    }
}
