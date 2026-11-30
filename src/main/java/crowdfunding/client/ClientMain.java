package crowdfunding.client;

import crowdfunding.model.domain.User;
import crowdfunding.model.enums.Role;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;

import java.io.IOException;
import java.net.ConnectException;

/**
 * 크라우드펀딩 클라이언트 실행 클래스 (메이커 · 서포터 · 관리자 공용, 텍스트 콘솔)
 *
 *   실행 인자 : [서버 주소] [포트]   (없으면 실행 후 입력, 엔터 = localhost:9000)
 *   예) IntelliJ Program arguments 에 "192.168.0.10"
 *       .\gradlew.bat runClient --console=plain --args="192.168.0.10"
 *       java -jar build\libs\crowdfunding-all.jar 192.168.0.10
 *
 * 흐름
 *   서버 접속 → 로그인 → 로그인한 사용자 유형에 맞는 메뉴 (메이커 / 관리자 / 서포터)
 *   → 로그아웃하면 다시 로그인 화면 (프로그램을 재시작하지 않고 여러 계정으로 시연 가능)
 *   서버 응답이 30초 동안 없거나 연결이 끊기면 '서버 응답 없음' 출력 후 다시 접속한다.
 *
 * [담당] 클라이언트
 */
public class ClientMain {

    public static void main(String[] args) {
        ConsoleInput in = new ConsoleInput();
        String host;
        int port = Protocol.DEFAULT_PORT;
        if (args.length >= 1) {
            host = args[0];
            if (args.length >= 2) {
                port = Integer.parseInt(args[1]);
            }
        } else {
            String input = in.line("서버 주소 (엔터 = localhost): ");
            host = input.isEmpty() ? "localhost" : input;
        }

        try {
            while (true) {
                try (ServerConnection conn = new ServerConnection(host, port)) {
                    System.out.println("서버(" + host + ":" + port + ")에 접속했습니다.");
                    if (!loginLoop(conn, in)) {
                        System.out.println("프로그램을 종료합니다.");
                        return;
                    }
                } catch (ServerConnection.NoResponseException e) {
                    System.out.println("   [실패] 서버 응답 없음 → 연결을 다시 맺고 처음 화면으로 돌아갑니다.");
                } catch (ConnectException e) {
                    System.out.println("   [실패] 서버에 연결할 수 없습니다. (" + host + ":" + port + ") 서버가 켜져 있는지 확인하세요.");
                    if (!in.yes("다시 접속할까요?")) {
                        return;
                    }
                } catch (IOException e) {
                    System.out.println("   [실패] 서버와 연결이 끊어졌습니다: " + e.getMessage());
                    if (!in.yes("다시 접속할까요?")) {
                        return;
                    }
                }
            }
        } catch (ConsoleInput.EndOfInputException e) {
            System.out.println();
            System.out.println("입력이 끝나 프로그램을 종료합니다.");
        }
    }

    /**
     * 로그인 → 역할별 메뉴 → 로그아웃 → 다시 로그인 을 반복한다.
     * @return false = 사용자가 종료를 고름
     */
    private static boolean loginLoop(ServerConnection conn, ConsoleInput in) throws IOException {
        while (true) {
            System.out.println();
            System.out.println("================ 크라우드펀딩 로그인 ================");
            String loginId = in.line("아이디 (q = 종료): ");
            if (loginId.equalsIgnoreCase("q")) {
                return false;
            }
            String password = in.line("비밀번호: ");

            Message result = conn.request(Message.request(Protocol.REQ_LOGIN,
                    new PacketWriter().writeString(loginId).writeString(password)));
            if (!result.isSuccess()) {
                ClientView.fail(result.failText());
                continue;
            }
            User user;
            try {
                user = Payloads.readLoginUser(result.reader());
            } catch (ProtocolFormatException e) {
                ClientView.fail("서버 응답 형식 오류: " + e.getMessage());
                continue;
            }
            ClientView.ok(user.getUserName() + "님 환영합니다. (" + Role.labelOf(user.getRole()) + ")");

            String name = user.getUserName() + " / " + user.getLoginId();
            RoleMenu menu;
            if (Role.MAKER.matches(user.getRole())) {
                menu = new MakerMenu(conn, in, name);
            } else if (Role.ADMIN.matches(user.getRole())) {
                menu = new AdminMenu(conn, in, name);
            } else {
                menu = new SupporterMenu(conn, in, name);
            }
            menu.run();   // 로그아웃하면 돌아온다
        }
    }
}
