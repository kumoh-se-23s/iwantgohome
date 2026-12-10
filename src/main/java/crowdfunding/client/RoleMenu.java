package crowdfunding.client;

import crowdfunding.model.domain.Category;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 메이커 · 관리자 · 서포터 메뉴의 공통 부분.
 *   - 메뉴 반복: 기능 하나를 끝내면 다시 메뉴로 돌아온다 (프로그램을 재시작하지 않는다)
 *   - call(): 요청을 보내고, 결과-성공이면 DATA 를 읽을 PacketReader, 실패면 사유를 한글로 출력하고 null
 *   - 공통 기능: 프로젝트 상세 보기, 리워드 이미지 저장
 *
 * [담당] 클라이언트
 */
public abstract class RoleMenu {

    protected final ServerConnection conn;
    protected final ConsoleInput in;
    protected final String userName;

    protected RoleMenu(ServerConnection conn, ConsoleInput in, String userName) {
        this.conn = conn;
        this.in = in;
        this.userName = userName;
    }

    /** 메뉴 제목과 항목 (번호 순서대로) */
    protected abstract String title();

    protected abstract String[] items();

    /** 고른 번호의 기능 실행 (0 = 로그아웃은 공통 처리) */
    protected abstract void select(int choice) throws IOException, ProtocolFormatException;

    /** 로그아웃할 때까지 메뉴를 반복한다. 통신 오류(IOException)는 ClientMain 이 처리한다 */
    public void run() throws IOException {
        while (true) {
            System.out.println();
            System.out.println("========== " + title() + " (" + userName + ") ==========");
            String[] items = items();
            for (int i = 0; i < items.length; i++) {
                System.out.printf("  %d. %s%n", i + 1, items[i]);
            }
            System.out.println("  0. 로그아웃");
            int choice = in.integer("선택> ");
            if (choice == 0) {
                call(Protocol.REQ_LOGOUT, null);
                ClientView.info("로그아웃했습니다.");
                return;
            }
            if (choice < 0 || choice > items.length) {
                ClientView.fail("메뉴 번호를 다시 입력해 주세요.");
                continue;
            }
            System.out.println("▶ " + items[choice - 1]);
            try {
                select(choice);
            } catch (ProtocolFormatException e) {
                ClientView.fail("서버 응답 형식 오류: " + e.getMessage());
            }
        }
    }

    // ------------------------------------------------------------------ 통신 도우미

    /** 요청 → 결과. 성공이면 DATA 읽기 도구, 실패면 사유 출력 후 null */
    protected PacketReader call(byte code, PacketWriter data) throws IOException {
        Message result = conn.request(Message.request(code, data));
        if (result.isSuccess()) {
            return result.reader();
        }
        if (result.isFail()) {
            ClientView.fail(result.failText());
        } else {
            ClientView.fail("예상하지 못한 메시지 " + result);
        }
        return null;
    }

    protected static PacketWriter intData(int value) {
        return new PacketWriter().writeInt(value);
    }

    // ------------------------------------------------------------------ 공통 기능

    protected List<Category> categories() throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_CATEGORIES, null);
        return r == null ? List.of() : Payloads.readCategories(r);
    }

    /** 프로젝트 상세 (리워드 · 잔여 수량 · 리뷰). 성공하면 상세 정보, 실패하면 null */
    protected ProjectDetail showDetail(int projectId) throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_PROJECT_DETAIL, intData(projectId));
        if (r == null) {
            return null;
        }
        ProjectDetail detail = Payloads.readDetail(r);
        ClientView.detail(detail);
        return detail;
    }

    /** 리워드 이미지를 서버에서 받아 downloads 폴더에 저장 (등록한 이미지가 제대로 전송 · 저장되었는지 확인) */
    protected void saveRewardImage() throws IOException, ProtocolFormatException {
        int projectId = in.integer("프로젝트 번호: ");
        int rewardNo = in.integer("리워드 번호 (프로젝트 상세의 [리워드 N]): ");
        PacketReader r = call(Protocol.REQ_REWARD_IMAGE, new PacketWriter().writeInt(projectId).writeInt(rewardNo));
        if (r == null) {
            return;
        }
        String name = r.readString();
        String type = r.readString();
        byte[] image = r.readBytes();
        Path dir = Path.of("downloads");
        Files.createDirectories(dir);
        Path file = dir.resolve("project" + projectId + "_reward" + rewardNo + (type.endsWith("png") ? ".png" : ".jpg"));
        Files.write(file, image);
        ClientView.ok(String.format("[%s] 이미지 %,d바이트 저장 → %s", name, image.length, file.toAbsolutePath()));
    }
}
