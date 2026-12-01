package crowdfunding.model.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * [검사 17] (MyPage) 서포터의 후원 내역 한 줄
 *   프로젝트명, 신청한 리워드(수량), 후원 금액(가격 × 수량), 신청일, 펀딩 상태(진행/마감), 리뷰 작성 여부
 *
 * [담당] 최종 시스템
 */
@Getter
@Setter
@ToString
public class MyFunding {

    private int projectId;
    private String projectName;
    private int rewardId;
    private String rewardName;
    private int rewardNo;              // 프로젝트 안의 리워드 순번 (화면에 보이는 번호)
    private int rewardPrice;           // 리워드 한 개 가격
    private int quantity;              // 신청 수량
    private long fundingAmount;        // 후원 금액 = 리워드 가격 × 신청 수량
    private LocalDateTime fundedDate;
    private String projectStatus;      // in_progress / success / fail
    private String supporterState;     // 펀딩중 / 펀딩종료
    private boolean reviewed;          // 리뷰 작성 여부
}
