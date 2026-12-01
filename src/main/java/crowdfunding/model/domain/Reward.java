package crowdfunding.model.domain;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * reward 테이블 한 행.
 *
 * rewardAmount 는 "제공 가능 수량"이고 NULL 이면 수량 무제한이다.
 * NULL 을 담아야 해서 int 가 아니라 Integer 를 쓴다.
 *
 * 이미지(reward_image, reward_image_type)는 프로젝트 등록 신청(소켓 ③ 정보 응답)으로 받은 원본을 저장한다.
 * 목록 조회 때는 이미지 바이트는 읽지 않고 형식과 크기(imageSize)만 읽는다.
 *
 * [담당] 공통 기반
 */
@Getter
@Setter
@ToString
public class Reward {

    private int rewardId;                     // reward_id            PK (DB 내부 번호, 화면에는 보이지 않음)
    private int rewardNo;                     // (계산 값)            프로젝트 안의 리워드 순번 1, 2, ... (화면에 보이는 번호)
    private String rewardName;                // reward_name          리워드 이름
    private Integer rewardAmount;             // reward_amount        제공 가능 수량 (NULL = 무제한)
    private int rewardPrice;                  // reward_price         후원 금액
    private int appliedCount;                 // applied_count        지금까지 신청된 수량
    private LocalDateTime rewardDeliveryDate; // reward_delivery_date 제공 시기
    private String rewardDescription;         // reward_description   제공 내용
    private int projectId;                    // project_id           FK → project
    private String rewardImageType;           // reward_image_type    image/png, image/jpeg (없으면 NULL)
    private int imageSize;                    // LENGTH(reward_image) 목록 조회용 (바이트 수, 없으면 0)
    @ToString.Exclude   // 바이트 배열은 출력하지 않는다
    private byte[] rewardImage;               // reward_image         이미지 원본 (이미지 받기 · 등록 때만 채움)

    /** 테스트·화면에서 리워드를 간단히 만들기 위한 생성 메소드 */
    public static Reward of(String name, String description, int price, Integer amount, LocalDateTime deliveryDate) {
        Reward r = new Reward();
        r.setRewardName(name);
        r.setRewardDescription(description);
        r.setRewardPrice(price);
        r.setRewardAmount(amount);
        r.setRewardDeliveryDate(deliveryDate);
        return r;
    }

    /** 수량이 제한된 리워드인지 */
    public boolean isLimited() {
        return rewardAmount != null;
    }

    /** 남은 수량 (무제한이면 null) */
    public Integer getRemaining() {
        return isLimited() ? rewardAmount - appliedCount : null;
    }

    /** 지금 한 개 더 신청할 수 있는지 */
    public boolean hasStock() {
        return hasStock(1);
    }

    /** 지금 quantity 개를 더 신청할 수 있는지 */
    public boolean hasStock(int quantity) {
        return !isLimited() || (long) appliedCount + quantity <= rewardAmount;
    }
}
