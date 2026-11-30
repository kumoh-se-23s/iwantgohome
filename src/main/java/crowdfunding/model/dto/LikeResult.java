package crowdfunding.model.dto;

/**
 * [검사 16] 좋아요 토글 결과: 지금 좋아요 상태, 프로젝트의 좋아요 수
 *
 * [담당] 최종 시스템
 */
public record LikeResult(boolean liked, int likeCount) {
}
