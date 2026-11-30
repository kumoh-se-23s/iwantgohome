package crowdfunding.server;

import crowdfunding.config.AppConfig;
import crowdfunding.exception.BusinessException;
import crowdfunding.model.domain.Category;
import crowdfunding.model.domain.Project;
import crowdfunding.model.domain.Reward;
import crowdfunding.model.enums.Role;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.MessageIO;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.ProjectSubmission;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * ★ 프로젝트 등록 신청 프로토콜 (최종 발표본 설계 그대로)
 *
 * <pre>
 *   Client                                   Server
 *     │ ① 프로젝트 등록 요청 (0x01/0x01, LENGTH 0) │
 *     │ ───────────────────────────────────────▶ │  메이커 검증 (Session 의 role == maker)
 *     │ ② 프로젝트 정보 요청 (0x01/0x02, LENGTH 0) │     실패 → ④ 결과-실패 0x01 후 탈출
 *     │ ◀─────────────────────────────────────── │
 *   필수 입력정보 입력                               서버는 이 시점부터 300초 대기
 *     │ ③ 정보 응답 (0x02/0x02, LENGTH 가변)       │
 *     │ ───────────────────────────────────────▶ │  프로젝트 정보 검증 (ProjectSubmissionValidator)
 *     │ ④ 결과 (0x03/0x01 프로젝트 번호            │     통과 → DB 에 한 번에 저장 (승인 대기)
 *     │        | 0x03/0x02 실패 사유 코드)         │     저장 중 오류 → 롤백 후 실패 0xFF
 *     │ ◀─────────────────────────────────────── │
 *   결과 출력
 * </pre>
 *
 * 거절된 프로젝트의 수정 · 재신청도 같은 흐름이다. ① 대신 ①' (0x01/0x03, DATA = 프로젝트 번호)
 *
 * [담당] 서버 (발표본 설계)
 */
public class ProjectRegistrationHandler {

    private final Services services;

    public ProjectRegistrationHandler(Services services) {
        this.services = services;
    }

    /**
     * ① 또는 ①' 를 받은 뒤 ②③④ 를 진행한다.
     * @param resubmitProjectId null 이면 새 등록, 값이 있으면 그 거절된 프로젝트의 재신청
     * @return ④ 결과 메시지 (호출한 쪽이 클라이언트에게 보낸다)
     */
    public Message handle(Connection conn, Session session, Integer resubmitProjectId) throws IOException {
        // ---- ① 수신 · 메이커 검증 : 이 연결의 Session 에 저장된 로그인 사용자 정보로 확인
        if (!session.hasRole(Role.MAKER)) {
            ServerLog.info("① 메이커 검증 실패 → ④ 결과-실패 0x01 (권한 없음)");
            return Message.fail(Protocol.FAIL_NO_PERMISSION);
        }
        int makerId = session.userId();
        if (resubmitProjectId != null) {
            try {
                services.makerProject().requireResubmittable(makerId, resubmitProjectId);
            } catch (BusinessException e) {
                return Message.businessFail(e.getMessage());
            }
        }

        // ---- ② 프로젝트 정보 요청 전송 (DATA 없음)
        conn.send(Message.headerOnly(Protocol.TYPE_REQUEST, Protocol.REQ_PROJECT_INFO));
        ServerLog.info("② 프로젝트 정보 요청 전송 → ③ 정보 응답 대기 (최대 "
                + Protocol.SERVER_INFO_WAIT_MILLIS / 1000 + "초)");

        // ---- ③ 정보 응답 수신 (300초)
        Message info;
        try {
            info = conn.receive(Protocol.SERVER_INFO_WAIT_MILLIS);
        } catch (SocketTimeoutException e) {
            ServerLog.info("③ 정보 응답 없음 (300초) → ④ 결과-실패 0x03");
            return Message.fail(Protocol.FAIL_TIMEOUT);
        } catch (MessageIO.TooLargeException e) {
            // 이벤트 1단계: LENGTH 가 허용 최대치를 넘으면 읽지 않고 실패
            ServerLog.info("③ " + e.getMessage() + " → ④ 결과-실패 0x23");
            return Message.fail(Protocol.FAIL_IMAGE_SIZE);
        }
        ServerLog.info("③ 수신 " + info);
        if (!info.is(Protocol.TYPE_RESPONSE, Protocol.RES_PROJECT_INFO)) {
            return Message.fail(Protocol.FAIL_FORMAT);
        }

        // ---- 이벤트: 프로젝트 검증
        // 2단계: LENGTH 만큼 받은 DATA 를 필드 순서대로 나누기 (모자라거나 남으면 0x02)
        ProjectSubmission submission;
        try {
            submission = ProjectSubmission.decode(info.data());
        } catch (ProtocolFormatException e) {
            ServerLog.info("형식 오류: " + e.getMessage() + " → ④ 결과-실패 0x02");
            return Message.fail(Protocol.FAIL_FORMAT);
        }

        // 3·4단계: 프로젝트 정보 검증 · 리워드 검증 (처음 걸린 사유 하나로 실패)
        Set<Integer> categoryIds = services.projectQuery().findCategories().stream()
                .map(Category::getCategoryId).collect(Collectors.toSet());
        byte reason = ProjectSubmissionValidator.validate(submission, categoryIds, AppConfig.today());
        if (reason != 0) {
            ServerLog.info(String.format("검증 실패 → ④ 결과-실패 0x%02X (%s)", reason, Protocol.failMessage(reason)));
            return Message.fail(reason);
        }

        // 5단계: 통과 → DB 에 한 번에 저장 (승인 대기). 저장 중 오류 → 롤백 후 실패 (0xFF)
        Project project = ProjectSubmissionValidator.toProject(submission);
        List<Reward> rewards = ProjectSubmissionValidator.toRewards(submission);
        int projectId;
        try {
            if (resubmitProjectId == null) {
                projectId = services.makerProject().registerWithRewards(makerId, project, rewards);
            } else {
                services.makerProject().resubmitWithRewards(makerId, resubmitProjectId, project, rewards);
                projectId = resubmitProjectId;
            }
        } catch (BusinessException e) {
            ServerLog.info("업무 규칙 위반: " + e.getMessage());
            return Message.businessFail(e.getMessage());
        } catch (RuntimeException e) {
            ServerLog.error("DB 저장 중 오류 (롤백됨) → ④ 결과-실패 0xFF", e);
            return Message.fail(Protocol.FAIL_SERVER);
        }

        // ---- ④ 결과-성공 : DATA = 프로젝트 번호 (LENGTH 4)
        ServerLog.info("④ 결과-성공 : 프로젝트 " + projectId + "번 " + (resubmitProjectId == null ? "등록" : "재신청")
                + " (승인 대기), 리워드 " + rewards.size() + "개");
        return Message.success(new PacketWriter().writeInt(projectId));
    }
}
