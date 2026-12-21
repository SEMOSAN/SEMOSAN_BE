package com.semosan.api.domain.mountain.service;

import com.semosan.api.common.exception.GeneralException;
import com.semosan.api.common.status.ErrorStatus;
import com.semosan.api.domain.mountain.dto.response.MountainDetailResponse;
import com.semosan.api.domain.mountain.dto.response.MountainListResponse;
import com.semosan.api.domain.mountain.dto.response.MountainMapListResponse;
import com.semosan.api.domain.mountain.dto.response.MountainMapResponse;
import com.semosan.api.domain.mountain.dto.response.MountainRecommendationResponse;
import com.semosan.api.domain.mountain.entity.Course;
import com.semosan.api.domain.mountain.entity.Mountain;
import com.semosan.api.domain.mountain.entity.MountainThemeSetting;
import com.semosan.api.domain.mountain.entity.MountainThemeSpot;
import com.semosan.api.domain.mountain.enums.FitnessLevel;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import com.semosan.api.domain.mountain.repository.projection.MountainMapProjection;
import com.semosan.api.domain.mountain.repository.*;
import com.semosan.api.domain.hiking.repository.HikingMemberRepository;
import com.semosan.api.domain.mountain.service.recommendation.FitnessLevelCalculator;
import com.semosan.api.domain.mountain.service.recommendation.TrackScorer;
import com.semosan.api.domain.mountain.service.recommendation.TrackScorer.TrackEvaluation;
import com.semosan.api.domain.user.entity.UserOnboarding;
import com.semosan.api.domain.user.enums.user.OnboardingStatus;
import com.semosan.api.domain.user.service.UserReader;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MountainService {

    // TODO: 실제 서비스 영역 확장 시 BBox 기본값 재조정 / 줌 레벨 기반 LOD 도입 검토
    private static final double DEFAULT_SEOUL_SW_LAT = 37.413;
    private static final double DEFAULT_SEOUL_SW_LNG = 126.764;
    private static final double DEFAULT_SEOUL_NE_LAT = 37.715;
    private static final double DEFAULT_SEOUL_NE_LNG = 127.184;
    private static final List<Long> DEFAULT_RECOMMENDED_MOUNTAIN_IDS = List.of(1L, 5L, 8L);

    private final MountainRepository mountainRepository;
    private final CourseRepository courseRepository;
    private final MountainDetailQueryRepository mountainDetailQueryRepository;
    private final MountainLikeRepository mountainLikeRepository;
    private final MountainThemeSettingRepository mountainThemeSettingRepository;
    private final MountainThemeSpotRepository mountainThemeSpotRepository;
    private final HikingMemberRepository hikingMemberRepository;
    private final UserReader userReader;
    private final FitnessLevelCalculator fitnessLevelCalculator;
    private final TrackScorer trackScorer;

    public Page<MountainListResponse> getMountains(Long userId, MountainTheme theme, Pageable pageable) {
        userReader.findActiveUserById(userId);
        if (theme == null) {
            return toListResponse(userId, mountainRepository.findByIsPublicTrue(pageable));
        }
        Pageable unsorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return toListResponse(userId, mountainRepository.findPublicByTheme(theme, unsorted));
    }

    public MountainMapListResponse getMountainsForMap(
            Long userId,
            Double swLat,
            Double swLng,
            Double neLat,
            Double neLng
    ) {
        // BBox 는 4개 좌표가 한 세트. 부분 입력은 의도 모호하므로 거부함. 4개 모두 비어있을 때만 default 적용.
        int provided = (swLat == null ? 0 : 1) + (swLng == null ? 0 : 1)
                + (neLat == null ? 0 : 1) + (neLng == null ? 0 : 1);
        if (provided != 0 && provided != 4) {
            throw new GeneralException(ErrorStatus.MOUNTAIN_BBOX_PARTIAL);
        }
        boolean useDefault = (provided == 0);
        double resolvedSwLat = useDefault ? DEFAULT_SEOUL_SW_LAT : swLat;
        double resolvedSwLng = useDefault ? DEFAULT_SEOUL_SW_LNG : swLng;
        double resolvedNeLat = useDefault ? DEFAULT_SEOUL_NE_LAT : neLat;
        double resolvedNeLng = useDefault ? DEFAULT_SEOUL_NE_LNG : neLng;

        List<MountainMapProjection> projections = mountainRepository
                .findInBBoxWithUserHikingStats(userId, resolvedSwLat, resolvedSwLng, resolvedNeLat, resolvedNeLng);
        List<MountainTheme> activeThemes = findActiveThemes();
        Map<Long, List<MountainTheme>> themesByMountainId = findThemesByMountainId(activeThemes, projections);

        // 앱은 이 응답에서 다녀온 산과 테마 산을 골라 쓰므로, 둘은 우선순위에 밀려 빠지면 안 된다.
        Set<Long> alwaysVisibleIds = new HashSet<>(themesByMountainId.keySet());
        projections.stream()
                .filter(MountainService::isVisited)
                .forEach(projection -> alwaysVisibleIds.add(projection.getId()));

        List<MountainMapResponse> mountains = MapMountainSelector.select(
                        projections,
                        alwaysVisibleIds,
                        resolvedNeLat - resolvedSwLat,
                        resolvedNeLng - resolvedSwLng
                ).stream()
                .map(projection -> MountainMapResponse.from(
                        projection,
                        themesByMountainId.getOrDefault(projection.getId(), List.of())
                ))
                .toList();
        boolean hasHikingRecord = hikingMemberRepository.existsByUser_Id(userId);
        return MountainMapListResponse.of(hasHikingRecord, activeThemes, mountains);
    }

    private static boolean isVisited(MountainMapProjection projection) {
        return projection.getVisitCount() != null && projection.getVisitCount() > 0;
    }

    private List<MountainTheme> findActiveThemes() {
        return mountainThemeSettingRepository.findByIsActiveTrue().stream()
                .map(MountainThemeSetting::getTheme)
                .sorted(MountainTheme.BY_PRIORITY)
                .toList();
    }

    private Map<Long, List<MountainTheme>> findThemesByMountainId(
            List<MountainTheme> activeThemes,
            List<MountainMapProjection> projections
    ) {
        if (activeThemes.isEmpty() || projections.isEmpty()) {
            return Map.of();
        }
        List<Long> mountainIds = projections.stream().map(MountainMapProjection::getId).toList();
        return mountainThemeSpotRepository.findByThemesAndMountainIds(activeThemes, mountainIds).stream()
                .sorted(Comparator.comparing(MountainThemeSpot::getTheme, MountainTheme.BY_PRIORITY))
                .collect(Collectors.groupingBy(
                        spot -> spot.getMountain().getId(),
                        Collectors.mapping(MountainThemeSpot::getTheme, Collectors.toList())
                ));
    }

    public List<MountainRecommendationResponse> getRecommendedMountains(
            Long userId,
            Double lat,
            Double lng
    ) {
        UserOnboarding onboarding = userReader.findOnboardingByUserId(userId)
                .orElse(null);
        if (onboarding == null) {
            userReader.findActiveUserById(userId);
            return getDefaultRecommendedMountains();
        }
        if (onboarding.getUser().getOnboardingStatus() != OnboardingStatus.COMPLETE) {
            return getDefaultRecommendedMountains();
        }

        FitnessLevel fitnessLevel = fitnessLevelCalculator.calculate(onboarding.getUser(), onboarding);

        Map<Long, RecommendationCandidate> candidateByMountainId = new LinkedHashMap<>();
        for (Course course : courseRepository.findAllWithMountainForRecommendation()) {
            TrackEvaluation evaluation = trackScorer.evaluate(course, fitnessLevel);
            candidateByMountainId.merge(
                    course.getMountain().getId(),
                    new RecommendationCandidate(course.getMountain(), evaluation),
                    MountainService::selectBetterCandidate
            );
        }

        return candidateByMountainId.values().stream()
                .sorted(RecommendationCandidate.recommendationOrder())
                .limit(3)
                .map(candidate -> MountainRecommendationResponse.of(
                        candidate.mountain(),
                        candidate.evaluation().metrics()
                ))
                .toList();
    }

    private static RecommendationCandidate selectBetterCandidate(
            RecommendationCandidate current,
            RecommendationCandidate next
    ) {
        if (current.evaluation().eligible() != next.evaluation().eligible()) {
            return next.evaluation().eligible() ? next : current;
        }
        return next.rankingScore() > current.rankingScore() ? next : current;
    }

    private List<MountainRecommendationResponse> getDefaultRecommendedMountains() {
        Map<Long, Mountain> mountainById = mountainRepository.findAllById(DEFAULT_RECOMMENDED_MOUNTAIN_IDS)
                .stream()
                .collect(Collectors.toMap(Mountain::getId, mountain -> mountain));

        return DEFAULT_RECOMMENDED_MOUNTAIN_IDS.stream()
                .map(mountainById::get)
                .filter(Objects::nonNull)
                .map(MountainRecommendationResponse::fromDefaultMountain)
                .toList();
    }

    private record RecommendationCandidate(Mountain mountain, TrackEvaluation evaluation) {

        private double rankingScore() {
            return evaluation.eligible() ? evaluation.score() : evaluation.fallbackScore();
        }

        private static Comparator<RecommendationCandidate> recommendationOrder() {
            return Comparator
                    .comparing((RecommendationCandidate candidate) -> candidate.evaluation().eligible()).reversed()
                    .thenComparing(RecommendationCandidate::rankingScore, Comparator.reverseOrder())
                    .thenComparing(candidate -> candidate.mountain().getId());
        }
    }

    public Page<MountainListResponse> searchMountains(
            Long userId,
            String keyword,
            MountainTheme theme,
            Pageable pageable
    ) {
        userReader.findActiveUserById(userId);
        if (keyword == null || keyword.isBlank()) {
            throw new GeneralException(ErrorStatus.BAD_REQUEST);
        }
        Page<Mountain> mountains = theme == null
                ? mountainRepository.searchByKeyword(keyword.trim(), pageable)
                : mountainRepository.searchByKeywordAndTheme(keyword.trim(), theme, pageable);
        return toListResponse(userId, mountains);
    }

    public MountainDetailResponse getMountainDetail(Long userId, Long mountainId) {
        userReader.findActiveUserById(userId);
        MountainDetailResponse detail = mountainDetailQueryRepository.findDetailByMountainId(mountainId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MOUNTAIN_NOT_FOUND));
        return detail.withLikedByMe(mountainLikeRepository.existsByUser_IdAndMountain_Id(userId, mountainId));
    }

    private Page<MountainListResponse> toListResponse(Long userId, Page<Mountain> mountains) {
        Set<Long> likedIds = findLikedMountainIds(userId, mountains.getContent());
        return mountains.map(mountain -> MountainListResponse.of(mountain, likedIds.contains(mountain.getId())));
    }

    private Set<Long> findLikedMountainIds(Long userId, List<Mountain> mountains) {
        if (mountains.isEmpty()) {
            return Set.of();
        }
        List<Long> mountainIds = mountains.stream().map(Mountain::getId).toList();
        return Set.copyOf(mountainLikeRepository.findLikedMountainIds(userId, mountainIds));
    }

    private Mountain findMountainById(Long mountainId) {
        return mountainRepository.findById(mountainId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MOUNTAIN_NOT_FOUND));
    }
}
