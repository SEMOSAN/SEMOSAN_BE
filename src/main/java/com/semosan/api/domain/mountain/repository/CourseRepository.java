package com.semosan.api.domain.mountain.repository;

import com.semosan.api.domain.mountain.entity.Course;
import com.semosan.api.domain.mountain.repository.projection.CourseDetailProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {

    /** 숨긴 코스(deleted_at)를 뺀 산의 코스 목록. 어드민 산 상세·코스 관리용. */
    @Query("SELECT c FROM Course c WHERE c.mountain.id = :mountainId AND c.deletedAt IS NULL")
    List<Course> findVisibleByMountainId(@Param("mountainId") Long mountainId);

    // 트래킹 화면의 첫 코스 기본 선택을 산 상세 조회와 같은 ID순으로 유지한다. 숨긴 코스는 새 트래킹 대상에서 뺀다.
    @Query("SELECT c FROM Course c WHERE c.mountain.id = :mountainId AND c.deletedAt IS NULL ORDER BY c.id ASC")
    List<Course> findVisibleByMountainIdOrderByIdAsc(@Param("mountainId") Long mountainId);

    /** 관리자가 숨긴 코스 목록. 최근에 숨긴 순. */
    @Query("""
            SELECT c
            FROM Course c
            JOIN FETCH c.mountain
            WHERE c.deletedAt IS NOT NULL
            ORDER BY c.deletedAt DESC, c.id DESC
            """)
    List<Course> findAllDeletedWithMountain();

    @Query("""
            SELECT c
            FROM Course c
            JOIN FETCH c.mountain m
            WHERE m.isPublic = true
              AND c.deletedAt IS NULL
            ORDER BY m.id ASC, c.id ASC
            """)
    List<Course> findAllWithMountainForRecommendation();

    /**
     * 코스 상세 — polyline 은 PostGIS LineString 을 GeoJSON 으로 변환,
     * altitudes 는 jsonb 를 그대로 문자열로 반환. 클라이언트 응답 시 raw JSON 으로 직렬화한다.
     *
     * 숨긴 코스도 조회된다. 앱의 등산 기록 상세와 진행 중 트래킹 화면이 이 API 로 코스 경로를 그리기 때문이다.
     * 숨긴 코스는 산 상세 목록·추천·트래킹 코스 선택에서 빠지므로 새로 들어올 경로는 없다.
     */
    @Query(
            value = """
                    SELECT
                        c.id            AS id,
                        c.mountain_id   AS mountainId,
                        c.name          AS name,
                        c.difficulty    AS difficulty,
                        c.distance      AS distance,
                        c.duration      AS duration,
                        c.start_name    AS startName,
                        c.end_name      AS endName,
                        c.ascent        AS ascent,
                        c.descent       AS descent,
                        c.max_altitude  AS maxAltitude,
                        ST_AsGeoJSON(c.polyline)::text AS polyline,
                        c.altitudes::text              AS altitudes
                    FROM courses c
                    WHERE c.id = :courseId
                    """,
            nativeQuery = true
    )
    Optional<CourseDetailProjection> findCourseDetailById(@Param("courseId") Long courseId);

    /**
     * 주어진 산 ID 목록에 대해 각 산별 코스 수를 일괄 조회한다.
     * 결과는 Object[] 배열로 반환되며, [0] = mountainId (Long), [1] = count (Long).
     */
    @Query("SELECT c.mountain.id, COUNT(c) FROM Course c WHERE c.mountain.id IN :mountainIds AND c.deletedAt IS NULL GROUP BY c.mountain.id")
    List<Object[]> countVisibleByMountainIds(@Param("mountainIds") Collection<Long> mountainIds);
}
