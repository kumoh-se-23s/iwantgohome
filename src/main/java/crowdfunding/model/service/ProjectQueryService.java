package crowdfunding.model.service;

import crowdfunding.config.AppConfig;
import crowdfunding.exception.BusinessException;
import crowdfunding.model.dao.CategoryMapper;
import crowdfunding.model.dao.FundingMapper;
import crowdfunding.model.dao.LikeMapper;
import crowdfunding.model.dao.ProjectMapper;
import crowdfunding.model.dao.ReviewMapper;
import crowdfunding.model.dao.RewardMapper;
import crowdfunding.model.dao.UserMapper;
import crowdfunding.model.domain.Category;
import crowdfunding.model.domain.Funding;
import crowdfunding.model.domain.Reward;
import crowdfunding.model.domain.User;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.model.dto.ProjectOverview;
import crowdfunding.model.dto.ProjectOverviewCondition;
import crowdfunding.model.dto.ReviewView;
import crowdfunding.model.enums.ApprovalStatus;
import crowdfunding.model.enums.Role;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import java.util.List;
import java.util.Set;

/**
 * 사용자별 조회 기능 (요구사항 "사용자별 조회 기능" 표)
 *
 *   공통   : 카테고리 목록, 프로젝트 상세 (리워드 · 잔여 수량 · 리뷰), 리워드 이미지
 *   메이커 : 본인의 프로젝트 정보 (승인 상태 · 거절 사유 · 진행 상태)            [검사 3]
 *            프로젝트 리뷰 조회 (최신순)                                         [검사 5]
 *   관리자 : 승인 대기 목록                                                       [검사 6·7]
 *            프로젝트 등록 및 승인 현황, 개설자 정보
 *            프로젝트별 펀딩 현황 (기본 최신순 / 총 펀딩 금액 · 달성률 · 서포터 수, 오름·내림) [검사 8·9]
 *
 * 공개 범위
 *   서포터 : 승인된 프로젝트만 (승인 전에는 공개되지 않음 - 과제 1.4)
 *   메이커 : 본인 프로젝트 전부 + 승인된 다른 프로젝트
 *   관리자 : 전부
 *
 * [담당] 최종 시스템
 */
@RequiredArgsConstructor
public class ProjectQueryService {

    private static final Set<String> ADMIN_SORTS = Set.of(
            ProjectOverviewCondition.SORT_LATEST, ProjectOverviewCondition.SORT_AMOUNT,
            ProjectOverviewCondition.SORT_RATE, ProjectOverviewCondition.SORT_SUPPORTERS);

    private final SqlSessionFactory sqlSessionFactory;
    private final ProjectCloseService closeService;

    // ------------------------------------------------------------------ 공통

