package com.semosan.api.domain.mountain.dto.response;

import com.semosan.api.domain.mountain.enums.MountainTheme;
import com.semosan.api.domain.mountain.repository.projection.MountainMapProjection;

import java.util.List;

public record MountainMapResponse(
        Long id,
        String name,
        Double latitude,
        Double longitude,
        Boolean visited,
        Long visitCount,
        String imageUrl,
        List<MountainTheme> themes
) {

    public static MountainMapResponse from(MountainMapProjection projection, List<MountainTheme> themes) {
        long count = projection.getVisitCount() == null ? 0L : projection.getVisitCount();
        return new MountainMapResponse(
                projection.getId(),
                projection.getName(),
                projection.getLatitude(),
                projection.getLongitude(),
                count > 0,
                count,
                projection.getImageUrl(),
                themes
        );
    }
}
