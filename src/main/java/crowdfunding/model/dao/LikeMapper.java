package crowdfunding.model.dao;

import org.apache.ibatis.annotations.Param;

/**
 * project_like 테이블 SQL (resources/mapper/LikeMapper.xml)
 * PK (project_id, user_id) → 서포터는 프로젝트당 좋아요 1개
 */
public interface LikeMapper {

    boolean exists(@Param("projectId") int projectId, @Param("userId") int userId);

    int insert(@Param("projectId") int projectId, @Param("userId") int userId);

    /** 바뀐 행 수 (1 = 좋아요가 있어서 지움, 0 = 원래 없었음) */
    int delete(@Param("projectId") int projectId, @Param("userId") int userId);

    int countByProject(@Param("projectId") int projectId);
}
