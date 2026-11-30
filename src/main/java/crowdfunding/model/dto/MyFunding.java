package crowdfunding.model.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * [검사 17] (MyPage) 서포터의 후원 내역 한 줄
 *   프로젝트명, 신청한 리워드, 후원 금액, 신청일, 펀딩 상태(진행/마감), 리뷰 작성 여부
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
    private int rewardPrice;           // 후원 금액 = 신청한 리워드 가격
    private LocalDateTime fundedDate;
    private String projectStatus;      // in_progress / success / fail
    private String supporterState;     // 펀딩중 / 펀딩종료
    private boolean reviewed;          // 리뷰 작성 여부
}
