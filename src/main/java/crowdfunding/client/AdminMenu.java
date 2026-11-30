package crowdfunding.client;

import crowdfunding.model.dto.FundingStatus;
import crowdfunding.model.dto.ProjectOverview;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;
import crowdfunding.view.ResultView;

import java.io.IOException;
import java.util.List;

/**
 * 관리자 메뉴
 *
 *   1 승인 대기 목록
 *   2 프로젝트 상세 보기 (리워드)
 *   3 프로젝트 승인                         [검사 6]
 *   4 프로젝트 거절 (사유 작성)             [검사 7]
 *   5 전체 프로젝트 등록 · 승인 현황
 *   6 프로젝트별 펀딩 현황 (정렬)           [검사 8·9]
 *   7 프로젝트 개설자 · 후원자 정보
 *   8 리워드 이미지 저장
 *
 * [담당] 클라이언트 (관리자)
 */
public class AdminMenu extends RoleMenu {

    public AdminMenu(ServerConnection conn, ConsoleInput in, String userName) {
        super(conn, in, userName);
    }

    @Override
    protected String title() {
        return "관리자 메뉴";
    }

    @Override
    protected String[] items() {
        return new String[]{
                "승인 대기 목록",
                "프로젝트 상세 보기 (리워드)",
                "프로젝트 등록 신청 승인",
                "프로젝트 등록 신청 거절 (사유 작성)",
                "전체 프로젝트 등록 · 승인 현황",
                "프로젝트별 펀딩 현황 (기본 최신순 / 정렬)",
                "프로젝트 개설자 · 후원자 정보",
                "리워드 이미지 저장"};
    }

    @Override
    protected void select(int choice) throws IOException, ProtocolFormatException {
        switch (choice) {
            case 1 -> waiting();
            case 2 -> showDetail(in.integer("프로젝트 번호: "));
            case 3 -> approve();
            case 4 -> reject();
            case 5 -> allProjects();
            case 6 -> fundingOverview();
            case 7 -> funders();
            case 8 -> saveRewardImage();
            default -> { }
        }
    }

    private void waiting() throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_WAITING_PROJECTS, null);
        if (r != null) {
            ClientView.projectStates(Payloads.readOverviews(r), true);
        }
    }

    private void approve() throws IOException, ProtocolFormatException {
        int projectId = in.integer("승인할 프로젝트 번호: ");
        PacketReader r = call(Protocol.REQ_APPROVE, intData(projectId));
        if (r != null) {
            ClientView.ok("프로젝트 " + r.readInt() + "번 승인 완료 → 서포터에게 공개 (펀딩 진행 중)");
        }
    }

    private void reject() throws IOException, ProtocolFormatException {
        int projectId = in.integer("거절할 프로젝트 번호: ");
        String reason = in.line("거절 사유: ");
        PacketReader r = call(Protocol.REQ_REJECT, new PacketWriter().writeInt(projectId).writeString(reason));
        if (r != null) {
            ClientView.ok("프로젝트 " + r.readInt() + "번 거절 완료 (사유가 메이커에게 전달됩니다)");
        }
    }

    private void allProjects() throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_ALL_PROJECTS, null);
        if (r != null) {
            ClientView.projectStates(Payloads.readOverviews(r), true);
        }
    }

    /** [검사 8·9] 기본 최신순, 총 펀딩 금액 / 달성률 / 서포터 수 기준 오름 · 내림차순 */
    private void fundingOverview() throws IOException, ProtocolFormatException {
        int sort = in.integerOr("정렬 기준 [0 최신순(기본)  1 총 펀딩 금액  2 달성률  3 서포터 수] (엔터 = 0): ", 0);
        if (sort < 0 || sort > 3) {
            ClientView.fail("0 ~ 3 중에서 골라 주세요.");
            return;
        }
        boolean asc = false;
        if (sort != 0) {
            int dir = in.integerOr("정렬 방향 [1 내림차순  2 오름차순] (엔터 = 1): ", 1);
            asc = dir == 2;
        }
        PacketReader r = call(Protocol.REQ_ALL_FUNDING, new PacketWriter().writeByte(sort).writeBoolean(asc));
        if (r != null) {
            String[] names = {"최신순", "총 펀딩 금액", "달성률", "서포터 수"};
            ClientView.info("정렬: " + names[sort] + (sort == 0 ? "" : asc ? " 오름차순" : " 내림차순"));
            ClientView.fundingOverview(Payloads.readOverviews(r));
        }
    }

    /** 프로젝트 개설자 정보 + 리워드별 후원자 정보 */
    private void funders() throws IOException, ProtocolFormatException {
        int projectId = in.integer("프로젝트 번호: ");
        PacketReader r = call(Protocol.REQ_PROJECT_FUNDERS, intData(projectId));
        if (r == null) {
            return;
        }
        ProjectOverview p = Payloads.readOverview(r);
        List<FundingStatus> status = Payloads.readFundingStatuses(r);
        ClientView.info(String.format("개설자: %s (연락처 %s) | 카테고리 %s | 등록일 %s",
                p.getMakerName(), p.getMakerPhone(), p.getCategoryName(), ResultView.dateTime(p.getCreatedAt())));
        ResultView.fundingStatus(status);
    }
}
