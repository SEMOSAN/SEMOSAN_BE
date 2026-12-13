package com.semosan.api.domain.mountain.dto.response;

import com.semosan.api.domain.mountain.enums.MountainTheme;

import java.util.List;

public record MountainMapListResponse(
        Boolean hasHikingRecord,
        List<MountainTheme> activeThemes,
        List<MountainMapResponse> mountains
) {

    public static MountainMapListResponse of(
            boolean hasHikingRecord,
            List<MountainTheme> activeThemes,
            List<MountainMapResponse> mountains
    ) {
        return new MountainMapListResponse(hasHikingRecord, activeThemes, mountains);
    }
}
