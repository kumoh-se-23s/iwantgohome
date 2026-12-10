package crowdfunding.model.service;

import crowdfunding.config.AppConfig;
import crowdfunding.exception.BusinessException;
import crowdfunding.exception.DbErrors;
import crowdfunding.model.dao.FundingMapper;
import crowdfunding.model.dao.RewardMapper;
import crowdfunding.model.dao.SupporterMapper;
import crowdfunding.model.domain.Funding;
import crowdfunding.model.domain.Project;
import crowdfunding.model.domain.Reward;
import crowdfunding.model.enums.ApprovalStatus;
import crowdfunding.model.enums.ProjectStatus;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import java.time.LocalDate;

/**
 * 서포터의 리워드 신청 (후원)
 *
 *   [검사 14] applyReward : 리워드 수량이 줄고, 후원 기록이 남고, 메이커가 확인할 수 있다
 *   [검사 19] applyReward : 수량이 남았으면 성공(기록 O, 수량 변경 O)
 *                           수량이 없으면 실패(기록 X, 수량 변경 X)
 *   [추가 요구사항] 하나의 펀딩에서 리워드 하나를 여러 개 신청 (quantity, 후원 금액 = 가격 × 수량)
 *
 * 리워드는 화면 번호(프로젝트 안의 순번 1, 2, ...)로 고른다. DB 의 reward_id 는 서버 안에서만 쓴다.
 *
 * ★ 동시성 제어 방법 (시연 때 설명할 부분)
 *   리워드 신청 전체가 하나의 트랜잭션이다.
 *   1) SELECT ... FOR UPDATE 로 리워드 행을 잠근다
 *      → 같은 리워드를 동시에 신청한 다른 트랜잭션은 여기서 기다렸다가, 앞사람이 끝난 뒤의 줄어든 수량을 읽는다
 *   2) 남은 수량이 신청 수량보다 적으면 예외 → 롤백 → 후원 기록도, 수량 변경도 남지 않는다
 *   3) 조건부 UPDATE (applied_count + 수량 ≤ reward_amount 일 때만 + 수량) → 0행이면 실패 (이중 안전장치)
 *   4) funding INSERT → PK(user_id, project_id) 가 같은 서포터의 중복 후원을 막는다
 *   5) commit 해야 3)과 4)가 함께 반영된다. 중간에 실패하면 둘 다 취소된다.
 *   + 최종 안전장치: 테이블 CHECK 제약 (applied_count ≤ reward_amount)
 *
 * [담당] C
 */
@RequiredArgsConstructor
public class FundingService {

    private final SqlSessionFactory sqlSessionFactory;   // ServerMain(Services) 에서 생성자로 넣어 준다

