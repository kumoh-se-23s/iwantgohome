package crowdfunding.model.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 프로젝트 한 건의 요약 + 펀딩 집계 (승인 상태와 상관없이 쓰는 목록용)
 *
 *   메이커  : 내 프로젝트 목록 (승인 상태 · 거절 사유 · 진행 상태)
 *   관리자  : 승인 대기 목록, 전체 등록 · 승인 현황, 프로젝트별 펀딩 현황 (정렬)
 *   공통    : 프로젝트 상세의 윗부분
 *
 * ProjectMapper.xml 의 overview (MyBatis 동적 쿼리) 가 채운다.
 *
 * [담당] 최종 시스템
 */
@Getter
@Setter
@ToString
public class ProjectOverview {

    private int projectId;
    private String projectName;
    private String projectDescription;
    private int categoryId;
    private String categoryName;
    private int makerId;
    private String makerName;
    private String makerPhone;
    private String approvalStatus;    // draft / waiting / approved / reject
    private String rejectReason;
    private String projectStatus;     // in_progress / success / fail (승인 전 NULL)
    private String supporterState;    // 펀딩중 / 펀딩종료 / - (승인 전)
    private LocalDate startDate;
    private LocalDate endDate;
    private int targetAmount;
    private long totalAmount;         // 모인 금액
    private int supporterCount;       // 후원자 수
    private int likeCount;            // 좋아요 수
    private LocalDateTime createdAt;

    /** 달성률 (%) */
    public double getAchieveRate() {
        return targetAmount == 0 ? 0 : totalAmount * 100.0 / targetAmount;
    }
}
