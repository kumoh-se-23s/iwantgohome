package crowdfunding.model.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDate;

/**
 * ProjectMapper.overview 동적 쿼리 조건. 비어 있는(null) 조건은 WHERE 에서 빠진다.
 *
 *   makerId        : 이 메이커의 프로젝트만
 *   approvalStatus : draft / waiting / approved / reject
 *   projectId      : 한 건만 (상세 보기)
 *   sort           : LATEST(기본, 최신순) / AMOUNT(총 펀딩 금액) / RATE(달성률) / SUPPORTERS(서포터 수)
 *   asc            : true 오름차순 / false 내림차순 (LATEST 는 항상 최신순)
 *
 * [담당] 최종 시스템
 */
@Getter
@Setter
@ToString
@NoArgsConstructor
public class ProjectOverviewCondition {

    public static final String SORT_LATEST = "LATEST";
    public static final String SORT_AMOUNT = "AMOUNT";
    public static final String SORT_RATE = "RATE";
    public static final String SORT_SUPPORTERS = "SUPPORTERS";

    private Integer makerId;
    private String approvalStatus;
    private Integer projectId;
    private String sort = SORT_LATEST;
    private boolean asc;
    private LocalDate today;   // 펀딩중/펀딩종료 판단 기준일 (Service 가 채운다)

    public static ProjectOverviewCondition ofMaker(int makerId) {
        ProjectOverviewCondition c = new ProjectOverviewCondition();
        c.setMakerId(makerId);
        return c;
    }

    public static ProjectOverviewCondition ofApproval(String approvalStatus) {
        ProjectOverviewCondition c = new ProjectOverviewCondition();
        c.setApprovalStatus(approvalStatus);
        return c;
    }

    public static ProjectOverviewCondition ofProject(int projectId) {
        ProjectOverviewCondition c = new ProjectOverviewCondition();
        c.setProjectId(projectId);
        return c;
    }
}
