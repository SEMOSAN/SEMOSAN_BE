package com.semosan.api.domain.mountain.repository;

import com.semosan.api.domain.mountain.entity.Mountain;
import com.semosan.api.domain.mountain.entity.MountainThemeSetting;
import com.semosan.api.domain.mountain.entity.MountainThemeSpot;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** 실제 DB에서 테마 조회 쿼리와 엔티티 매핑을 검증한다. 데이터는 테스트마다 롤백한다. */
@SpringBootTest(classes = MountainThemeQueryRepositoryTest.TestConfig.class)
@ActiveProfiles("test")
@Transactional
class MountainThemeQueryRepositoryTest {

    private static final String KEYWORD = "테마쿼리검증";

    @Autowired
    private MountainRepository mountainRepository;

    @Autowired
    private MountainThemeSpotRepository mountainThemeSpotRepository;

    @Autowired
    private MountainThemeSettingRepository mountainThemeSettingRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void findPublicByThemeOrdersByDisplayOrderAndExcludesPrivateAndOtherThemes() {
        Long second = insertMountain("둘째", true);
        Long first = insertMountain("첫째", true);
        Long hidden = insertMountain("비공개", false);
        Long otherTheme = insertMountain("다른 테마", true);
        insertSpot(second, MountainTheme.SNOW, 100_002);
        insertSpot(first, MountainTheme.SNOW, 100_001);
        insertSpot(hidden, MountainTheme.SNOW, 100_000);
        insertSpot(otherTheme, MountainTheme.SUNRISE, 100_000);
        Set<Long> inserted = Set.of(second, first, hidden, otherTheme);

        Page<Mountain> result = mountainRepository.findPublicByTheme(MountainTheme.SNOW, PageRequest.of(0, 1_000));

        assertThat(result.getContent())
                .extracting(Mountain::getId)
                .filteredOn(inserted::contains)
                .containsExactly(first, second);
        assertThat(result.getTotalElements()).isEqualTo(result.getContent().size());
    }

    @Test
    void searchByKeywordAndThemeAppliesKeywordThemeVisibilityAndSort() {
        Long snowB = insertMountain(KEYWORD + " 나", true);
        Long snowA = insertMountain(KEYWORD + " 가", true);
        Long sunrise = insertMountain(KEYWORD + " 해돋이", true);
        insertMountain(KEYWORD + " 테마 없음", true);
        Long hidden = insertMountain(KEYWORD + " 비공개", false);
        insertSpot(snowB, MountainTheme.SNOW, 1);
        insertSpot(snowA, MountainTheme.SNOW, 2);
        insertSpot(sunrise, MountainTheme.SUNRISE, 1);
        insertSpot(hidden, MountainTheme.SNOW, 3);

        Page<Mountain> result = mountainRepository.searchByKeywordAndTheme(
                KEYWORD, MountainTheme.SNOW, PageRequest.of(0, 10, Sort.by("name"))
        );

        assertThat(result.getContent()).extracting(Mountain::getId).containsExactly(snowA, snowB);
        assertThat(result.getTotalElements()).isEqualTo(2);
    }

    @Test
    void findByThemesAndMountainIdsReturnsOnlyRequestedThemesAndMountains() {
        Long both = insertMountain("둘 다", true);
        Long snowOnly = insertMountain("설산만", true);
        Long excluded = insertMountain("대상 아님", true);
        insertSpot(both, MountainTheme.SNOW, 1);
        insertSpot(both, MountainTheme.SUNRISE, 1);
        insertSpot(snowOnly, MountainTheme.SNOW, 2);
        insertSpot(excluded, MountainTheme.SUNRISE, 2);

        List<MountainThemeSpot> result = mountainThemeSpotRepository.findByThemesAndMountainIds(
                List.of(MountainTheme.SUNRISE), List.of(both, snowOnly)
        );

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getMountain().getId()).isEqualTo(both);
        assertThat(result.getFirst().getTheme()).isEqualTo(MountainTheme.SUNRISE);
    }

    @Test
    void findByIsActiveTrueReturnsOnlyActiveSettings() {
        jdbcTemplate.update("UPDATE mountain_theme_settings SET is_active = (theme = 'SNOW')");

        assertThat(mountainThemeSettingRepository.findByIsActiveTrue())
                .extracting(MountainThemeSetting::getTheme)
                .containsExactly(MountainTheme.SNOW);
    }

    private Long insertMountain(String name, boolean isPublic) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO mountains (
                    created_at, updated_at, name, address, altitude, difficulty, is_public
                )
                VALUES (now(), now(), ?, '테마 쿼리 테스트', 500, 'NORMAL', ?)
                RETURNING id
                """, Long.class, name, isPublic);
    }

    private void insertSpot(Long mountainId, MountainTheme theme, int displayOrder) {
        jdbcTemplate.update("""
                INSERT INTO mountain_themes (created_at, updated_at, mountain_id, theme, display_order)
                VALUES (now(), now(), ?, ?, ?)
                """, mountainId, theme.name(), displayOrder);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan("com.semosan.api.domain")
    @EnableJpaRepositories(basePackageClasses = MountainRepository.class)
    static class TestConfig {
    }
}
