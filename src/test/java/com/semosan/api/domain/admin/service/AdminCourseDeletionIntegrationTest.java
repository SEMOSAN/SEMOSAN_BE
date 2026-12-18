package com.semosan.api.domain.admin.service;

import com.semosan.api.common.config.FirebaseConfig;
import com.semosan.api.common.exception.GeneralException;
import com.semosan.api.common.status.ErrorStatus;
import com.semosan.api.domain.admin.dto.request.AdminCourseCreateRequest;
import com.semosan.api.domain.admin.dto.response.AdminCourseDeletionImpactResponse;
import com.semosan.api.domain.admin.dto.response.AdminDeletedCourseResponse;
import com.semosan.api.domain.hiking.repository.HikingRecordRepository;
import com.semosan.api.domain.mountain.dto.response.MountainDetailResponse;
import com.semosan.api.domain.mountain.entity.Course;
import com.semosan.api.domain.mountain.enums.Difficulty;
import com.semosan.api.domain.mountain.repository.CourseRepository;
import com.semosan.api.domain.mountain.repository.MountainDetailQueryRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 실제 PostgreSQL 스키마에서 코스 숨김·복구·영구 삭제를 검증한다.
 *
 * - 숨김: 사용자 데이터는 그대로 두고, 사용자 노출 쿼리에서만 코스가 빠지는지
 * - 영구 삭제: 코스를 참조하는 모든 테이블에 row 를 하나씩 만들고 지운 뒤 남은 row 가 없는지(FK 삭제 순서)
 *
 * (@Transactional 로 테스트 후 롤백)
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AdminCourseDeletionIntegrationTest {

    @MockitoBean
    private FirebaseConfig firebaseConfig;

    @Autowired
    private AdminCourseService adminCourseService;

    @Autowired
    private CourseRepository courseRepository;

    @Autowired
    private MountainDetailQueryRepository mountainDetailQueryRepository;

    @Autowired
    private HikingRecordRepository hikingRecordRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    private Long userId;
    private Long mountainId;
    private Long courseId;
    private Long otherCourseId;

    private static final String COURSE_NAME = "삭제 대상 코스";

    @BeforeEach
    void setUp() {
        userId = insertUser();
        mountainId = insertMountain();
        courseId = createCourse(COURSE_NAME);
        otherCourseId = createCourse("남아야 하는 코스");
        entityManager.flush();
    }

    @Test
    void hideKeepsUserDataAndRemovesCourseOnlyFromUserFacingQueries() {
        Long hikingRecordId = insertHikingRecord(courseId, null);
        insertReview(courseId);
        insertCourseLike(courseId);

        adminCourseService.delete(courseId);
        entityManager.flush();
        entityManager.clear();

        // 사용자 데이터와 코스 row 는 그대로
        assertThat(count("courses", "id", courseId)).isOne();
        assertThat(count("hiking_records", "id", hikingRecordId)).isOne();
        assertThat(count("reviews", "course_id", courseId)).isOne();
        assertThat(count("course_likes", "course_id", courseId)).isOne();

        // 산 상세 코스 목록·새 트래킹 코스 목록·추천·어드민 목록에서는 빠진다
        MountainDetailResponse detail = mountainDetailQueryRepository.findDetailByMountainId(mountainId).orElseThrow();
        assertThat(detail.courses()).extracting(MountainDetailResponse.CourseInfo::courseId)
                .containsExactly(otherCourseId);
        assertThat(courseRepository.findVisibleByMountainIdOrderByIdAsc(mountainId))
                .extracting(Course::getId).containsExactly(otherCourseId);
        assertThat(courseRepository.findVisibleByMountainId(mountainId))
                .extracting(Course::getId).containsExactly(otherCourseId);
        assertThat(courseRepository.findAllWithMountainForRecommendation())
                .extracting(Course::getId).doesNotContain(courseId).contains(otherCourseId);
        assertThat(courseRepository.countVisibleByMountainIds(List.of(mountainId)))
                .singleElement().satisfies(row -> assertThat(row[1]).isEqualTo(1L));

        // 기존 기록·리뷰에서는 코스명이 그대로 보이고, 기록 상세가 경로를 그릴 수 있게 코스 상세도 조회된다
        assertThat(courseRepository.findCourseDetailById(courseId)).isPresent();
        assertThat(hikingRecordRepository.findWithMountainAndCourseById(hikingRecordId).orElseThrow()
                .getCourse().getName()).isEqualTo(COURSE_NAME);
        assertThat(detail.reviews()).extracting(MountainDetailResponse.ReviewInfo::courseName)
                .containsExactly(COURSE_NAME);

        // 삭제된 코스 목록에 영향도와 함께 나온다
        List<AdminDeletedCourseResponse> deleted = adminCourseService.getDeletedCourses();
        assertThat(deleted).filteredOn(d -> d.courseId().equals(courseId)).singleElement().satisfies(d -> {
            assertThat(d.deletedAt()).isNotNull();
            assertThat(d.impact().hikingRecords()).isEqualTo(1);
            assertThat(d.impact().reviews()).isEqualTo(1);
        });
    }

    @Test
    void hideIsAllowedWhileTrackingIsInProgress() {
        insertTrackingSession(courseId, "IN_PROGRESS");

        adminCourseService.delete(courseId);
        entityManager.flush();

        assertThat(isHidden(courseId)).isTrue();
    }

    @Test
    void restoreMakesHiddenCourseVisibleAgain() {
        adminCourseService.delete(courseId);
        entityManager.flush();

        adminCourseService.restore(courseId);
        entityManager.flush();
        entityManager.clear();

        assertThat(isHidden(courseId)).isFalse();
        assertThat(courseRepository.findVisibleByMountainIdOrderByIdAsc(mountainId))
                .extracting(Course::getId).contains(courseId);
    }

    @Test
    void purgeRemovesEveryLinkedRowAndTheCourse() {
        Long sessionId = insertTrackingSession(courseId, "COMPLETED");
        insertTrackingPoint(sessionId);
        insertTrackingPhoto(sessionId);
        Long hikingRecordId = insertHikingRecord(courseId, sessionId);
        insertHikingMember(hikingRecordId);
        insertDifficultyFeedback(hikingRecordId, courseId);
        Long postId = insertRecordPost(hikingRecordId);
        Long parentCommentId = insertComment(postId, null);
        insertComment(postId, parentCommentId);
        insertPostLike(postId);
        insertPostImage(postId);
        insertReview(courseId);
        insertCourseLike(courseId);
        // 다른 코스 데이터는 지워지면 안 된다
        insertReview(otherCourseId);
        Long otherRecordId = insertHikingRecord(otherCourseId, null);

        AdminCourseDeletionImpactResponse impact = adminCourseService.getDeletionImpact(courseId);
        assertThat(impact.hikingRecords()).isEqualTo(1);
        assertThat(impact.trackingSessions()).isEqualTo(1);
        assertThat(impact.trackingPhotos()).isEqualTo(1);
        assertThat(impact.recordPosts()).isEqualTo(1);
        assertThat(impact.recordPostComments()).isEqualTo(2);
        assertThat(impact.reviews()).isEqualTo(1);
        assertThat(impact.difficultyFeedbacks()).isEqualTo(1);
        assertThat(impact.courseLikes()).isEqualTo(1);
        assertThat(impact.hasLinkedData()).isTrue();
        assertThat(impact.deletable()).isTrue();

        adminCourseService.delete(courseId);
        adminCourseService.purge(courseId, COURSE_NAME);
        entityManager.clear();

        assertThat(count("courses", "id", courseId)).isZero();
        assertThat(count("tracking_sessions", "id", sessionId)).isZero();
        assertThat(count("tracking_points", "tracking_session_id", sessionId)).isZero();
        assertThat(count("tracking_photos", "tracking_session_id", sessionId)).isZero();
        assertThat(count("hiking_records", "id", hikingRecordId)).isZero();
        assertThat(count("hiking_members", "hiking_record_id", hikingRecordId)).isZero();
        assertThat(count("course_difficulty_feedbacks", "course_id", courseId)).isZero();
        assertThat(count("record_posts", "id", postId)).isZero();
        assertThat(count("posts", "id", postId)).isZero();
        assertThat(count("comments", "post_id", postId)).isZero();
        assertThat(count("post_likes", "post_id", postId)).isZero();
        assertThat(count("post_images", "post_id", postId)).isZero();
        assertThat(count("reviews", "course_id", courseId)).isZero();
        assertThat(count("course_likes", "course_id", courseId)).isZero();

        assertThat(count("courses", "id", otherCourseId)).isOne();
        assertThat(count("reviews", "course_id", otherCourseId)).isOne();
        assertThat(count("hiking_records", "id", otherRecordId)).isOne();
        assertThat(count("users", "id", userId)).isOne();
    }

    @Test
    void purgeIsRejectedForCourseThatIsNotHidden() {
        assertThatThrownBy(() -> adminCourseService.purge(courseId, COURSE_NAME))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.ADMIN_COURSE_NOT_DELETED);
        assertThat(count("courses", "id", courseId)).isOne();
    }

    @Test
    void purgeIsRejectedWhileTrackingIsInProgress() {
        Long sessionId = insertTrackingSession(courseId, "IN_PROGRESS");
        adminCourseService.delete(courseId);

        assertThat(adminCourseService.getDeletionImpact(courseId).deletable()).isFalse();
        assertThatThrownBy(() -> adminCourseService.purge(courseId, COURSE_NAME))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.ADMIN_COURSE_TRACKING_IN_PROGRESS);
        assertThat(count("tracking_sessions", "id", sessionId)).isOne();
        assertThat(count("courses", "id", courseId)).isOne();
    }

    private boolean isHidden(Long id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT deleted_at IS NOT NULL FROM courses WHERE id = ?", Boolean.class, id));
    }

    // ---------------------------------------------------------------- fixtures

    private long count(String table, String column, Long id) {
        Long result = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM " + table + " WHERE " + column + " = ?", Long.class, id);
        return result == null ? 0 : result;
    }

    private Long createCourse(String name) {
        return adminCourseService.create(new AdminCourseCreateRequest(
                mountainId, name, Difficulty.EASY, 60,
                List.of(
                        new AdminCourseCreateRequest.PointRequest(37.5, 127.0),
                        new AdminCourseCreateRequest.PointRequest(37.501, 127.0)
                ),
                null, null, null));
    }

    private Long insertUser() {
        return jdbcTemplate.queryForObject("""
                INSERT INTO users (
                    created_at, updated_at, device_type, onboarding_status, oauth_id, oauth_provider,
                    is_deleted, name
                )
                VALUES (now(), now(), 'IOS', 'INCOMPLETE', ?, 'TEST', false, '테스터')
                RETURNING id
                """, Long.class, "course-force-delete-test-" + System.nanoTime());
    }

    private Long insertMountain() {
        return jdbcTemplate.queryForObject("""
                INSERT INTO mountains (
                    created_at, updated_at, name, address, altitude, difficulty, duration,
                    image_urls, latitude, longitude, is_public
                )
                VALUES (now(), now(), '테스트산', '서울 테스트구', 123.4, 'NORMAL', 90,
                        '[]'::jsonb, 37.5, 127.0, true)
                RETURNING id
                """, Long.class);
    }

    private Long insertTrackingSession(Long courseId, String status) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO tracking_sessions (
                    created_at, updated_at, user_id, mountain_id, course_id, is_free_recording,
                    status, started_at, paused_seconds_total
                )
                VALUES (now(), now(), ?, ?, ?, false, ?, now(), 0)
                RETURNING id
                """, Long.class, userId, mountainId, courseId, status);
    }

    private void insertTrackingPoint(Long sessionId) {
        jdbcTemplate.update("""
                INSERT INTO tracking_points (
                    created_at, updated_at, tracking_session_id, location, altitude, recorded_at
                )
                VALUES (now(), now(), ?, ST_SetSRID(ST_MakePoint(127.0, 37.5), 4326)::geography, 100, now())
                """, sessionId);
    }

    private void insertTrackingPhoto(Long sessionId) {
        jdbcTemplate.update("""
                INSERT INTO tracking_photos (
                    created_at, updated_at, tracking_session_id, milestone_index, milestone_distance_m,
                    image_url, captured_at, lat, lng, altitude
                )
                VALUES (now(), now(), ?, 0, 100, 'https://example.com/p.jpg', now(), 37.5, 127.0, 100)
                """, sessionId);
    }

    private Long insertHikingRecord(Long courseId, Long sessionId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO hiking_records (
                    created_at, updated_at, mountain_id, course_id, tracking_session_id,
                    duration, max_altitude, calories, paused_seconds_total
                )
                VALUES (now(), now(), ?, ?, ?, 3600, 123.4, 300, 0)
                RETURNING id
                """, Long.class, mountainId, courseId, sessionId);
    }

    private void insertHikingMember(Long hikingRecordId) {
        jdbcTemplate.update("""
                INSERT INTO hiking_members (created_at, updated_at, hiking_record_id, user_id)
                VALUES (now(), now(), ?, ?)
                """, hikingRecordId, userId);
    }

    private void insertDifficultyFeedback(Long hikingRecordId, Long courseId) {
        jdbcTemplate.update("""
                INSERT INTO course_difficulty_feedbacks (
                    created_at, updated_at, hiking_record_id, user_id, course_id, guide_difficulty, comparison
                )
                VALUES (now(), now(), ?, ?, ?, 'EASY', 'SIMILAR')
                """, hikingRecordId, userId, courseId);
    }

    private Long insertRecordPost(Long hikingRecordId) {
        Long postId = jdbcTemplate.queryForObject("""
                INSERT INTO posts (post_type, created_at, updated_at, content, is_deleted, view_count, author_id)
                VALUES ('RECORD', now(), now(), '본문', false, 0, ?)
                RETURNING id
                """, Long.class, userId);
        jdbcTemplate.update("INSERT INTO record_posts (id, hiking_record_id) VALUES (?, ?)", postId, hikingRecordId);
        return postId;
    }

    private Long insertComment(Long postId, Long parentId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO comments (created_at, updated_at, content, is_deleted, author_id, parent_id, post_id)
                VALUES (now(), now(), '댓글', false, ?, ?, ?)
                RETURNING id
                """, Long.class, userId, parentId, postId);
    }

    private void insertPostLike(Long postId) {
        jdbcTemplate.update("""
                INSERT INTO post_likes (created_at, updated_at, post_id, user_id)
                VALUES (now(), now(), ?, ?)
                """, postId, userId);
    }

    private void insertPostImage(Long postId) {
        jdbcTemplate.update("""
                INSERT INTO post_images (created_at, updated_at, image_url, is_main, sort_order, post_id)
                VALUES (now(), now(), 'https://example.com/i.jpg', true, 0, ?)
                """, postId);
    }

    private void insertReview(Long courseId) {
        jdbcTemplate.update("""
                INSERT INTO reviews (created_at, updated_at, content, difficulty, course_id, mountain_id, user_id)
                VALUES (now(), now(), '리뷰', 'EASY', ?, ?, ?)
                """, courseId, mountainId, userId);
    }

    private void insertCourseLike(Long courseId) {
        jdbcTemplate.update("""
                INSERT INTO course_likes (created_at, updated_at, user_id, course_id)
                VALUES (now(), now(), ?, ?)
                """, userId, courseId);
    }
}
