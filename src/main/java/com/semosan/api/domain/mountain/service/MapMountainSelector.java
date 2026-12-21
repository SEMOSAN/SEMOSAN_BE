package com.semosan.api.domain.mountain.service;

import com.semosan.api.domain.mountain.repository.projection.MountainMapProjection;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

/**
 * 지도에 산이 겹쳐 뜨지 않도록 조회 범위를 칸으로 나눠 칸마다 우선순위가 가장 높은 산만 고른다.
 * 확대하면 칸이 차지하는 실제 면적이 작아져 가려졌던 산이 나온다.
 */
final class MapMountainSelector {

    // 화면 하나에 들어가는 대략적인 칸 수. 늘리면 산이 더 많이 보인다.
    private static final int COLUMNS = 4;
    private static final int ROWS = 5;

    private static final Comparator<MountainMapProjection> BY_PRIORITY = Comparator
            .comparing(MountainMapProjection::getDisplayPriority, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(MountainMapProjection::getId);

    private MapMountainSelector() {
    }

    /**
     * @param alwaysVisibleIds 우선순위와 상관없이 항상 포함할 산
     * @return 고른 산. 입력 순서를 유지한다.
     */
    static List<MountainMapProjection> select(
            List<MountainMapProjection> mountains,
            Set<Long> alwaysVisibleIds,
            double latSpan,
            double lngSpan
    ) {
        // 면적이 없는 범위는 칸으로 나눌 수 없다.
        if (latSpan <= 0 || lngSpan <= 0) {
            return mountains;
        }
        double cellHeight = cellSize(latSpan, ROWS);
        double cellWidth = cellSize(lngSpan, COLUMNS);

        Map<Cell, MountainMapProjection> topByCell = mountains.stream()
                .collect(Collectors.toMap(
                        mountain -> Cell.of(mountain, cellHeight, cellWidth),
                        mountain -> mountain,
                        BinaryOperator.minBy(BY_PRIORITY)
                ));

        Set<Long> selectedIds = new HashSet<>(alwaysVisibleIds);
        topByCell.values().forEach(mountain -> selectedIds.add(mountain.getId()));
        return mountains.stream()
                .filter(mountain -> selectedIds.contains(mountain.getId()))
                .toList();
    }

    // 칸 크기를 2의 거듭제곱으로 맞추고 칸 위치를 위경도 0 기준으로 고정한다.
    // 화면 기준으로 나누면 지도를 조금만 움직여도 칸 경계가 바뀌어 산이 깜빡인다.
    private static double cellSize(double span, int count) {
        return Math.pow(2, Math.round(Math.log(span / count) / Math.log(2)));
    }

    private record Cell(long row, long column) {

        private static Cell of(MountainMapProjection mountain, double height, double width) {
            return new Cell(
                    (long) Math.floor(mountain.getLatitude() / height),
                    (long) Math.floor(mountain.getLongitude() / width)
            );
        }
    }
}