    public List<Category> findCategories() {
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            return session.getMapper(CategoryMapper.class).findAll();
        }
    }

    /** 프로젝트 상세: 요약 + 리워드(잔여 수량) + 리뷰(최신순) + (서포터) 좋아요 · 신청 여부 */
    public ProjectDetail findDetail(int viewerId, int projectId) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            User viewer = requireLogin(session, viewerId);
            ProjectOverview overview = findOverview(session, projectId);
            requireVisible(viewer, overview.getMakerId(), overview.getApprovalStatus(), projectId);

            ProjectDetail detail = new ProjectDetail();
            detail.setProject(overview);
            detail.setRewards(session.getMapper(RewardMapper.class).findByProject(projectId));
            detail.setReviews(session.getMapper(ReviewMapper.class).findByProject(projectId));
            if (Role.SUPPORTER.matches(viewer.getRole())) {
                detail.setLikedByMe(session.getMapper(LikeMapper.class).exists(projectId, viewerId));
                Funding mine = session.getMapper(FundingMapper.class).find(viewerId, projectId);
                detail.setMyRewardId(mine == null ? null : mine.getRewardId());
                detail.setMyQuantity(mine == null ? 0 : mine.getQuantity());
            }
            return detail;
        }
    }

    /**
     * 리워드 이미지 원본 (프로젝트를 볼 수 있는 사용자만)
     * @param rewardNo 프로젝트 안의 리워드 번호 (1, 2, ...)
     */
    public Reward findRewardImage(int viewerId, int projectId, int rewardNo) {
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            User viewer = requireLogin(session, viewerId);
            RewardMapper rewardMapper = session.getMapper(RewardMapper.class);
            Integer rewardId = rewardMapper.findIdByNo(projectId, rewardNo);
            Reward reward = rewardId == null ? null : rewardMapper.findWithImage(rewardId);
            if (reward == null) {
                throw new BusinessException("프로젝트 " + projectId + "번에 리워드 " + rewardNo + "번이 없습니다.");
            }
            ProjectOverview overview = findOverview(session, reward.getProjectId());
            requireVisible(viewer, overview.getMakerId(), overview.getApprovalStatus(), overview.getProjectId());
            if (reward.getRewardImage() == null || reward.getRewardImage().length == 0) {
                throw new BusinessException("이미지가 없는 리워드입니다. (프로젝트 " + projectId + "번 리워드 " + rewardNo + "번)");
            }
            return reward;
        }
    }

    // ------------------------------------------------------------------ 메이커

    /** 본인의 프로젝트 전부 (작성 중 · 승인 대기 · 승인 · 거절), 최신순 */
    public List<ProjectOverview> findMyProjects(int makerId) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, makerId, Role.MAKER);
            ProjectOverviewCondition c = ProjectOverviewCondition.ofMaker(makerId);
            c.setToday(AppConfig.today());
            return session.getMapper(ProjectMapper.class).overview(c);
        }
    }

    /** [검사 5] 내 프로젝트의 리뷰 (최신순) */
    public List<ReviewView> findReviewsOfMyProject(int makerId, int projectId) {
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, makerId, Role.MAKER);
            ServiceGuard.requireOwnProject(session, makerId, projectId);
            return session.getMapper(ReviewMapper.class).findByProject(projectId);
        }
    }

    // ------------------------------------------------------------------ 관리자

    /** 승인 대기 목록 (먼저 신청한 것도 보이도록 최신순 전체) */
    public List<ProjectOverview> findWaitingProjects(int adminId) {
        return adminOverview(adminId, ProjectOverviewCondition.ofApproval(ApprovalStatus.WAITING.getValue()));
    }

    /** 전체 프로젝트 등록 · 승인 현황 (모든 승인 상태, 최신순) */
    public List<ProjectOverview> findAllProjects(int adminId) {
        return adminOverview(adminId, new ProjectOverviewCondition());
    }

    /**
     * [검사 8·9] 프로젝트별 펀딩 현황 (승인된 프로젝트)
     * @param sort LATEST(기본) / AMOUNT(총 펀딩 금액) / RATE(달성률) / SUPPORTERS(서포터 수)
     * @param asc  true 오름차순, false 내림차순
     */
    public List<ProjectOverview> findFundingOverview(int adminId, String sort, boolean asc) {
        String s = sort == null ? ProjectOverviewCondition.SORT_LATEST : sort;
        if (!ADMIN_SORTS.contains(s)) {
            throw new BusinessException("정렬은 LATEST / AMOUNT / RATE / SUPPORTERS 중 하나만 가능합니다.");
        }
        ProjectOverviewCondition c = ProjectOverviewCondition.ofApproval(ApprovalStatus.APPROVED.getValue());
        c.setSort(s);
        c.setAsc(asc);
        return adminOverview(adminId, c);
    }

    private List<ProjectOverview> adminOverview(int adminId, ProjectOverviewCondition condition) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, adminId, Role.ADMIN);
            condition.setToday(AppConfig.today());
            return session.getMapper(ProjectMapper.class).overview(condition);
        }
    }

    // ------------------------------------------------------------------ 내부 도우미

    private User requireLogin(SqlSession session, int userId) {
        User user = session.getMapper(UserMapper.class).findById(userId);
        if (user == null) {
            throw new BusinessException("존재하지 않는 사용자입니다. (user_id=" + userId + ")");
        }
        return user;
    }

    private ProjectOverview findOverview(SqlSession session, int projectId) {
        ProjectOverviewCondition c = ProjectOverviewCondition.ofProject(projectId);
        c.setToday(AppConfig.today());
        List<ProjectOverview> list = session.getMapper(ProjectMapper.class).overview(c);
        if (list.isEmpty()) {
            throw new BusinessException("존재하지 않는 프로젝트입니다. (project_id=" + projectId + ")");
        }
        return list.get(0);
    }

    private void requireVisible(User viewer, int makerId, String approvalStatus, int projectId) {
        boolean visible;
        if (Role.ADMIN.matches(viewer.getRole())) {
            visible = true;
        } else if (Role.MAKER.matches(viewer.getRole())) {
            visible = makerId == viewer.getUserId() || ApprovalStatus.APPROVED.matches(approvalStatus);
        } else {
            visible = ApprovalStatus.APPROVED.matches(approvalStatus);
        }
        if (!visible) {
            throw new BusinessException("공개되지 않은 프로젝트입니다. (project_id=" + projectId + ")");
        }
    }
}
