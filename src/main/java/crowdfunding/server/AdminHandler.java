package crowdfunding.server;

import crowdfunding.exception.BusinessException;
import crowdfunding.model.dto.FundingStatus;
import crowdfunding.model.dto.ProjectOverviewCondition;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;

import java.util.List;

/**
 * 관리자 요청
 *
 *   0x30 승인 대기 목록
 *   0x31 승인                     [검사 6]
 *   0x32 거절 + 사유              [검사 7]
 *   0x33 프로젝트별 펀딩 현황     [검사 8·9] 기본 최신순, 총 펀딩 금액 / 달성률 / 서포터 수 (오름·내림)
 *   0x34 전체 등록 · 승인 현황
 *   0x35 프로젝트 개설자 · 후원자 정보
 *
 * [담당] 서버 (관리자)
 */
public class AdminHandler {

    private final Services services;

    public AdminHandler(Services services) {
        this.services = services;
    }

    public Message waitingProjects(Session session) {
        PacketWriter w = new PacketWriter();
        Payloads.writeOverviews(w, services.projectQuery().findWaitingProjects(session.userId()));
        return Message.success(w);
    }

    /** DATA: 프로젝트 번호 → 성공 DATA: 프로젝트 번호 */
    public Message approve(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        services.admin().approveProject(session.userId(), projectId);
        ServerLog.info("프로젝트 " + projectId + "번 승인");
        return Message.success(new PacketWriter().writeInt(projectId));
    }

    /** DATA: 프로젝트 번호, 거절 사유(str) → 성공 DATA: 프로젝트 번호 */
    public Message reject(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        String reason = r.readString();
        r.expectEnd();
        services.admin().rejectProject(session.userId(), projectId, reason);
        ServerLog.info("프로젝트 " + projectId + "번 거절 (사유: " + reason + ")");
        return Message.success(new PacketWriter().writeInt(projectId));
    }

    /** DATA: 정렬 기준(1바이트), 오름차순 여부(1바이트) */
    public Message fundingOverview(Session session, PacketReader r) throws ProtocolFormatException {
        byte sortCode = r.readByte();
        boolean asc = r.readBoolean();
        r.expectEnd();
        String sort = switch (sortCode) {
            case Protocol.SORT_LATEST -> ProjectOverviewCondition.SORT_LATEST;
            case Protocol.SORT_TOTAL_AMOUNT -> ProjectOverviewCondition.SORT_AMOUNT;
            case Protocol.SORT_ACHIEVE_RATE -> ProjectOverviewCondition.SORT_RATE;
            case Protocol.SORT_SUPPORTERS -> ProjectOverviewCondition.SORT_SUPPORTERS;
            default -> throw new BusinessException("알 수 없는 정렬 기준입니다: " + sortCode);
        };
        PacketWriter w = new PacketWriter();
        Payloads.writeOverviews(w, services.projectQuery().findFundingOverview(session.userId(), sort, asc));
        return Message.success(w);
    }

    public Message allProjects(Session session) {
        PacketWriter w = new PacketWriter();
        Payloads.writeOverviews(w, services.projectQuery().findAllProjects(session.userId()));
        return Message.success(w);
    }

    /** DATA: 프로젝트 번호 → 성공 DATA: 프로젝트 현황(개설자 정보 포함) + 펀딩 현황(리워드별 후원자) */
    public Message projectFunders(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        PacketWriter w = new PacketWriter();
        Payloads.writeOverview(w, services.projectQuery().findDetail(session.userId(), projectId).getProject());
        FundingStatus status = services.fundingStatus().getFundingStatusForAdmin(session.userId(), projectId);
        Payloads.writeFundingStatuses(w, List.of(status));
        return Message.success(w);
    }
}
