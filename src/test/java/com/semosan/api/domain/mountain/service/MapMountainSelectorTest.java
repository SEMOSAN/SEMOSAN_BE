package com.semosan.api.domain.mountain.service;

import com.semosan.api.domain.mountain.repository.projection.MountainMapProjection;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MapMountainSelectorTest {

    private static final MountainMapProjection BUKHAN = mountain(2L, 37.6584, 126.9779, 1);
    private static final MountainMapProjection DOBONG = mountain(3L, 37.7016, 127.0154, 12);
    private static final MountainMapProjection GWANAK = mountain(1L, 37.4450, 126.9642, 2);

    @Test
    void keepsOnlyTopPriorityMountainPerCellWhenZoomedOut() {
        List<MountainMapProjection> result = select(List.of(GWANAK, BUKHAN, DOBONG), Set.of(), 8.0, 8.0);

        assertThat(result).containsExactly(BUKHAN);
    }

    @Test
    void showsHiddenMountainsWhenZoomedIn() {
        List<MountainMapProjection> result = select(List.of(GWANAK, BUKHAN, DOBONG), Set.of(), 0.1, 0.1);

        assertThat(result).containsExactly(GWANAK, BUKHAN, DOBONG);
    }

    @Test
    void alwaysIncludesGivenMountainsWithoutReplacingTopPriority() {
        List<MountainMapProjection> result = select(List.of(GWANAK, BUKHAN, DOBONG), Set.of(3L), 8.0, 8.0);

        assertThat(result).containsExactly(BUKHAN, DOBONG);
    }

    @Test
    void ranksMountainWithoutPriorityLastAndBreaksTiesById() {
        MountainMapProjection unrankedFirst = mountain(10L, 37.65, 126.97, null);
        MountainMapProjection unrankedSecond = mountain(11L, 37.65, 126.97, null);

        assertThat(select(List.of(unrankedFirst, DOBONG), Set.of(), 8.0, 8.0)).containsExactly(DOBONG);
        assertThat(select(List.of(unrankedSecond, unrankedFirst), Set.of(), 8.0, 8.0))
                .containsExactly(unrankedFirst);
    }

    @Test
    void returnsAllMountainsWhenAreaHasNoSize() {
        List<MountainMapProjection> mountains = List.of(GWANAK, BUKHAN);

        assertThat(select(mountains, Set.of(), 0, 1.0)).isEqualTo(mountains);
        assertThat(select(mountains, Set.of(), 1.0, 0)).isEqualTo(mountains);
    }

    private static List<MountainMapProjection> select(
            List<MountainMapProjection> mountains, Set<Long> alwaysVisibleIds, double latSpan, double lngSpan
    ) {
        return MapMountainSelector.select(mountains, alwaysVisibleIds, latSpan, lngSpan);
    }

    private static MountainMapProjection mountain(Long id, double latitude, double longitude, Integer priority) {
        return new TestMountain(id, "산" + id, latitude, longitude, 0L, null, priority);
    }

    private record TestMountain(
            Long getId, String getName, Double getLatitude, Double getLongitude,
            Long getVisitCount, String getImageUrl, Integer getDisplayPriority
    ) implements MountainMapProjection {
    }
}
