package crowdfunding.client;

import crowdfunding.model.domain.Category;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.ProjectSubmission;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;
import crowdfunding.view.ResultView;

import java.io.IOException;
import java.util.List;

/**
 * 메이커 메뉴
 *
 *   1 프로젝트 등록 신청 (리워드 포함)   [검사 1·2]  발표본 ①②③④
 *   2 내 프로젝트 목록                   승인 상태 · 거절 사유 · 진행 상태
 *   3 거절된 프로젝트 수정 및 재신청     [검사 3]    ①' 이후 ②③④ 는 등록과 같다
 *   4 프로젝트 상세 보기
 *   5 프로젝트별 펀딩 현황               [검사 4]
 *   6 프로젝트 리뷰 조회 (최신순)        [검사 5]
 *   7 리워드 이미지 저장
 *
 * [담당] 클라이언트 (메이커)
 */
public class MakerMenu extends RoleMenu {

    public MakerMenu(ServerConnection conn, ConsoleInput in, String userName) {
        super(conn, in, userName);
    }

    @Override
    protected String title() {
        return "메이커 메뉴";
    }

    @Override
    protected String[] items() {
        return new String[]{
                "프로젝트 등록 신청 (리워드 등록 후 신청)",
                "내 프로젝트 목록 (승인 상태 · 거절 사유)",
                "거절된 프로젝트 수정 및 재신청",
                "프로젝트 상세 보기",
                "프로젝트별 펀딩 현황 (총 펀딩 금액 · 리워드별 신청/잔여 · 서포터 배송지)",
                "프로젝트 리뷰 조회 (최신순)",
                "리워드 이미지 저장"};
    }

