package crowdfunding.model.dao;

import crowdfunding.model.domain.Project;
import crowdfunding.model.dto.FundingStatus;
import crowdfunding.model.dto.ProjectOverview;
import crowdfunding.model.dto.ProjectOverviewCondition;
import crowdfunding.model.dto.ProjectSearchCondition;
import crowdfunding.model.dto.ProjectSummary;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * project 테이블 SQL (resources/mapper/ProjectMapper.xml)
 * 여러 명이 같이 쓰는 파일이라 담당 구역별로 나눠 두었다.
 */
public interface ProjectMapper {

    // ===== 공통 =====
    Project findById(@Param("projectId") int projectId);

    /** 종료일이 지난 진행 중 프로젝트를 성공/실패로 마감. 바뀐 행 수 반환 */
    int closeExpiredProjects(@Param("today") LocalDate today);

    // ===== A: 등록 · 신청 · 승인 (검사 1·2·6) =====
    /** 기본 정보 등록 (draft). 생성된 PK 는 project.projectId 에 채워진다 */
    int insertBasicInfo(Project project);

    /** draft/reject → waiting (승인 신청) */
    int submit(@Param("projectId") int projectId);

    /** waiting → approved + in_progress (관리자 승인) */
    int approve(@Param("projectId") int projectId);

    // ===== B: 프로젝트 보기 · 필터링 · 정렬 (검사 11·12·13) =====
    /** ★ MyBatis 동적 쿼리: 조건이 있는 것만 WHERE 에 붙는다 */
    List<ProjectSummary> search(ProjectSearchCondition condition);

    // ===== D: 프로젝트별 펀딩 현황 (검사 4) =====
    /** ★ 3단 중첩 resultMap: 프로젝트 → 리워드 → 서포터. projectId 가 null 이면 메이커의 모든 프로젝트.
     *  approvedOnly = false 이면 승인 전 프로젝트도 (관리자의 개설자 · 후원자 정보) */
    List<FundingStatus> findFundingStatus(@Param("makerId") Integer makerId,
                                          @Param("projectId") Integer projectId,
                                          @Param("approvedOnly") boolean approvedOnly);

    // ===== 최종 시스템 =====
    /** [검사 3] 거절된 프로젝트의 기본 정보 수정 (거절 상태일 때만). 바뀐 행 수 */
    int updateRejected(Project project);

    /** [검사 7] 승인 대기 → 거절 + 사유 */
    int reject(@Param("projectId") int projectId, @Param("reason") String reason);

    /** ★ MyBatis 동적 쿼리: 메이커/승인 상태/프로젝트 조건 + 정렬(총 펀딩 금액 · 달성률 · 서포터 수, 오름/내림) */
    List<ProjectOverview> overview(ProjectOverviewCondition condition);
}
