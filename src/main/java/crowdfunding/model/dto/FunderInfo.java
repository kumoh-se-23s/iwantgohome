package crowdfunding.model.dto;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * [검사 4] 메이커가 보는 "나의 프로젝트에 펀딩한 서포터" 한 명.
 * 이름·연락처는 user 테이블, 배송지는 supporter 테이블에서 가져온다.
 *
 * [담당] D
 */
@Getter
@Setter
@ToString
public class FunderInfo {

    private int userId;
    private String userName;
    private String phoneNumber;
    private String deliveryAddress;
    private int quantity;             // 신청 수량
    private LocalDateTime fundedDate;
}