    @Override
    protected void select(int choice) throws IOException, ProtocolFormatException {
        switch (choice) {
            case 1 -> register(null);
            case 2 -> myProjects();
            case 3 -> resubmit();
            case 4 -> showDetail(in.integer("프로젝트 번호: "));
            case 5 -> fundingStatus();
            case 6 -> reviews();
            case 7 -> saveRewardImage();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ ★ 프로젝트 등록 신청 (발표본 ①~④)

    /**
     * 검증에 실패하면 입력한 내용을 버리지 않고, 실패 사유와 관련된 항목만 고친 뒤 ① 부터 다시 보낸다.
     * (서버는 흐름 한 번에 ③ 을 한 번만 받으므로 다시 보낼 때는 새 흐름을 시작한다. 고치는 동안은 서버가 기다리지 않는다)
     *
     * @param resubmitProjectId null 이면 새 등록(①), 값이 있으면 거절된 프로젝트 재신청(①')
     */
    private void register(Integer resubmitProjectId) throws IOException, ProtocolFormatException {
        List<Category> categories = categories();   // 입력 화면에 보여 줄 카테고리 (흐름 시작 전에 미리 받는다)
        ProjectSubmission submission = null;        // 처음에는 ② 를 받은 뒤 입력, 실패 후에는 고친 값을 그대로 보낸다

        for (int attempt = 1; ; attempt++) {
            // ① 프로젝트 등록 요청 (DATA 없음) / ①' 수정·재신청 요청 (DATA: 프로젝트 번호)
            Message first = resubmitProjectId == null
                    ? Message.headerOnly(Protocol.TYPE_REQUEST, Protocol.REQ_PROJECT_REGISTER)
                    : Message.request(Protocol.REQ_PROJECT_RESUBMIT, intData(resubmitProjectId));
            conn.send(first);

            // ② 프로젝트 정보 요청 수신 (또는 메이커 검증 실패 시 ④ 결과-실패)
            Message second = conn.receive();
            if (second.isFail()) {
                ClientView.fail(second.failText());
                in.discardPending();   // 붙여넣은 입력 블록의 나머지 줄이 메뉴 번호로 들어가지 않도록
                return;
            }
            if (!second.is(Protocol.TYPE_REQUEST, Protocol.REQ_PROJECT_INFO)) {
                ClientView.fail("예상하지 못한 메시지 " + second);
                return;
            }

            // 필수 입력정보 입력 (처음 한 번만) → ③ 정보 응답 (DATA: 프로젝트 + 리워드)
            if (submission == null) {
                ClientView.info("② 프로젝트 정보 요청을 받았습니다. 필수 정보를 입력하세요. (서버 대기 시간 "
                        + Protocol.SERVER_INFO_WAIT_MILLIS / 1000 + "초)");
                submission = ProjectForm.input(in, categories);
            } else {
                ClientView.info("② 프로젝트 정보 요청을 받았습니다. 고친 내용으로 다시 보냅니다. (" + attempt + "번째 신청)");
            }
            byte[] data = submission.encode();
            conn.send(new Message(Protocol.TYPE_RESPONSE, Protocol.RES_PROJECT_INFO, data));
            ClientView.info(String.format("③ 정보 응답 전송 (LENGTH %,d바이트) → 결과 대기", data.length));

            // ④ 결과 출력
            Message result = conn.receive();
            if (result.isSuccess()) {
                int projectId = result.reader().readInt();
                ClientView.ok("프로젝트 " + projectId + "번 " + (resubmitProjectId == null ? "등록 신청" : "수정 · 재신청")
                        + " 완료 (승인 대기)");
                return;
            }
            if (!result.isFail()) {
                ClientView.fail("예상하지 못한 메시지 " + result);
                return;
            }
            ClientView.fail(result.failText());
            if (!retryAfterFail(submission, categories, result.failReason())) {
                ClientView.info("메뉴에서 다시 등록을 시작하면 됩니다.");
                return;
            }
        }
    }

    /**
     * 실패 사유를 보고 다시 보낼지 정한다.
     *   검증 실패 (0x11 ~ 0x17, 0x21 ~ 0x23) : 그 사유와 관련된 항목만 다시 입력 (엔터 = 그대로)
     *   입력 시간 초과 (0x03)                 : 입력한 내용 그대로 다시 보낸다
     *   그 밖 (권한 · 형식 · 업무 규칙 · 서버 오류) : 다시 보내지 않는다
     * @return true 면 ① 부터 다시 신청
     */
    private boolean retryAfterFail(ProjectSubmission submission, List<Category> categories, byte reason) {
        if (reason == Protocol.FAIL_TIMEOUT) {
            return in.yes("   입력한 내용 그대로 다시 신청하시겠습니까?");
        }
        if (!ProjectForm.isFixable(reason)) {
            return false;
        }
        if (!in.yes("   틀린 부분만 고쳐서 다시 신청하시겠습니까? (나머지 입력은 그대로)")) {
            return false;
        }
        ProjectForm.fix(in, submission, categories, reason);
        return true;
    }

    private void resubmit() throws IOException, ProtocolFormatException {
        int projectId = in.integer("재신청할 (거절된) 프로젝트 번호: ");
        if (showDetail(projectId) == null) {   // 현재 내용과 거절 사유를 먼저 보여 준다
            in.discardPending();               // 실패하면 붙여넣은 나머지 줄(중간의 0 = 로그아웃 등)을 버린다
            return;
        }
        System.out.println();
        ClientView.info("위 내용을 참고해 프로젝트 정보와 리워드를 모두 다시 입력합니다.");
        register(projectId);
    }

    // ------------------------------------------------------------------ 조회

    private void myProjects() throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_MY_PROJECTS, null);
        if (r != null) {
            ClientView.projectStates(Payloads.readOverviews(r), false);
        }
    }

    private void fundingStatus() throws IOException, ProtocolFormatException {
        int projectId = in.integerOr("프로젝트 번호 (엔터 = 승인된 내 프로젝트 전체): ", 0);
        PacketReader r = call(Protocol.REQ_MY_FUNDING_STATUS, intData(projectId));
        if (r != null) {
            ResultView.fundingStatus(Payloads.readFundingStatuses(r));
        }
    }

    private void reviews() throws IOException, ProtocolFormatException {
        int projectId = in.integer("프로젝트 번호: ");
        PacketReader r = call(Protocol.REQ_PROJECT_REVIEWS, intData(projectId));
        if (r != null) {
            ClientView.reviews(Payloads.readReviews(r));
        }
    }
}
