package com.semosan.api.domain.admin.dto.response;

import com.semosan.api.domain.mountain.entity.Course;

import java.time.LocalDateTime;

/**
 * 숨긴 코스 한 건. 영구 삭제하면 함께 지워지는 데이터 건수(impact)를 같이 내려 준다.
 */
public record AdminDeletedCourseResponse(
        Long courseId,
        String courseName,
        Long mountainId,
        String mountainName,
        LocalDateTime deletedAt,
        AdminCourseDeletionImpactResponse impact
) {

    public static AdminDeletedCourseResponse of(Course course, AdminCourseDeletionImpactResponse impact) {
        return new AdminDeletedCourseResponse(
                course.getId(),
                course.getName(),
                course.getMountain().getId(),
                course.getMountain().getName(),
                course.getDeletedAt(),
                impact
        );
    }
}
