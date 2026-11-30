package crowdfunding.server;

import crowdfunding.exception.BusinessException;
import crowdfunding.model.enums.Role;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.MessageIO;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;

import java.io.EOFException;
import java.io.IOException;
import java.net.Socket;
import java.net.SocketException;

/**
 * 클라이언트 한 명을 맡는 스레드 (Concurrent 서버: 클라이언트마다 연결 1개 + 스레드 1개)
 *
 * 하는 일
 *   1) 메시지를 하나 받는다 (헤더 6바이트 → LENGTH 만큼 DATA)
 *   2) TYPE · CODE 를 보고 어떤 기능인지 고른다
 *   3) 권한 확인: 로그인 여부, 역할(메이커/관리자/서포터) → 아니면 결과-실패 0x01
 *   4) Service 를 호출하고 결과를 보낸다
 *        성공                 → TYPE 0x03 · CODE 0x01 · DATA 결과 값
 *        DATA 형식 오류       → TYPE 0x03 · CODE 0x02 · 0x02
 *        업무 규칙 위반       → TYPE 0x03 · CODE 0x02 · 0x04 + 메시지 (예: "리워드 잔여 수량이 부족합니다")
 *        그 밖의 서버 오류    → TYPE 0x03 · CODE 0x02 · 0xFF
 *   5) 연결이 끊길 때까지 1)로 돌아간다
 *
 * [담당] 서버
 */
public class ClientHandler implements Runnable {

    private final Socket socket;
    private final Session session = new Session();
    private final CommonHandler common;
    private final MakerHandler maker;
    private final AdminHandler admin;
    private final SupporterHandler supporter;
    private final ProjectRegistrationHandler registration;

    public ClientHandler(Socket socket, Services services) {
        this.socket = socket;
        this.common = new CommonHandler(services);
        this.maker = new MakerHandler(services);
        this.admin = new AdminHandler(services);
        this.supporter = new SupporterHandler(services);
        this.registration = new ProjectRegistrationHandler(services);
    }

    @Override
    public void run() {
        try (Connection conn = new Connection(socket)) {
            ServerLog.info("클라이언트 접속: " + conn.remoteAddress());
            while (true) {
                Message request;
                try {
                    request = conn.receive();
                } catch (MessageIO.TooLargeException e) {
                    ServerLog.info(e.getMessage() + " → 결과-실패 0x23");
                    conn.send(Message.fail(Protocol.FAIL_IMAGE_SIZE));
                    continue;
                }
                Message response = dispatch(conn, request);
                if (response != null) {
                    conn.send(response);
                }
            }
        } catch (EOFException | SocketException e) {
            ServerLog.info("클라이언트 연결 종료: " + session.describe());
        } catch (IOException e) {
            ServerLog.error("통신 오류: " + session.describe(), e);
        }
    }

