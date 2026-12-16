package com.semosan.api.domain.admin.dto.response;

/**
 * 코스를 강제 삭제하면 함께 지워지는 데이터 건수.
 *
 * @param activeTrackingSessions 진행 중(IN_PROGRESS)·일시정지(PAUSED) 세션 수. 1 이상이면 삭제할 수 없다.
 * @param recordPosts            등산 기록을 공유한 커뮤니티 기록 게시글 수 (soft delete 된 글 포함)
 * @param recordPostComments     위 기록 게시글에 달린 댓글 수
 * @param hasLinkedData          사용자 데이터가 하나라도 연결돼 있는지. false 면 강제 삭제 없이도 지워진다.
 * @param deletable              진행 중인 트래킹이 없어 삭제할 수 있는지
 */
public record AdminCourseDeletionImpactResponse(
        Long courseId,
        String courseName,
        long hikingRecords,
        long reviews,
        long difficultyFeedbacks,
        long courseLikes,
        long trackingSessions,
        long activeTrackingSessions,
        long trackingPhotos,
        long recordPosts,
        long recordPostComments,
        boolean hasLinkedData,
        boolean deletable
) {

    public static AdminCourseDeletionImpactResponse of(
            Long courseId,
            String courseName,
            long hikingRecords,
            long reviews,
            long difficultyFeedbacks,
            long courseLikes,
            long trackingSessions,
            long activeTrackingSessions,
            long trackingPhotos,
            long recordPosts,
            long recordPostComments
    ) {
        boolean hasLinkedData =
                hikingRecords + reviews + difficultyFeedbacks + courseLikes + trackingSessions + recordPosts > 0;
        return new AdminCourseDeletionImpactResponse(courseId, courseName,
                hikingRecords, reviews, difficultyFeedbacks, courseLikes,
                trackingSessions, activeTrackingSessions, trackingPhotos,
                recordPosts, recordPostComments,
                hasLinkedData, activeTrackingSessions == 0);
    }
}
