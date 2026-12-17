package com.semosan.api.domain.tracking.service;

import com.semosan.api.common.exception.GeneralException;
import com.semosan.api.common.status.ErrorStatus;
import com.semosan.api.domain.mountain.entity.Mountain;
import com.semosan.api.domain.mountain.repository.CourseRepository;
import com.semosan.api.domain.mountain.repository.MountainRepository;
import com.semosan.api.domain.mountain.service.CourseSummitDistanceCalculator;
import com.semosan.api.domain.tracking.dto.response.LiveActivityCourseResponse;
import com.semosan.api.domain.tracking.dto.response.NearbyMountainResponse;
import com.semosan.api.domain.user.service.UserReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TrackingService {

    private static final double NEARBY_MOUNTAIN_RADIUS_METERS = 20_000.0;

    private final MountainRepository mountainRepository;
    private final CourseRepository courseRepository;
    private final UserReader userReader;
    private final CourseSummitDistanceCalculator summitDistanceCalculator;

    /**
     * 사용자의 현재 좌표 기준 가장 가까운 산 1개와 그 산의 코스 목록을 반환한다.
     * 기본 산은 거리 제한 없이 선택하고, 산 선택 목록은 사용자 위치에서 20km 이내로 제한한다.
     * 반경 안에 산이 없어도 기본 산과 코스는 유지하고 nearbyMountains만 빈 배열로 반환한다.
     * 산 데이터가 비어있거나 location 이 null 인 산만 존재할 경우 MOUNTAIN_NOT_FOUND 로 응답.
     */
    public NearbyMountainResponse getNearbyMountain(Long userId, Double lat, Double lng) {
        // JWT 인증 이후에도 탈퇴/비활성 유저의 트래킹 진입을 막기 위한 도메인 검증.
        userReader.findActiveUserById(userId);
        Mountain mountain = mountainRepository.findNearestByLatLng(lat, lng)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MOUNTAIN_NOT_FOUND));
        return NearbyMountainResponse.of(
                mountain,
                courseRepository.findVisibleByMountainIdOrderByIdAsc(mountain.getId()),
                mountainRepository.findNearbyByLatLng(lat, lng, NEARBY_MOUNTAIN_RADIUS_METERS)
        );
    }

    public LiveActivityCourseResponse getLiveActivityCourse(Long userId, Long courseId) {
        // JWT 인증 이후에도 탈퇴/비활성 유저의 Live Activity 코스 조회를 막기 위한 도메인 검증.
        userReader.findActiveUserById(userId);
        return courseRepository.findById(courseId)
                .map(course -> LiveActivityCourseResponse.from(course, summitDistanceCalculator.calculate(course)))
                .orElseThrow(() -> new GeneralException(ErrorStatus.COURSE_NOT_FOUND));
    }
}
