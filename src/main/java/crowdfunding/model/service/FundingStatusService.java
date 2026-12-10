package crowdfunding.model.service;

import crowdfunding.exception.BusinessException;
import crowdfunding.model.dao.ProjectMapper;
import crowdfunding.model.dto.FundingStatus;
import crowdfunding.model.enums.Role;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import java.util.List;

/**
 * 메이커의 프로젝트별 펀딩 현황
 *
 *   [검사 4] getFundingStatus(makerId)            : 내 승인된 프로젝트 전부
 *            getFundingStatus(makerId, projectId) : 프로젝트 한 개 ("내 프로젝트에 누가 펀딩했는지")
 *   (관리자) getFundingStatusForAdmin             : 프로젝트 개설자 · 후원자 정보
 *
 * 보여 주는 것: 프로젝트별 총 펀딩 금액 · 달성률,
 *              리워드별 신청 수량 / 잔여 수량, 신청한 서포터와 배송지
 *
 * [담당] D
 */
@RequiredArgsConstructor
public class FundingStatusService {

    private final SqlSessionFactory sqlSessionFactory;   // ServerMain(Services) 에서 생성자로 넣어 준다
    private final ProjectCloseService closeService;

    /** [검사 4] 메이커의 승인된 프로젝트 전체의 펀딩 현황 (최신 프로젝트 먼저) */
    public List<FundingStatus> getFundingStatus(int makerId) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, makerId, Role.MAKER);
            return session.getMapper(ProjectMapper.class).findFundingStatus(makerId, null, true);
        }
    }

    /** 메이커의 프로젝트 한 개의 펀딩 현황 (본인 프로젝트만 볼 수 있음) */
    public FundingStatus getFundingStatus(int makerId, int projectId) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, makerId, Role.MAKER);
            ServiceGuard.requireOwnProject(session, makerId, projectId);
            List<FundingStatus> list = session.getMapper(ProjectMapper.class).findFundingStatus(makerId, projectId, true);
            if (list.isEmpty()) {
                throw new BusinessException("승인된 프로젝트만 펀딩 현황을 볼 수 있습니다. (project_id=" + projectId + ")");
            }
            return list.get(0);
        }
    }

    /**
     * (관리자) 프로젝트 한 개의 펀딩 현황 : 개설자 정보와 함께 볼 리워드별 후원자 정보.
     * 승인 대기 · 거절 프로젝트도 조회된다 (후원자는 아직 없고 리워드만 보인다).
     */
    public FundingStatus getFundingStatusForAdmin(int adminId, int projectId) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, adminId, Role.ADMIN);
            ServiceGuard.requireProject(session, projectId);
            List<FundingStatus> list = session.getMapper(ProjectMapper.class).findFundingStatus(null, projectId, false);
            if (list.isEmpty()) {
                throw new BusinessException("존재하지 않는 프로젝트입니다. (project_id=" + projectId + ")");
            }
            return list.get(0);
        }
    }
}
