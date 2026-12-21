package com.semosan.api.domain.mountain.repository;

import com.semosan.api.domain.mountain.entity.Mountain;
import com.semosan.api.domain.mountain.repository.projection.MountainMapProjection;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** 실제 DB에서 지도 조회와 근처 추천 쿼리의 우선순위 처리, V51 시드를 검증한다. 데이터는 테스트마다 롤백한다. */
@SpringBootTest(classes = MountainMapQueryRepositoryTest.TestConfig.class)
@ActiveProfiles("test")
@Transactional
class MountainMapQueryRepositoryTest {

    @Autowired
    private MountainRepository mountainRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void mapQueryReturnsDisplayPriority() {
        // 국내 시드 데이터와 겹치지 않는 좌표를 쓴다.
        Long ranked = insertMountain("순위 있는 산", -30.1, -120.5, 7);
        Long unranked = insertMountain("순위 없는 산", -30.2, -120.5, null);

        assertThat(mountainRepository.findInBBoxWithUserHikingStats(-1L, -31.0, -121.0, -30.0, -120.0))
                .extracting(MountainMapProjection::getId, MountainMapProjection::getDisplayPriority)
                .containsExactly(
                        tuple(ranked, 7),
                        tuple(unranked, null)
                );
    }

    @Test
    void mapQueryExcludesMountainsJustOutsideArea() {
        Long inside = insertMountain("화면 안", -30.5, -120.01, null);
        insertMountain("화면 동쪽 밖", -30.5, -119.99, 1);
        insertMountain("화면 북쪽 밖", -29.99, -120.5, 2);

        assertThat(mountainRepository.findInBBoxWithUserHikingStats(-1L, -31.0, -121.0, -30.0, -120.0))
                .extracting(MountainMapProjection::getId)
                .containsExactly(inside);
    }

    @Test
    void findTopPriorityAmongNearestPicksByPriorityWithinNearestCandidates() {
        Long nearestUnranked = insertMountain("가장 가깝지만 순위 없음", -30.01, -120.0, null);
        Long second = insertMountain("가까운 9위", -30.02, -120.0, 9);
        Long first = insertMountain("가까운 5위", -30.03, -120.0, 5);
        insertMountain("후보 밖 1위", -31.0, -120.0, 1);
        Long hidden = insertMountain("비공개 1위", -30.0, -120.0, 1);
        jdbcTemplate.update("UPDATE mountains SET is_public = false WHERE id = ?", hidden);

        assertThat(mountainRepository.findTopPriorityAmongNearest(-30.0, -120.0, 3, 3))
                .extracting(Mountain::getId)
                .containsExactly(first, second, nearestUnranked);
        assertThat(mountainRepository.findTopPriorityAmongNearest(-30.0, -120.0, 3, 1))
                .extracting(Mountain::getId)
                .containsExactly(first);
    }

    @Test
    void seedsPriorityForAllOperatedMountains() {
        assertThat(jdbcTemplate.queryForList("""
                SELECT DISTINCT display_priority FROM mountains
                WHERE display_priority IS NOT NULL
                ORDER BY display_priority
                """, Integer.class))
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 104).boxed().toList());
    }

    private Long insertMountain(String name, double latitude, double longitude, Integer priority) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO mountains (
                    created_at, updated_at, name, address, altitude, difficulty,
                    latitude, longitude, display_priority
                )
                VALUES (now(), now(), ?, '지도 쿼리 테스트', 500, 'NORMAL', ?, ?, ?)
                RETURNING id
                """, Long.class, name, latitude, longitude, priority);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan("com.semosan.api.domain")
    @EnableJpaRepositories(basePackageClasses = MountainRepository.class)
    static class TestConfig {
    }
}
