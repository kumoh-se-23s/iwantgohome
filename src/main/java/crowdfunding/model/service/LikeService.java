package crowdfunding.model.service;

import crowdfunding.config.AppConfig;
import crowdfunding.exception.BusinessException;
import crowdfunding.exception.DbErrors;
import crowdfunding.model.dao.LikeMapper;
import crowdfunding.model.domain.Project;
import crowdfunding.model.dto.LikeResult;
import crowdfunding.model.enums.ApprovalStatus;
import crowdfunding.model.enums.ProjectStatus;
import crowdfunding.model.enums.Role;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.exceptions.PersistenceException;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import java.time.LocalDate;

/**
 * [검사 16] 좋아요 / 좋아요 취소
 *
 *   - "좋아요" 와 "좋아요 취소" 를 따로 고르지 않는다 → 누를 때마다 상태가 바뀐다 (토글)
 *     좋아요가 있으면 지우고, 없으면 추가한다.
 *   - 서포터당 프로젝트 1개 (PK (project_id, user_id) 가 보장)
 *   - 리워드(후원) 신청과 관계없이 누를 수 있다
 *   - 새로 누르는 좋아요는 진행 중인 프로젝트에만 (과제 4.6). 취소는 언제든 가능
 *
 * [담당] 최종 시스템
 */
@RequiredArgsConstructor
public class LikeService {

    private final SqlSessionFactory sqlSessionFactory;

    public LikeResult toggleLike(int userId, int projectId) {
        LocalDate today = AppConfig.today();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                ServiceGuard.requireUser(session, userId, Role.SUPPORTER);
                Project project = ServiceGuard.requireProject(session, projectId);
                if (!ApprovalStatus.APPROVED.matches(project.getApprovalStatus())) {
                    throw new BusinessException("공개된 프로젝트가 아닙니다. (project_id=" + projectId + ")");
                }

                LikeMapper likeMapper = session.getMapper(LikeMapper.class);
                boolean liked;
                if (likeMapper.delete(projectId, userId) == 1) {
                    liked = false;                     // 원래 좋아요가 있었다 → 취소
                } else {
                    boolean inProgress = ProjectStatus.IN_PROGRESS.matches(project.getProjectStatus())
                            && !today.isAfter(project.getEndDate());
                    if (!inProgress) {
                        throw new BusinessException("진행 중인 프로젝트에만 좋아요를 누를 수 있습니다.");
                    }
                    try {
                        likeMapper.insert(projectId, userId);
                    } catch (PersistenceException e) {
                        if (!DbErrors.isDuplicateKey(e)) {   // 같은 서포터가 동시에 두 번 누른 경우는 이미 좋아요 상태
                            throw e;
                        }
                    }
                    liked = true;
                }
                int count = likeMapper.countByProject(projectId);
                session.commit();
                return new LikeResult(liked, count);
            } catch (RuntimeException e) {
                session.rollback();
                throw e;
            }
        }
    }
}
