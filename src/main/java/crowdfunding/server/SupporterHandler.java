package crowdfunding.server;

import crowdfunding.model.domain.Funding;
import crowdfunding.model.domain.Reward;
import crowdfunding.model.dto.MyInfoForm;
import crowdfunding.model.dto.ProjectSearchCondition;
import crowdfunding.model.dto.ReviewView;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.ProtocolFormatException;

import java.util.List;

/**
 * 서포터 요청
 *
 *   0x40 프로젝트 보기 · 필터링 · 정렬 [검사 11·12·13] (MyBatis 동적 쿼리)
 *   0x41 리워드 신청                   [검사 14·19] 프로젝트당 1종류(여러 개 신청 가능), ★ 제공 가능 수량 동시성 제어
 *   0x42 리워드 취소                   [검사 15]
 *   0x43 좋아요 / 좋아요 취소          [검사 16] 토글
 *   0x44 (MyPage) 후원 내역            [검사 17]
 *   0x45 리뷰와 별점 등록              [검사 18]
 *   0x46 (MyPage) 내 정보 보기
 *   0x47 (MyPage) 개인정보 수정        [검사 10]
 *
 * [담당] 서버 (서포터)
 */
public class SupporterHandler {

    private final Services services;

    public SupporterHandler(Services services) {
        this.services = services;
    }

    /** DATA: 검색어, 카테고리, 진행 상태, 정렬 */
    public Message search(PacketReader r) throws ProtocolFormatException {
        ProjectSearchCondition condition = Payloads.readSearchCondition(r);
        r.expectEnd();
        PacketWriter w = new PacketWriter();
        Payloads.writeSummaries(w, services.projectSearch().search(condition));
        return Message.success(w);
    }

    /**
     * DATA: 프로젝트 번호, 리워드 번호
     * DATA: 프로젝트 번호, 리워드 번호(프로젝트 안의 순번 1, 2, ...), 신청 수량
     * → 성공 DATA: 리워드 번호(순번), 리워드 이름, 리워드 가격, 신청 수량, 후원 금액(8바이트, 가격 × 수량),
     *              잔여 수량(-1 = 무제한, 이 신청 직후 값)
     * 동시성 제어는 FundingService.applyReward (SELECT ... FOR UPDATE + 조건부 UPDATE + 트랜잭션)
     */
    public Message applyReward(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        int rewardNo = r.readInt();
        int quantity = r.readInt();
        r.expectEnd();
        Reward reward = services.funding().applyReward(session.userId(), projectId, rewardNo, quantity);
        long amount = (long) reward.getRewardPrice() * quantity;
        ServerLog.info("리워드 신청 성공: " + session.describe() + " → 프로젝트 " + projectId + " 리워드 " + rewardNo
                + " (reward_id " + reward.getRewardId() + ") " + quantity + "개"
                + (reward.isLimited() ? " (잔여 " + reward.getRemaining() + "개)" : ""));
        PacketWriter w = new PacketWriter();
        w.writeInt(reward.getRewardNo());
        w.writeString(reward.getRewardName());
        w.writeInt(reward.getRewardPrice());
        w.writeInt(quantity);
        w.writeLong(amount);
        w.writeInt(reward.isLimited() ? reward.getRemaining() : -1);
        return Message.success(w);
    }

    /** DATA: 프로젝트 번호 → 성공 DATA: 프로젝트 번호, 되돌린 수량 */
    public Message cancelFunding(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        Funding canceled = services.funding().cancelFunding(session.userId(), projectId);
        ServerLog.info("후원 취소: " + session.describe() + " → 프로젝트 " + projectId
                + " (reward_id " + canceled.getRewardId() + ", " + canceled.getQuantity() + "개)");
        return Message.success(new PacketWriter().writeInt(projectId).writeInt(canceled.getQuantity()));
    }

    /** DATA: 프로젝트 번호 → 성공 DATA: 좋아요 상태(1바이트), 좋아요 수 */
    public Message toggleLike(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        PacketWriter w = new PacketWriter();
        Payloads.writeLikeResult(w, services.like().toggleLike(session.userId(), projectId));
        return Message.success(w);
    }

    public Message myFundings(Session session) {
        PacketWriter w = new PacketWriter();
        Payloads.writeMyFundings(w, services.myPage().findMyFundings(session.userId()));
        return Message.success(w);
    }

    /** DATA: 프로젝트 번호, 별점(int), 리뷰 내용 → 성공 DATA: 등록된 리뷰 (리워드명/별점/리뷰) */
    public Message writeReview(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        int rating = r.readInt();
        String content = r.readString();
        r.expectEnd();
        services.review().writeReview(session.userId(), projectId, rating, content.isBlank() ? null : content);
        ReviewView view = services.review().findMyReview(session.userId(), projectId);
        PacketWriter w = new PacketWriter();
        Payloads.writeReviews(w, List.of(view));
        return Message.success(w);
    }

    public Message myInfo(Session session) {
        PacketWriter w = new PacketWriter();
        Payloads.writeMyInfo(w, services.myPage().findUser(session.userId()),
                services.myPage().findSupporter(session.userId()));
        return Message.success(w);
    }

    /** DATA: 이름, 연락처, 현재 비밀번호, 새 비밀번호, 배송지, 생년월일 ("" = 바꾸지 않음) */
    public Message updateMyInfo(Session session, PacketReader r) throws ProtocolFormatException {
        MyInfoForm form = Payloads.readMyInfoForm(r);
        r.expectEnd();
        services.myPage().updateMyInfo(session.userId(), form);
        return myInfo(session);
    }
}
