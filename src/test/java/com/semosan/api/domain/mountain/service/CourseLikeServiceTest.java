package com.semosan.api.domain.mountain.service;

import com.semosan.api.common.exception.GeneralException;
import com.semosan.api.common.status.ErrorStatus;
import com.semosan.api.domain.mountain.dto.response.CourseLikeToggleResponse;
import com.semosan.api.domain.mountain.entity.Course;
import com.semosan.api.domain.mountain.entity.CourseLike;
import com.semosan.api.domain.mountain.repository.CourseLikeRepository;
import com.semosan.api.domain.mountain.repository.CourseRepository;
import com.semosan.api.domain.user.entity.User;
import com.semosan.api.domain.user.enums.user.DeviceType;
import com.semosan.api.domain.user.service.UserReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Constructor;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CourseLikeServiceTest {

    @Mock
    private CourseLikeRepository courseLikeRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private UserReader userReader;

    @InjectMocks
    private CourseLikeService courseLikeService;

    @Test
    void toggleCourseLikeCreatesLikeWhenNotLiked() throws Exception {
        User user = user(1L);
        Course course = course(10L);

        when(userReader.findActiveUserById(1L)).thenReturn(user);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(courseLikeRepository.findByUser_IdAndCourse_Id(1L, 10L)).thenReturn(Optional.empty());

        CourseLikeToggleResponse response = courseLikeService.toggleCourseLike(1L, 10L);

        assertThat(response.liked()).isTrue();
        verify(courseLikeRepository).insertIgnoreConflict(1L, 10L);
    }

    @Test
    void toggleCourseLikeDeletesLikeWhenAlreadyLiked() throws Exception {
        User user = user(1L);
        Course course = course(10L);
        CourseLike courseLike = CourseLike.create(user, course);

        when(userReader.findActiveUserById(1L)).thenReturn(user);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(courseLikeRepository.findByUser_IdAndCourse_Id(1L, 10L)).thenReturn(Optional.of(courseLike));

        CourseLikeToggleResponse response = courseLikeService.toggleCourseLike(1L, 10L);

        assertThat(response.liked()).isFalse();
        verify(courseLikeRepository).delete(courseLike);
    }

    // ON CONFLICT DO NOTHING이라 동시 요청이 겹치면 insert row가 0개라 예외 없이 liked=true로 흡수된다.
    @Test
    void toggleCourseLikeReturnsLikedWhenConcurrentDuplicateDetected() throws Exception {
        User user = user(1L);
        Course course = course(10L);

        when(userReader.findActiveUserById(1L)).thenReturn(user);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(courseLikeRepository.findByUser_IdAndCourse_Id(1L, 10L)).thenReturn(Optional.empty());
        when(courseLikeRepository.insertIgnoreConflict(1L, 10L)).thenReturn(0);

        CourseLikeToggleResponse response = courseLikeService.toggleCourseLike(1L, 10L);

        assertThat(response.liked()).isTrue();
    }

    @Test
    void toggleCourseLikeThrowsWhenCourseNotFound() {
        when(userReader.findActiveUserById(1L)).thenReturn(user(1L));
        when(courseRepository.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseLikeService.toggleCourseLike(1L, 10L))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.COURSE_NOT_FOUND);
        verify(courseLikeRepository, never()).findByUser_IdAndCourse_Id(1L, 10L);
    }

    @Test
    void toggleCourseLikeRejectsNewLikeOnHiddenCourse() throws Exception {
        Course course = course(10L);
        course.hide(LocalDateTime.now());

        when(userReader.findActiveUserById(1L)).thenReturn(user(1L));
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(courseLikeRepository.findByUser_IdAndCourse_Id(1L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> courseLikeService.toggleCourseLike(1L, 10L))
                .isInstanceOf(GeneralException.class)
                .extracting("errorStatus")
                .isEqualTo(ErrorStatus.COURSE_NOT_FOUND);
        verify(courseLikeRepository, never()).insertIgnoreConflict(1L, 10L);
    }

    // 숨긴 코스에 이미 누른 좋아요는 취소할 수 있어야 한다.
    @Test
    void toggleCourseLikeAllowsUnlikeOnHiddenCourse() throws Exception {
        User user = user(1L);
        Course course = course(10L);
        course.hide(LocalDateTime.now());
        CourseLike courseLike = CourseLike.create(user, course);

        when(userReader.findActiveUserById(1L)).thenReturn(user);
        when(courseRepository.findById(10L)).thenReturn(Optional.of(course));
        when(courseLikeRepository.findByUser_IdAndCourse_Id(1L, 10L)).thenReturn(Optional.of(courseLike));

        CourseLikeToggleResponse response = courseLikeService.toggleCourseLike(1L, 10L);

        assertThat(response.liked()).isFalse();
        verify(courseLikeRepository).delete(courseLike);
    }

    private User user(Long id) {
        User user = User.createTestUser("user-" + id, DeviceType.IOS);
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Course course(Long id) throws Exception {
        Constructor<Course> constructor = Course.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        Course course = constructor.newInstance();
        ReflectionTestUtils.setField(course, "id", id);
        return course;
    }
}
