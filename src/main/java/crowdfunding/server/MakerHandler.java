package crowdfunding.server;

import crowdfunding.model.dto.FundingStatus;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.ProtocolFormatException;

import java.util.List;

/**
 * 메이커 요청 (프로젝트 등록 · 재신청은 ProjectRegistrationHandler)
 *
 *   0x20 내 프로젝트 목록      : 승인 상태 · 거절 사유 · 진행 상태 (신청/진행/종료된 모든 프로젝트)
 *   0x21 프로젝트별 펀딩 현황  : [검사 4] 총 펀딩 금액, 리워드별 신청/잔여 수량, 서포터와 배송지
 *   0x22 프로젝트 리뷰 조회    : [검사 5] 최신순
 *
 * [담당] 서버 (메이커)
 */
public class MakerHandler {

    private final Services services;

    public MakerHandler(Services services) {
        this.services = services;
    }

    public Message myProjects(Session session) {
        PacketWriter w = new PacketWriter();
        Payloads.writeOverviews(w, services.projectQuery().findMyProjects(session.userId()));
        return Message.success(w);
    }

    /** DATA: 프로젝트 번호 (0 = 승인된 내 프로젝트 전체) */
    public Message fundingStatus(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        List<FundingStatus> list = projectId == 0
                ? services.fundingStatus().getFundingStatus(session.userId())
                : List.of(services.fundingStatus().getFundingStatus(session.userId(), projectId));
        PacketWriter w = new PacketWriter();
        Payloads.writeFundingStatuses(w, list);
        return Message.success(w);
    }

    /** DATA: 프로젝트 번호 */
    public Message reviews(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        PacketWriter w = new PacketWriter();
        Payloads.writeReviews(w, services.projectQuery().findReviewsOfMyProject(session.userId(), projectId));
        return Message.success(w);
    }
}