    /** 메시지 하나를 처리하고 보낼 결과를 돌려준다 (보낼 것이 없으면 null) */
    private Message dispatch(Connection conn, Message req) throws IOException {
        if (req.type() != Protocol.TYPE_REQUEST) {
            if (req.is(Protocol.TYPE_RESPONSE, Protocol.RES_PROJECT_INFO)) {
                // 300초가 지나 등록이 이미 취소된 뒤 늦게 도착한 ③ 정보 응답 → 결과-실패 0x03 을 이미 보냈으므로 버린다
                ServerLog.info("등록 흐름 밖에서 받은 ③ 정보 응답 → 버림 " + req);
                return null;
            }
            return Message.fail(Protocol.FAIL_UNKNOWN_REQUEST);
        }

        byte code = req.code();
        ServerLog.info(String.format("요청 0x%02X %s (LENGTH %d) ← %s", code, name(code), req.length(), session.describe()));

        // ---- 권한 확인
        if (code != Protocol.REQ_LOGIN) {
            Role required = requiredRole(code);
            boolean allowed = session.isLoggedIn() && (required == null || session.hasRole(required));
            if (!allowed) {
                ServerLog.info("권한 없음 → 결과-실패 0x01");
                return Message.fail(Protocol.FAIL_NO_PERMISSION);
            }
        }

        try {
            PacketReader r = req.reader();
            return switch (code) {
                // 공통
                case Protocol.REQ_LOGIN -> common.login(session, r);
                case Protocol.REQ_LOGOUT -> common.logout(session);
                case Protocol.REQ_CATEGORIES -> common.categories();
                case Protocol.REQ_PROJECT_DETAIL -> common.projectDetail(session, r);
                case Protocol.REQ_REWARD_IMAGE -> common.rewardImage(session, r);
                // 메이커
                case Protocol.REQ_PROJECT_REGISTER -> {
                    r.expectEnd();   // ① 은 DATA 없음 (LENGTH 0)
                    yield registration.handle(conn, session, null);
                }
                case Protocol.REQ_PROJECT_RESUBMIT -> {
                    int projectId = r.readInt();
                    r.expectEnd();
                    yield registration.handle(conn, session, projectId);
                }
                case Protocol.REQ_MY_PROJECTS -> maker.myProjects(session);
                case Protocol.REQ_MY_FUNDING_STATUS -> maker.fundingStatus(session, r);
                case Protocol.REQ_PROJECT_REVIEWS -> maker.reviews(session, r);
                // 관리자
                case Protocol.REQ_WAITING_PROJECTS -> admin.waitingProjects(session);
                case Protocol.REQ_APPROVE -> admin.approve(session, r);
                case Protocol.REQ_REJECT -> admin.reject(session, r);
                case Protocol.REQ_ALL_FUNDING -> admin.fundingOverview(session, r);
                case Protocol.REQ_ALL_PROJECTS -> admin.allProjects(session);
                case Protocol.REQ_PROJECT_FUNDERS -> admin.projectFunders(session, r);
                // 서포터
                case Protocol.REQ_SEARCH -> supporter.search(r);
                case Protocol.REQ_APPLY_REWARD -> supporter.applyReward(session, r);
                case Protocol.REQ_CANCEL_FUNDING -> supporter.cancelFunding(session, r);
                case Protocol.REQ_TOGGLE_LIKE -> supporter.toggleLike(session, r);
                case Protocol.REQ_MY_FUNDINGS -> supporter.myFundings(session);
                case Protocol.REQ_WRITE_REVIEW -> supporter.writeReview(session, r);
                case Protocol.REQ_MY_INFO -> supporter.myInfo(session);
                case Protocol.REQ_UPDATE_MY_INFO -> supporter.updateMyInfo(session, r);
                default -> Message.fail(Protocol.FAIL_UNKNOWN_REQUEST);
            };
        } catch (ProtocolFormatException e) {
            ServerLog.info("형식 오류: " + e.getMessage() + " → 결과-실패 0x02");
            return Message.fail(Protocol.FAIL_FORMAT);
        } catch (BusinessException e) {
            ServerLog.info("처리 불가: " + e.getMessage());
            return Message.businessFail(e.getMessage());
        } catch (RuntimeException e) {
            ServerLog.error("요청 처리 중 오류", e);
            return Message.fail(Protocol.FAIL_SERVER);
        }
    }

    /** 이 요청을 쓸 수 있는 역할. null = 로그인만 하면 누구나 */
    private static Role requiredRole(byte code) {
        if (code == Protocol.REQ_PROJECT_REGISTER || code == Protocol.REQ_PROJECT_RESUBMIT
                || (code >= 0x20 && code <= 0x2F)) {
            return Role.MAKER;
        }
        if (code >= 0x30 && code <= 0x3F) {
            return Role.ADMIN;
        }
        if (code >= 0x40 && code <= 0x4F) {
            return Role.SUPPORTER;
        }
        return null;
    }

    /** 로그 출력용 요청 이름 */
    private static String name(byte code) {
        return switch (code) {
            case Protocol.REQ_PROJECT_REGISTER -> "① 프로젝트 등록 요청";
            case Protocol.REQ_PROJECT_RESUBMIT -> "①' 프로젝트 수정·재신청 요청";
            case Protocol.REQ_LOGIN -> "로그인";
            case Protocol.REQ_LOGOUT -> "로그아웃";
            case Protocol.REQ_CATEGORIES -> "카테고리 목록";
            case Protocol.REQ_PROJECT_DETAIL -> "프로젝트 상세";
            case Protocol.REQ_REWARD_IMAGE -> "리워드 이미지";
            case Protocol.REQ_MY_PROJECTS -> "내 프로젝트 목록";
            case Protocol.REQ_MY_FUNDING_STATUS -> "펀딩 현황";
            case Protocol.REQ_PROJECT_REVIEWS -> "프로젝트 리뷰";
            case Protocol.REQ_WAITING_PROJECTS -> "승인 대기 목록";
            case Protocol.REQ_APPROVE -> "승인";
            case Protocol.REQ_REJECT -> "거절";
            case Protocol.REQ_ALL_FUNDING -> "프로젝트별 펀딩 현황";
            case Protocol.REQ_ALL_PROJECTS -> "등록·승인 현황";
            case Protocol.REQ_PROJECT_FUNDERS -> "개설자·후원자 정보";
            case Protocol.REQ_SEARCH -> "프로젝트 검색";
            case Protocol.REQ_APPLY_REWARD -> "리워드 신청";
            case Protocol.REQ_CANCEL_FUNDING -> "리워드 취소";
            case Protocol.REQ_TOGGLE_LIKE -> "좋아요";
            case Protocol.REQ_MY_FUNDINGS -> "후원 내역";
            case Protocol.REQ_WRITE_REVIEW -> "리뷰 등록";
            case Protocol.REQ_MY_INFO -> "내 정보";
            case Protocol.REQ_UPDATE_MY_INFO -> "내 정보 수정";
            default -> "알 수 없음";
        };
    }
}
