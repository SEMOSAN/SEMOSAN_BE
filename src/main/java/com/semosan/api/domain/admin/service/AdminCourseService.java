package com.semosan.api.domain.admin.service;

import com.semosan.api.common.exception.GeneralException;
import com.semosan.api.common.status.ErrorStatus;
import com.semosan.api.common.util.GeoDistance;
import com.semosan.api.domain.admin.dto.request.AdminCourseCreateRequest;
import com.semosan.api.domain.admin.dto.response.AdminCourseDeletionImpactResponse;
import com.semosan.api.domain.admin.dto.response.AdminDeletedCourseResponse;
import com.semosan.api.domain.admin.repository.AdminCourseDeletionRepository;
import com.semosan.api.domain.mountain.entity.Course;
import com.semosan.api.domain.mountain.entity.Mountain;
import com.semosan.api.domain.mountain.repository.CourseRepository;
import com.semosan.api.domain.mountain.repository.MountainRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 관리자가 지도에서 찍은 좌표로 코스를 만들고, 숨기고(soft delete), 복구하고, 영구 삭제한다.
 *
 * 코스/산은 원래 시드 마이그레이션으로만 들어가는 데이터였다. 테스트 코스를 넣으려고
 * 운영 DB 에 직접 SQL 을 쓰면 이력이 남지 않아 나중에 복구가 안 되므로(V6 사례),
 * 어드민에서 만들 수 있게 한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminCourseService {

    /**
     * geography(LineString, 4326) 컬럼에 맞춰야 한다. SRID 를 빠뜨리면 0 으로 저장돼
     * 이후 PostGIS 공간 쿼리와 거리 계산이 전부 어긋난다.
     */
    private static final int SRID_WGS84 = 4326;

    private final CourseRepository courseRepository;
    private final MountainRepository mountainRepository;
    private final AdminCourseDeletionRepository deletionRepository;

    @Transactional
    public Long create(AdminCourseCreateRequest request) {
        Mountain mountain = mountainRepository.findById(request.mountainId())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MOUNTAIN_NOT_FOUND));

        List<AdminCourseCreateRequest.PointRequest> points = request.points();
        validateSummitIndex(request.summitPointIndex(), points.size());

        LineString polyline = toLineString(points);
        double distanceMeters = GeoDistance.pathLengthMeters(polyline.getCoordinates());

        Course course = courseRepository.save(Course.create(
                mountain,
                request.name().trim(),
                request.difficulty(),
                distanceMeters,
                request.duration(),
                polyline,
                trimToNull(request.startName()),
                trimToNull(request.endName())
        ));

        // 고도가 없으므로 summitEle 는 null 이다. 정상 좌표만 있으면
        // CourseSummitDistanceCalculator 가 폴리라인 최근접 점으로 스냅해 거리를 구한다.
        Integer summitIndex = request.summitPointIndex();
        if (summitIndex != null) {
            AdminCourseCreateRequest.PointRequest summit = points.get(summitIndex);
            course.updateSummit(summit.lat(), summit.lng(), null);
        }

        return course.getId();
    }

    /**
     * 코스를 영구 삭제하면 함께 지워지는 데이터 건수. 어드민이 삭제·영구 삭제 팝업에 그대로 보여준다.
     */
    public AdminCourseDeletionImpactResponse getDeletionImpact(Long courseId) {
        return calculateImpact(findCourse(courseId));
    }

    /** 숨긴 코스 목록. 최근에 숨긴 순. */
    public List<AdminDeletedCourseResponse> getDeletedCourses() {
        return courseRepository.findAllDeletedWithMountain().stream()
                .map(course -> AdminDeletedCourseResponse.of(course, calculateImpact(course)))
                .toList();
    }

    /**
     * 코스를 숨긴다(soft delete). 연결된 사용자 데이터는 건드리지 않는다.
     *
     * 숨긴 코스는 산 상세 코스 목록·추천·트래킹 코스 선택·새 트래킹·좋아요에서 빠지고,
     * 기존 등산 기록·리뷰·기록 게시글에서는 코스명과 경로가 그대로 보인다.
     * 진행 중인 트래킹은 막지 않는다. 그 세션은 그대로 끝낼 수 있다.
     * 이미 숨긴 코스면 아무것도 하지 않는다.
     */
    @Transactional
    public void delete(Long courseId) {
        Course course = findCourse(courseId);
        if (!course.isDeleted()) {
            course.hide(LocalDateTime.now());
        }
    }

    /** 숨긴 코스를 다시 노출한다. 숨기지 않은 코스면 아무것도 하지 않는다. */
    @Transactional
    public void restore(Long courseId) {
        findCourse(courseId).restore();
    }

    /**
     * 숨긴 코스를 연결된 사용자 데이터와 함께 영구 삭제한다. 되돌릴 수 없다.
     *
     * courses 를 참조하는 FK 5개(reviews, hiking_records, tracking_sessions,
     * course_difficulty_feedbacks, course_likes)가 모두 ON DELETE 절 없이 선언돼 있어,
     * 연결된 등산 기록·기록 게시글·트래킹·리뷰·피드백·좋아요를 한 트랜잭션에서 먼저 지운 뒤
     * 코스를 지운다. 중간에 실패하면 전부 롤백된다.
     *
     * 실수를 막기 위해 숨긴 코스만, 관리자가 코스명을 똑같이 입력했을 때만 지운다.
     * 진행 중·일시정지 트래킹 세션이 있으면 거부한다. 지우면 그 사용자의 트래킹이 깨지고,
     * Redis 에 쌓여 있던 GPS 점이 나중에 flush 될 때 FK 위반이 난다.
     *
     * MinIO 이미지(트래킹 사진·게시글 이미지·리뷰 이미지)는 지우지 않는다. DB row 만 지운다.
     */
    @Transactional
    public void purge(Long courseId, String confirmName) {
        Course course = findCourse(courseId);
        if (!course.isDeleted()) {
            throw new GeneralException(ErrorStatus.ADMIN_COURSE_NOT_DELETED);
        }
        if (!course.getName().equals(confirmName.strip())) {
            throw new GeneralException(ErrorStatus.ADMIN_COURSE_PURGE_NAME_MISMATCH);
        }
        if (deletionRepository.countActiveTrackingSessions(courseId) > 0) {
            throw new GeneralException(ErrorStatus.ADMIN_COURSE_TRACKING_IN_PROGRESS);
        }

        try {
            deleteLinkedUserData(courseId);
            courseRepository.delete(course);
            courseRepository.flush();
        } catch (DataIntegrityViolationException e) {
            // 조회 이후 새 세션·기록이 연결된 경우
            throw new GeneralException(ErrorStatus.ADMIN_COURSE_IN_USE);
        }
    }

    private Course findCourse(Long courseId) {
        return courseRepository.findById(courseId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.COURSE_NOT_FOUND));
    }

    private AdminCourseDeletionImpactResponse calculateImpact(Course course) {
        Long courseId = course.getId();
        List<Long> sessionIds = deletionRepository.findTrackingSessionIds(courseId);
        List<Long> hikingRecordIds = deletionRepository.findHikingRecordIds(courseId, sessionIds);
        List<Long> recordPostIds = deletionRepository.findRecordPostIds(hikingRecordIds);

        return AdminCourseDeletionImpactResponse.of(
                courseId,
                course.getName(),
                hikingRecordIds.size(),
                deletionRepository.countReviews(courseId),
                deletionRepository.countDifficultyFeedbacks(courseId, hikingRecordIds),
                deletionRepository.countCourseLikes(courseId),
                sessionIds.size(),
                deletionRepository.countActiveTrackingSessions(courseId),
                deletionRepository.countTrackingPhotos(sessionIds),
                recordPostIds.size(),
                deletionRepository.countComments(recordPostIds)
        );
    }

    /** FK 방향의 자식 → 부모 순서로 지운다. 순서를 바꾸면 FK 위반이 난다. */
    private void deleteLinkedUserData(Long courseId) {
        List<Long> sessionIds = deletionRepository.findTrackingSessionIds(courseId);
        List<Long> hikingRecordIds = deletionRepository.findHikingRecordIds(courseId, sessionIds);
        List<Long> recordPostIds = deletionRepository.findRecordPostIds(hikingRecordIds);

        deletionRepository.deleteRecordPosts(recordPostIds);
        deletionRepository.deleteDifficultyFeedbacks(courseId, hikingRecordIds);
        deletionRepository.deleteHikingRecords(hikingRecordIds);
        deletionRepository.deleteTrackingSessions(sessionIds);
        deletionRepository.deleteReviewsAndLikes(courseId);

        log.info("[AdminCourse] 코스 영구 삭제 courseId={} hikingRecords={} trackingSessions={} recordPosts={}",
                courseId, hikingRecordIds.size(), sessionIds.size(), recordPostIds.size());
    }

    private static void validateSummitIndex(Integer summitIndex, int pointCount) {
        if (summitIndex == null) {
            return;
        }
        if (summitIndex < 0 || summitIndex >= pointCount) {
            throw new GeneralException(ErrorStatus.ADMIN_COURSE_SUMMIT_INDEX_INVALID);
        }
    }

    /** JTS Coordinate 는 x=경도, y=위도 순서다. 시드의 WKT(LINESTRING(lng lat, ...)) 와 같은 순서. */
    private static LineString toLineString(List<AdminCourseCreateRequest.PointRequest> points) {
        GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), SRID_WGS84);
        Coordinate[] coordinates = points.stream()
                .map(p -> new Coordinate(p.lng(), p.lat()))
                .toArray(Coordinate[]::new);
        return geometryFactory.createLineString(coordinates);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
