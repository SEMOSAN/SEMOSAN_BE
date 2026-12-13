package com.semosan.api.domain.admin.dto.response;

import com.semosan.api.domain.mountain.enums.MountainTheme;

public record AdminMountainThemeResponse(
        MountainTheme theme,
        boolean isActive
) {
}
