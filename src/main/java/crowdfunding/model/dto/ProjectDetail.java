package crowdfunding.model.dto;

import crowdfunding.model.domain.Reward;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;

/**
 * 프로젝트 상세 정보 (공통 조회 기능: 프로젝트의 리워드 등 상세 정보)
 *
 *   project    : 프로젝트 요약 + 펀딩 집계
 *   rewards    : 리워드 목록 (가격 · 제공 수량 · 신청 수량 → 잔여 수량, 이미지 형식 · 크기)
 *   reviews    : 리뷰 목록 (최신순)
 *   likedByMe  : (서포터) 내가 좋아요를 눌렀는지
 *   myRewardId : (서포터) 내가 신청한 리워드 reward_id (서버 안), myRewardNo : 화면 번호 (클라이언트)
 *   myQuantity : (서포터) 내가 신청한 수량
 *
 * [담당] 최종 시스템
 */
@Getter
@Setter
@ToString
public class ProjectDetail {

    private ProjectOverview project;
    private List<Reward> rewards = new ArrayList<>();
    private List<ReviewView> reviews = new ArrayList<>();
    private boolean likedByMe;
    private Integer myRewardId;      // (서버 안에서만) 내가 신청한 리워드의 reward_id
    private Integer myRewardNo;      // (클라이언트가 받는 값) 내가 신청한 리워드의 화면 번호, 없으면 null
    private int myQuantity;          // (서포터) 내가 신청한 수량, 없으면 0
}
