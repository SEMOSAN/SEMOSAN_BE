package com.semosan.api.domain.mountain.service;

import com.semosan.api.common.exception.GeneralException;
import com.semosan.api.common.status.ErrorStatus;
import com.semosan.api.domain.hiking.repository.HikingMemberRepository;
import com.semosan.api.domain.mountain.dto.response.MountainDetailResponse;
import com.semosan.api.domain.mountain.dto.response.MountainListResponse;
import com.semosan.api.domain.mountain.dto.response.MountainMapListResponse;
import com.semosan.api.domain.mountain.dto.response.MountainMapResponse;
import com.semosan.api.domain.mountain.dto.response.MountainRecommendationResponse;
import com.semosan.api.domain.mountain.entity.Course;
import com.semosan.api.domain.mountain.entity.Mountain;
import com.semosan.api.domain.mountain.entity.MountainThemeSetting;
import com.semosan.api.domain.mountain.entity.MountainThemeSpot;
import com.semosan.api.domain.mountain.enums.AmenityType;
import com.semosan.api.domain.mountain.enums.Difficulty;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import com.semosan.api.domain.mountain.enums.TransportationType;
import com.semosan.api.domain.mountain.repository.CourseRepository;
import com.semosan.api.domain.mountain.repository.MountainDetailQueryRepository;
import com.semosan.api.domain.mountain.repository.MountainLikeRepository;
import com.semosan.api.domain.mountain.repository.MountainRepository;
import com.semosan.api.domain.mountain.repository.MountainThemeSettingRepository;
import com.semosan.api.domain.mountain.repository.MountainThemeSpotRepository;
import com.semosan.api.domain.mountain.repository.projection.MountainMapProjection;
import com.semosan.api.domain.mountain.service.recommendation.FitnessLevelCalculator;
import com.semosan.api.domain.mountain.service.recommendation.TrackScorer;
import com.semosan.api.domain.user.dto.command.CompleteOnboardingCommand;
import com.semosan.api.domain.user.dto.command.CreateUserOnboardingCommand;
import com.semosan.api.domain.user.entity.User;
import com.semosan.api.domain.user.entity.UserOnboarding;
import com.semosan.api.domain.user.enums.onboarding.ExerciseDuration;
import com.semosan.api.domain.user.enums.onboarding.ExerciseFrequency;
import com.semosan.api.domain.user.enums.onboarding.ExerciseType;
import com.semosan.api.domain.user.enums.onboarding.HikingLevel;
import com.semosan.api.domain.user.enums.user.DeviceType;
import com.semosan.api.domain.user.enums.user.Gender;
import com.semosan.api.domain.user.service.UserReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Constructor;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MountainServiceTest {

    @Mock
    private MountainRepository mountainRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private MountainDetailQueryRepository mountainDetailQueryRepository;

    @Mock
    private MountainLikeRepository mountainLikeRepository;

    @Mock
    private MountainThemeSettingRepository mountainThemeSettingRepository;

    @Mock
    private MountainThemeSpotRepository mountainThemeSpotRepository;

    @Mock
    private HikingMemberRepository hikingMemberRepository;

    @Mock
    private UserReader userReader;

    @Mock
    private FitnessLevelCalculator fitnessLevelCalculator;

    @Mock
    private TrackScorer trackScorer;

    @InjectMocks
    private MountainService mountainService;

    @Test
    void getMountainsReturnsPublicMountains() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(mountainRepository.findByIsPublicTrue(pageable))
                .thenReturn(new PageImpl<>(List.of(mountain(1L, "관악산")), pageable, 1));
        when(mountainLikeRepository.findLikedMountainIds(1L, List.of(1L))).thenReturn(List.of(1L));

        Page<MountainListResponse> result = mountainService.getMountains(1L, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().getFirst().mountainId()).isEqualTo(1L);
        assertThat(result.getContent().getFirst().name()).isEqualTo("관악산");
        assertThat(result.getContent().getFirst().likedByMe()).isTrue();
    }

    @Test
    void getMountainsMarksUnlikedMountainAsNotLiked() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(mountainRepository.findByIsPublicTrue(pageable))
                .thenReturn(new PageImpl<>(List.of(mountain(1L, "관악산")), pageable, 1));
        when(mountainLikeRepository.findLikedMountainIds(1L, List.of(1L))).thenReturn(List.of());

        Page<MountainListResponse> result = mountainService.getMountains(1L, null, pageable);

        assertThat(result.getContent().getFirst().likedByMe()).isFalse();
    }

    // 빈 페이지에 대해 IN () 빈 컬렉션 쿼리가 나가지 않아야 한다.
    @Test
    void getMountainsSkipsLikeLookupWhenPageIsEmpty() {
        PageRequest pageable = PageRequest.of(0, 10);
        when(mountainRepository.findByIsPublicTrue(pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        Page<MountainListResponse> result = mountainService.getMountains(1L, null, pageable);

        assertThat(result.getContent()).isEmpty();
        verifyNoInteractions(mountainLikeRepository);
    }

    @Test
    void searchMountainsTrimsKeywordAndMapsResult() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(mountainRepository.searchByKeyword("관악", pageable))
                .thenReturn(new PageImpl<>(List.of(mountain(1L, "관악산")), pageable, 1));
        when(mountainLikeRepository.findLikedMountainIds(1L, List.of(1L))).thenReturn(List.of(1L));

        Page<MountainListResponse> result = mountainService.searchMountains(1L, "  관악  ", null, pageable);

        assertThat(result.getContent().getFirst().name()).isEqualTo("관악산");
        assertThat(result.getContent().getFirst().likedByMe()).isTrue();
    }

    // 탈퇴/비활성 유저는 access token 이 남아 있어도 조회를 막아야 한다.
    @Test
    void getMountainsThrowsWhenUserIsNotActive() {
        when(userReader.findActiveUserById(1L))
                .thenThrow(new GeneralException(ErrorStatus.USER_NOT_FOUND));

        assertThatThrownBy(() -> mountainService.getMountains(1L, null, PageRequest.of(0, 10)))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.USER_NOT_FOUND);
        verifyNoInteractions(mountainRepository);
    }

    @Test
    void searchMountainsThrowsWhenUserIsNotActive() {
        when(userReader.findActiveUserById(1L))
                .thenThrow(new GeneralException(ErrorStatus.USER_NOT_FOUND));

        assertThatThrownBy(() -> mountainService.searchMountains(1L, "관악", null, PageRequest.of(0, 10)))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.USER_NOT_FOUND);
        verifyNoInteractions(mountainRepository);
    }

    @Test
    void getMountainDetailThrowsWhenUserIsNotActive() {
        when(userReader.findActiveUserById(1L))
                .thenThrow(new GeneralException(ErrorStatus.USER_NOT_FOUND));

        assertThatThrownBy(() -> mountainService.getMountainDetail(1L, 1L))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.USER_NOT_FOUND);
        verifyNoInteractions(mountainDetailQueryRepository);
    }

    @Test
    void searchMountainsThrowsWhenKeywordBlank() {
        assertThatThrownBy(() -> mountainService.searchMountains(1L, "   ", null, PageRequest.of(0, 10)))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.BAD_REQUEST);
    }

    @Test
    void getMountainsWithThemeReturnsThemeMountainsIgnoringSort() throws Exception {
        PageRequest requested = PageRequest.of(0, 30, Sort.by("name"));
        PageRequest unsorted = PageRequest.of(0, 30);
        when(mountainRepository.findPublicByTheme(MountainTheme.SUNRISE, unsorted))
                .thenReturn(new PageImpl<>(List.of(mountain(1L, "태백산")), unsorted, 1));
        when(mountainLikeRepository.findLikedMountainIds(1L, List.of(1L))).thenReturn(List.of());

        Page<MountainListResponse> result = mountainService.getMountains(1L, MountainTheme.SUNRISE, requested);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().getFirst().name()).isEqualTo("태백산");
        verify(mountainRepository, never()).findByIsPublicTrue(any());
    }

    @Test
    void searchMountainsWithThemeFiltersByTheme() throws Exception {
        PageRequest pageable = PageRequest.of(0, 10);
        when(mountainRepository.searchByKeywordAndTheme("태백", MountainTheme.SNOW, pageable))
                .thenReturn(new PageImpl<>(List.of(mountain(1L, "태백산")), pageable, 1));
        when(mountainLikeRepository.findLikedMountainIds(1L, List.of(1L))).thenReturn(List.of());

        Page<MountainListResponse> result =
                mountainService.searchMountains(1L, " 태백 ", MountainTheme.SNOW, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(mountainRepository, never()).searchByKeyword(any(), any());
    }

    @Test
    void getMountainsForMapUsesDefaultBBoxWhenCoordinatesAreMissing() {
        MountainMapProjection projection = mapProjection(1L, 2L);
        when(mountainRepository.findInBBoxWithUserHikingStats(
                1L, 37.413, 126.764, 37.715, 127.184))
                .thenReturn(List.of(projection));
        when(hikingMemberRepository.existsByUser_Id(1L)).thenReturn(true);

        MountainMapListResponse response = mountainService.getMountainsForMap(1L, null, null, null, null);

        assertThat(response.hasHikingRecord()).isTrue();
        assertThat(response.mountains()).hasSize(1);
        assertThat(response.mountains().getFirst().visited()).isTrue();
        assertThat(response.mountains().getFirst().visitCount()).isEqualTo(2L);
    }

    @Test
    void getMountainsForMapUsesProvidedBBox() {
        MountainMapProjection projection = mapProjection(1L, 0L);
        when(mountainRepository.findInBBoxWithUserHikingStats(
                1L, 37.0, 126.0, 38.0, 127.0))
                .thenReturn(List.of(projection));
        when(hikingMemberRepository.existsByUser_Id(1L)).thenReturn(false);

        MountainMapListResponse response = mountainService.getMountainsForMap(1L, 37.0, 126.0, 38.0, 127.0);

        assertThat(response.hasHikingRecord()).isFalse();
        assertThat(response.mountains().getFirst().visited()).isFalse();
    }

    @Test
    void getMountainsForMapReturnsNoThemesWhenAllThemesAreOff() {
        MountainMapProjection projection = mapProjection(1L, 0L);
        when(mountainRepository.findInBBoxWithUserHikingStats(
                1L, 37.0, 126.0, 38.0, 127.0))
                .thenReturn(List.of(projection));
        when(mountainThemeSettingRepository.findByIsActiveTrue()).thenReturn(List.of());

        MountainMapListResponse response = mountainService.getMountainsForMap(1L, 37.0, 126.0, 38.0, 127.0);

        assertThat(response.activeThemes()).isEmpty();
        assertThat(response.mountains().getFirst().themes()).isEmpty();
        verifyNoInteractions(mountainThemeSpotRepository);
    }

    @Test
    void getMountainsForMapReturnsActiveThemesInPriorityOrder() throws Exception {
        MountainMapProjection sunriseAndSnow = mapProjection(1L, 0L);
        MountainMapProjection plain = mapProjection(2L, 0L);
        when(plain.getLatitude()).thenReturn(37.9);
        when(mountainRepository.findInBBoxWithUserHikingStats(
                1L, 37.0, 126.0, 38.0, 127.0))
                .thenReturn(List.of(sunriseAndSnow, plain));
        when(mountainThemeSettingRepository.findByIsActiveTrue()).thenReturn(List.of(
                MountainThemeSetting.create(MountainTheme.SNOW, true),
                MountainThemeSetting.create(MountainTheme.SUNRISE, true)
        ));
        Mountain mountain = mountain(1L, "태백산");
        when(mountainThemeSpotRepository.findByThemesAndMountainIds(
                List.of(MountainTheme.SUNRISE, MountainTheme.SNOW), List.of(1L, 2L)))
                .thenReturn(List.of(
                        themeSpot(mountain, MountainTheme.SNOW),
                        themeSpot(mountain, MountainTheme.SUNRISE)
                ));

        MountainMapListResponse response = mountainService.getMountainsForMap(1L, 37.0, 126.0, 38.0, 127.0);

        assertThat(response.activeThemes()).containsExactly(MountainTheme.SUNRISE, MountainTheme.SNOW);
        assertThat(response.mountains().get(0).themes())
                .containsExactly(MountainTheme.SUNRISE, MountainTheme.SNOW);
        assertThat(response.mountains().get(1).themes()).isEmpty();
    }

    @Test
    void getMountainsForMapKeepsVisitedAndThemeMountainsHiddenByPriority() throws Exception {
        MountainMapProjection top = mapProjection(1L, 0L);
        MountainMapProjection visited = mapProjection(2L, 1L);
        MountainMapProjection themed = mapProjection(3L, 0L);
        MountainMapProjection hidden = mock(MountainMapProjection.class);
        when(hidden.getId()).thenReturn(4L);
        when(hidden.getLatitude()).thenReturn(37.5);
        when(hidden.getLongitude()).thenReturn(127.0);
        when(mountainRepository.findInBBoxWithUserHikingStats(1L, 37.0, 126.0, 38.0, 127.0))
                .thenReturn(List.of(top, visited, themed, hidden));
        when(mountainThemeSettingRepository.findByIsActiveTrue())
                .thenReturn(List.of(MountainThemeSetting.create(MountainTheme.SUNRISE, true)));
        Mountain themedMountain = mountain(3L, "태백산");
        when(mountainThemeSpotRepository.findByThemesAndMountainIds(
                List.of(MountainTheme.SUNRISE), List.of(1L, 2L, 3L, 4L)))
                .thenReturn(List.of(themeSpot(themedMountain, MountainTheme.SUNRISE)));

        MountainMapListResponse response = mountainService.getMountainsForMap(1L, 37.0, 126.0, 38.0, 127.0);

        assertThat(response.mountains()).extracting(MountainMapResponse::id).containsExactly(1L, 2L, 3L);
    }

    @Test
    void getMountainsForMapThrowsWhenBBoxIsPartial() {
        assertThatThrownBy(() -> mountainService.getMountainsForMap(1L, 37.0, null, 38.0, 127.0))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.MOUNTAIN_BBOX_PARTIAL);
    }

    @Test
    void getMountainDetailReturnsDetailData() {
        MountainDetailResponse detail = new MountainDetailResponse(
                new MountainDetailResponse.MountainInfo(
                        1L, "관악산", "서울", 632.2, Difficulty.NORMAL, 90,
                        List.of("image"), 37.0, 127.0, false
                ),
                List.of(new MountainDetailResponse.CourseInfo(
                        10L, "정상 코스", Difficulty.NORMAL, 1500.0, 90, "입구", "정상"
                )),
                new MountainDetailResponse.TransportationGroup(
                        Map.of("상행", List.of(new MountainDetailResponse.TransportationItem(
                                1L, TransportationType.BUS, "버스", "버스 설명"
                        ))),
                        Map.of("입구", List.of(new MountainDetailResponse.TransportationItem(
                                2L, TransportationType.PARKING, "주차장", "주차 설명"
                        )))
                ),
                Map.of("입구", List.of(AmenityType.RESTROOM)),
                List.of(new MountainDetailResponse.RestaurantSectionInfo(
                        20L,
                        "근처 맛집",
                        List.of(new MountainDetailResponse.RestaurantInfo(30L, "식당", "한식", "image", "map"))
                )),
                List.of(new MountainDetailResponse.ReviewInfo(
                        40L, "review-image", "작성자", "좋아요", Difficulty.NORMAL, "정상 코스"
                ))
        );

        when(mountainDetailQueryRepository.findDetailByMountainId(1L)).thenReturn(Optional.of(detail));
        when(mountainLikeRepository.existsByUser_IdAndMountain_Id(1L, 1L)).thenReturn(true);

        MountainDetailResponse response = mountainService.getMountainDetail(1L, 1L);

        assertThat(response.mountain().mountainId()).isEqualTo(1L);
        assertThat(response.mountain().likedByMe()).isTrue();
        assertThat(response.courses().getFirst().courseId()).isEqualTo(10L);
        assertThat(response.transportations().publicTransport()).containsKey("상행");
        assertThat(response.transportations().parking()).containsKey("입구");
        assertThat(response.amenities()).containsEntry("입구", List.of(AmenityType.RESTROOM));
        assertThat(response.restaurantSections().getFirst().restaurants().getFirst().restaurantId()).isEqualTo(30L);
        assertThat(response.reviews().getFirst().reviewId()).isEqualTo(40L);
        assertThat(response.reviews().getFirst().courseName()).isEqualTo("정상 코스");
    }

    @Test
    void getMountainDetailThrowsWhenMountainMissing() {
        when(mountainDetailQueryRepository.findDetailByMountainId(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> mountainService.getMountainDetail(1L, 1L))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.MOUNTAIN_NOT_FOUND);
    }

    @Test
    void getRecommendedMountainsReturnsTopThreeMountainsByTrackScore() throws Exception {
        User user = user();
        UserOnboarding onboarding = onboarding(user);
        Mountain first = mountain(1L, "첫번째산");
        Mountain second = mountain(2L, "두번째산");
        Mountain third = mountain(3L, "세번째산");
        Mountain fourth = mountain(4L, "네번째산");
        Course firstCourse = course(first);
        Course secondCourse = course(second);
        Course thirdCourse = course(third);
        Course fourthCourse = course(fourth);

        when(userReader.findOnboardingByUserId(1L)).thenReturn(Optional.of(onboarding));
        when(courseRepository.findAllWithMountainForRecommendation())
                .thenReturn(List.of(fourthCourse, secondCourse, firstCourse, thirdCourse));
        when(fitnessLevelCalculator.calculate(user, onboarding))
                .thenReturn(com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE);
        when(trackScorer.evaluate(firstCourse, com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE))
                .thenReturn(evaluation(firstCourse, true, 100));
        when(trackScorer.evaluate(secondCourse, com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE))
                .thenReturn(evaluation(secondCourse, true, 80));
        when(trackScorer.evaluate(thirdCourse, com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE))
                .thenReturn(evaluation(thirdCourse, true, 60));
        when(trackScorer.evaluate(fourthCourse, com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE))
                .thenReturn(evaluation(fourthCourse, true, 40));

        List<MountainRecommendationResponse> result = mountainService.getRecommendedMountains(
                1L,
                37.0,
                127.0
        );

        assertThat(result)
                .extracting(MountainRecommendationResponse::name)
                .containsExactly("첫번째산", "두번째산", "세번째산");
        assertThat(result).hasSize(3);
        assertThat(result.get(0).difficultyLabel()).isEqualTo("중");
        assertThat(result.get(0).mountainHeightM()).isEqualTo(123);
    }

    @Test
    void getRecommendedMountainsSelectsBetterCandidatePerMountain() throws Exception {
        User user = user();
        UserOnboarding onboarding = onboarding(user);
        Mountain mountain = mountain(1L, "관악산");
        Course eligibleCourse = course(mountain);
        Course ineligibleCourse = course(mountain);

        when(userReader.findOnboardingByUserId(1L)).thenReturn(Optional.of(onboarding));
        when(courseRepository.findAllWithMountainForRecommendation())
                .thenReturn(List.of(ineligibleCourse, eligibleCourse));
        when(fitnessLevelCalculator.calculate(user, onboarding))
                .thenReturn(com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE);
        when(trackScorer.evaluate(ineligibleCourse, com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE))
                .thenReturn(evaluation(ineligibleCourse, false, 200));
        when(trackScorer.evaluate(eligibleCourse, com.semosan.api.domain.mountain.enums.FitnessLevel.INTERMEDIATE))
                .thenReturn(evaluation(eligibleCourse, true, 10));

        List<MountainRecommendationResponse> result = mountainService.getRecommendedMountains(1L, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().name()).isEqualTo("관악산");
    }

    @Test
    void getRecommendedMountainsReturnsNearbyMountainsWhenOnboardingIsIncomplete() throws Exception {
        User user = User.createTestUser("recommendation-incomplete-user", DeviceType.IOS);
        Mountain first = mountain(1L, "북한산");
        Mountain second = mountain(5L, "아차산");
        Mountain third = mountain(8L, "관악산");

        when(userReader.findOnboardingByUserId(1L)).thenReturn(Optional.of(onboarding(user)));
        when(mountainRepository.findTopPriorityAmongNearest(37.0, 127.0, 10, 3))
                .thenReturn(List.of(first, second, third));

        List<MountainRecommendationResponse> result = mountainService.getRecommendedMountains(
                1L,
                37.0,
                127.0
        );

        assertThat(result)
                .extracting(MountainRecommendationResponse::mountainId)
                .containsExactly(1L, 5L, 8L);
        assertThat(result)
                .extracting(MountainRecommendationResponse::name)
                .containsExactly("북한산", "아차산", "관악산");
        verifyNoInteractions(courseRepository, fitnessLevelCalculator, trackScorer);
    }

    @Test
    void getRecommendedMountainsReturnsNearbyMountainsWhenOnboardingRowIsMissing() throws Exception {
        User user = User.createTestUser("recommendation-no-onboarding-user", DeviceType.IOS);
        Mountain first = mountain(1L, "북한산");
        Mountain second = mountain(5L, "아차산");
        Mountain third = mountain(8L, "관악산");

        when(userReader.findOnboardingByUserId(1L)).thenReturn(Optional.empty());
        when(userReader.findActiveUserById(1L)).thenReturn(user);
        when(mountainRepository.findTopPriorityAmongNearest(37.0, 127.0, 10, 3))
                .thenReturn(List.of(first, second, third));

        List<MountainRecommendationResponse> result = mountainService.getRecommendedMountains(
                1L,
                37.0,
                127.0
        );

        assertThat(result)
                .extracting(MountainRecommendationResponse::mountainId)
                .containsExactly(1L, 5L, 8L);
        assertThat(result)
                .extracting(MountainRecommendationResponse::name)
                .containsExactly("북한산", "아차산", "관악산");
        verifyNoInteractions(courseRepository, fitnessLevelCalculator, trackScorer);
    }

    private User user() {
        User user = User.createTestUser("recommendation-test-user", DeviceType.IOS);
        user.completeOnboarding(new CompleteOnboardingCommand(
                "테스트",
                null,
                LocalDate.of(1990, 1, 1),
                Gender.MALE,
                175.0,
                70.0
        ));
        return user;
    }

    private UserOnboarding onboarding(User user) {
        return UserOnboarding.create(new CreateUserOnboardingCommand(
                user,
                HikingLevel.EXPERT,
                ExerciseType.HIKING,
                ExerciseFrequency.DAILY,
                ExerciseDuration.OVER_4H
        ));
    }

    private Mountain mountain(Long id, String name) throws Exception {
        Constructor<Mountain> constructor = Mountain.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        Mountain mountain = constructor.newInstance();
        ReflectionTestUtils.setField(mountain, "id", id);
        ReflectionTestUtils.setField(mountain, "name", name);
        ReflectionTestUtils.setField(mountain, "difficulty", Difficulty.NORMAL);
        ReflectionTestUtils.setField(mountain, "altitude", 500.0);
        ReflectionTestUtils.setField(mountain, "address", "주소");
        ReflectionTestUtils.setField(mountain, "duration", 120);
        ReflectionTestUtils.setField(mountain, "imageUrls", List.of("image.jpg"));
        ReflectionTestUtils.setField(mountain, "latitude", 37.5);
        ReflectionTestUtils.setField(mountain, "longitude", 127.0);
        return mountain;
    }

    private MountainThemeSpot themeSpot(Mountain mountain, MountainTheme theme) throws Exception {
        Constructor<MountainThemeSpot> constructor = MountainThemeSpot.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        MountainThemeSpot spot = constructor.newInstance();
        ReflectionTestUtils.setField(spot, "mountain", mountain);
        ReflectionTestUtils.setField(spot, "theme", theme);
        return spot;
    }

    private Course course(Mountain mountain) throws Exception {
        Constructor<Course> constructor = Course.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        Course course = constructor.newInstance();
        ReflectionTestUtils.setField(course, "mountain", mountain);
        return course;
    }

    private MountainMapProjection mapProjection(Long id, Long visitCount) {
        MountainMapProjection projection = mock(MountainMapProjection.class);
        when(projection.getId()).thenReturn(id);
        when(projection.getName()).thenReturn("관악산");
        when(projection.getLatitude()).thenReturn(37.5);
        when(projection.getLongitude()).thenReturn(127.0);
        when(projection.getVisitCount()).thenReturn(visitCount);
        when(projection.getImageUrl()).thenReturn("image.jpg");
        return projection;
    }

    private TrackScorer.TrackEvaluation evaluation(Course course, boolean eligible, double score) {
        return new TrackScorer.TrackEvaluation(
                course,
                new TrackScorer.TrackMetrics(1, 1, 123, 0, 0, 0, 0),
                eligible,
                score,
                score
        );
    }
}
