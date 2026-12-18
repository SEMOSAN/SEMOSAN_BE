package com.semosan.api.domain.admin.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * 관리자 코스 강제 삭제용 조회·일괄 삭제 쿼리.
 *
 * courses 를 직·간접으로 참조하는 FK 가 모두 ON DELETE 절 없이 선언돼 있어(V1, V7, V19, V26),
 * 코스를 지우려면 자식 테이블부터 직접 지워야 한다. 참조 그래프:
 *
 * <pre>
 * courses
 * ├─ reviews / course_likes / course_difficulty_feedbacks
 * ├─ tracking_sessions ─┬─ tracking_points / tracking_photos
 * │                     └─ hiking_records (tracking_session_id)
 * └─ hiking_records ─┬─ hiking_members / course_difficulty_feedbacks
 *                    └─ record_posts → posts ─ comments / post_likes / post_images
 * </pre>
 *
 * id 목록이 비어 있으면 {@code IN ()} 가 문법 오류이므로 각 메서드는 빈 목록을 noop 으로 처리한다.
 */
@Repository
@RequiredArgsConstructor
public class AdminCourseDeletionRepository {

    private static final List<String> ACTIVE_TRACKING_STATUSES = List.of("IN_PROGRESS", "PAUSED");

    private final NamedParameterJdbcTemplate jdbcTemplate;

    // ---------------------------------------------------------------- 대상 id 수집

    public List<Long> findTrackingSessionIds(Long courseId) {
        return jdbcTemplate.queryForList(
                "SELECT id FROM tracking_sessions WHERE course_id = :courseId",
                new MapSqlParameterSource("courseId", courseId), Long.class);
    }

    /**
     * 이 코스의 등산 기록 + 이 코스 트래킹 세션에서 만들어진 등산 기록.
     * 세션을 지우려면 그 세션을 참조하는 기록도 지워야 하므로 둘 다 포함한다.
     */
    public List<Long> findHikingRecordIds(Long courseId, Collection<Long> trackingSessionIds) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId);
        if (trackingSessionIds.isEmpty()) {
            return jdbcTemplate.queryForList(
                    "SELECT id FROM hiking_records WHERE course_id = :courseId", params, Long.class);
        }
        params.addValue("sessionIds", trackingSessionIds);
        return jdbcTemplate.queryForList(
                "SELECT id FROM hiking_records WHERE course_id = :courseId OR tracking_session_id IN (:sessionIds)",
                params, Long.class);
    }

    public List<Long> findRecordPostIds(Collection<Long> hikingRecordIds) {
        if (hikingRecordIds.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.queryForList(
                "SELECT id FROM record_posts WHERE hiking_record_id IN (:ids)",
                new MapSqlParameterSource("ids", hikingRecordIds), Long.class);
    }

    // ---------------------------------------------------------------- 영향도 집계

    public long countActiveTrackingSessions(Long courseId) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId)
                .addValue("statuses", ACTIVE_TRACKING_STATUSES);
        return count("SELECT count(*) FROM tracking_sessions WHERE course_id = :courseId AND status IN (:statuses)",
                params);
    }

    public long countReviews(Long courseId) {
        return count("SELECT count(*) FROM reviews WHERE course_id = :courseId",
                new MapSqlParameterSource("courseId", courseId));
    }

    public long countCourseLikes(Long courseId) {
        return count("SELECT count(*) FROM course_likes WHERE course_id = :courseId",
                new MapSqlParameterSource("courseId", courseId));
    }

    public long countDifficultyFeedbacks(Long courseId, Collection<Long> hikingRecordIds) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId);
        if (hikingRecordIds.isEmpty()) {
            return count("SELECT count(*) FROM course_difficulty_feedbacks WHERE course_id = :courseId", params);
        }
        params.addValue("ids", hikingRecordIds);
        return count("SELECT count(*) FROM course_difficulty_feedbacks "
                + "WHERE course_id = :courseId OR hiking_record_id IN (:ids)", params);
    }

    public long countTrackingPhotos(Collection<Long> trackingSessionIds) {
        return countIn("SELECT count(*) FROM tracking_photos WHERE tracking_session_id IN (:ids)", trackingSessionIds);
    }

    public long countComments(Collection<Long> postIds) {
        return countIn("SELECT count(*) FROM comments WHERE post_id IN (:ids)", postIds);
    }

    // ---------------------------------------------------------------- 일괄 삭제 (자식 → 부모 순서)

    /**
     * 기록 게시글과 그 댓글·좋아요·이미지를 지운다. 게시글은 평소 soft delete 지만
     * record_posts 가 hiking_records 를 FK 로 잡고 있어 여기서는 hard delete 해야 한다.
     * comments 의 parent_id 자기참조는 한 문장 안에서 부모·자식이 함께 지워지므로 문제없다.
     */
    public void deleteRecordPosts(Collection<Long> postIds) {
        deleteIn("DELETE FROM comments WHERE post_id IN (:ids)", postIds);
        deleteIn("DELETE FROM post_likes WHERE post_id IN (:ids)", postIds);
        deleteIn("DELETE FROM post_images WHERE post_id IN (:ids)", postIds);
        deleteIn("DELETE FROM record_posts WHERE id IN (:ids)", postIds);
        deleteIn("DELETE FROM posts WHERE id IN (:ids)", postIds);
    }

    public void deleteDifficultyFeedbacks(Long courseId, Collection<Long> hikingRecordIds) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId);
        if (hikingRecordIds.isEmpty()) {
            jdbcTemplate.update("DELETE FROM course_difficulty_feedbacks WHERE course_id = :courseId", params);
            return;
        }
        params.addValue("ids", hikingRecordIds);
        jdbcTemplate.update("DELETE FROM course_difficulty_feedbacks "
                + "WHERE course_id = :courseId OR hiking_record_id IN (:ids)", params);
    }

    public void deleteHikingRecords(Collection<Long> hikingRecordIds) {
        deleteIn("DELETE FROM hiking_members WHERE hiking_record_id IN (:ids)", hikingRecordIds);
        deleteIn("DELETE FROM hiking_records WHERE id IN (:ids)", hikingRecordIds);
    }

    public void deleteTrackingSessions(Collection<Long> trackingSessionIds) {
        deleteIn("DELETE FROM tracking_points WHERE tracking_session_id IN (:ids)", trackingSessionIds);
        deleteIn("DELETE FROM tracking_photos WHERE tracking_session_id IN (:ids)", trackingSessionIds);
        deleteIn("DELETE FROM tracking_sessions WHERE id IN (:ids)", trackingSessionIds);
    }

    public void deleteReviewsAndLikes(Long courseId) {
        MapSqlParameterSource params = new MapSqlParameterSource("courseId", courseId);
        jdbcTemplate.update("DELETE FROM reviews WHERE course_id = :courseId", params);
        jdbcTemplate.update("DELETE FROM course_likes WHERE course_id = :courseId", params);
    }

    // ---------------------------------------------------------------- helpers

    private long count(String sql, MapSqlParameterSource params) {
        Long result = jdbcTemplate.queryForObject(sql, params, Long.class);
        return result == null ? 0L : result;
    }

    private long countIn(String sql, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return 0L;
        }
        return count(sql, new MapSqlParameterSource("ids", ids));
    }

    private void deleteIn(String sql, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return;
        }
        jdbcTemplate.update(sql, new MapSqlParameterSource("ids", ids));
    }
}