    /**
     * 리워드 신청. 실패하면 BusinessException(이유)을 던지고 DB 는 그대로 남는다.
     * @param userId    신청하는 서포터
     * @param projectId 후원할 프로젝트
     * @param rewardNo  그 프로젝트 안의 리워드 번호 (1, 2, ...)
     * @param quantity  신청 수량 (1 ~ AppConfig.MAX_QUANTITY_PER_FUNDING)
     * @return 신청 직후(같은 트랜잭션 안)의 리워드 상태. 잔여 수량은 이 신청까지 반영된 값이다
     *         (commit 뒤에 다시 읽으면 그사이 다른 사람의 신청까지 섞여서 "남은 수량"이 틀어진다)
     */
    public Reward applyReward(int userId, int projectId, int rewardNo, int quantity) {
        LocalDate today = AppConfig.today();
        if (quantity < 1 || quantity > AppConfig.MAX_QUANTITY_PER_FUNDING) {
            throw new BusinessException("신청 수량은 1 ~ " + AppConfig.MAX_QUANTITY_PER_FUNDING + "개만 가능합니다. (입력: "
                    + quantity + ")");
        }
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                RewardMapper rewardMapper = session.getMapper(RewardMapper.class);
                FundingMapper fundingMapper = session.getMapper(FundingMapper.class);

                // 0) 서포터만 후원할 수 있다 (funding.user_id → supporter FK)
                if (!session.getMapper(SupporterMapper.class).exists(userId)) {
                    throw new BusinessException("서포터만 후원할 수 있습니다. (user_id=" + userId + ")");
                }

                // 1) 후원할 수 있는 프로젝트인지: 승인됨 + 진행 중 + 오늘이 펀딩 기간 안
                Project project = ServiceGuard.requireProject(session, projectId);
                if (!ApprovalStatus.APPROVED.matches(project.getApprovalStatus())
                        || !ProjectStatus.IN_PROGRESS.matches(project.getProjectStatus())) {
                    throw new BusinessException("펀딩 중인 프로젝트가 아닙니다. (현재: "
                            + ApprovalStatus.labelOf(project.getApprovalStatus()) + " / "
                            + ProjectStatus.labelOf(project.getProjectStatus()) + ")");
                }
                if (today.isBefore(project.getStartDate())) {
                    throw new BusinessException("아직 펀딩 시작 전입니다. (펀딩예정, 시작일 " + project.getStartDate() + ")");
                }
                if (today.isAfter(project.getEndDate())) {
                    throw new BusinessException("펀딩 기간이 끝났습니다. (" + project.getStartDate()
                            + " ~ " + project.getEndDate() + ")");
                }

                // 2) 하나의 프로젝트에는 하나의 리워드(후원)만 신청 가능
                if (fundingMapper.exists(userId, projectId)) {
                    throw new BusinessException("이미 후원한 프로젝트입니다. (프로젝트당 리워드 1종류만 신청 가능)");
                }

                // 3) 화면 번호 → reward_id, ★ 리워드 행 잠금 → 이 트랜잭션이 끝날 때까지 같은 리워드 신청은 줄을 선다
                Integer rewardId = rewardMapper.findIdByNo(projectId, rewardNo);
                Reward reward = rewardId == null ? null : rewardMapper.findByIdForUpdate(rewardId);
                if (reward == null || reward.getProjectId() != projectId) {
                    throw new BusinessException("이 프로젝트에 리워드 " + rewardNo + "번이 없습니다.");
                }
                if (!reward.hasStock(quantity)) {
                    throw new BusinessException("리워드 잔여 수량이 부족합니다. (수량 " + reward.getRewardAmount()
                            + "개 중 " + reward.getAppliedCount() + "개 신청 완료, 남은 " + reward.getRemaining()
                            + "개 / 신청 " + quantity + "개)");
                }

                // 4) 수량 차감 (조건부 UPDATE: 신청 수량만큼 남아 있을 때만 + quantity)
                if (rewardMapper.increaseAppliedCount(reward.getRewardId(), projectId, quantity) != 1) {
                    throw new BusinessException("리워드 잔여 수량이 부족합니다.");
                }

                // 5) 후원 기록 남기기
                try {
                    fundingMapper.insert(userId, projectId, reward.getRewardId(), quantity);
                } catch (PersistenceException e) {
                    if (DbErrors.isDuplicateKey(e)) {   // 같은 서포터가 동시에 두 번 누른 경우
                        throw new BusinessException("이미 후원한 프로젝트입니다. (프로젝트당 리워드 1종류만 신청 가능)");
                    }
                    throw e;
                }

                session.commit();   // 여기까지 와야 수량 변경 + 후원 기록이 함께 반영된다
                reward.setAppliedCount(reward.getAppliedCount() + quantity);   // 잠금 상태에서 읽은 값 + 내 신청
                return reward;
            } catch (RuntimeException e) {
                session.rollback(); // 하나라도 실패하면 둘 다 취소
                throw e;
            }
        }
    }

    /**
     * [검사 15] 리워드(후원) 취소. 펀딩 중인 프로젝트에서만 가능하다.
     * 신청과 같은 순서로 리워드 행을 먼저 잠근 뒤(FOR UPDATE) 후원 기록 삭제 + 신청 수량 되돌리기를 한 트랜잭션으로 처리
     * → 취소와 신청이 동시에 일어나도 잔여 수량이 어긋나지 않는다.
     * @return 취소한 후원 기록 (리워드 · 수량)
     */
    public Funding cancelFunding(int userId, int projectId) {
        LocalDate today = AppConfig.today();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                RewardMapper rewardMapper = session.getMapper(RewardMapper.class);
                FundingMapper fundingMapper = session.getMapper(FundingMapper.class);

                if (!session.getMapper(SupporterMapper.class).exists(userId)) {
                    throw new BusinessException("서포터만 후원을 취소할 수 있습니다. (user_id=" + userId + ")");
                }
                Project project = ServiceGuard.requireProject(session, projectId);
                if (!ApprovalStatus.APPROVED.matches(project.getApprovalStatus())
                        || !ProjectStatus.IN_PROGRESS.matches(project.getProjectStatus())
                        || today.isAfter(project.getEndDate())) {
                    throw new BusinessException("펀딩이 끝난 프로젝트는 후원을 취소할 수 없습니다.");
                }

                Funding funding = fundingMapper.find(userId, projectId);
                if (funding == null) {
                    throw new BusinessException("이 프로젝트에 후원한 내역이 없습니다. (project_id=" + projectId + ")");
                }
                rewardMapper.findByIdForUpdate(funding.getRewardId());   // ★ 리워드 행 잠금 (신청과 같은 순서)

                if (fundingMapper.delete(userId, projectId, funding.getRewardId()) != 1) {
                    throw new BusinessException("이미 취소된 후원입니다.");
                }
                if (rewardMapper.decreaseAppliedCount(funding.getRewardId(), funding.getQuantity()) != 1) {
                    throw new BusinessException("리워드 신청 수량을 되돌리지 못했습니다.");
                }
                session.commit();   // 기록 삭제 + 수량 복구가 함께 반영된다
                return funding;
            } catch (RuntimeException e) {
                session.rollback();
                throw e;
            }
        }
    }
}
