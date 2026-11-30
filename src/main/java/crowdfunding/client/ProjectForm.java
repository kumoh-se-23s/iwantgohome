package crowdfunding.client;

import crowdfunding.model.domain.Category;
import crowdfunding.protocol.ProjectSubmission;
import crowdfunding.protocol.ProjectSubmission.RewardSubmission;
import crowdfunding.protocol.Protocol;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * ② 프로젝트 정보 요청을 받은 뒤 "필수 입력정보 입력" 단계 (클라이언트)
 *
 *   프로젝트 : 제목 · 내용 · 시작일 · 종료일 · 목표 금액 · 카테고리
 *   리워드   : 2개 이상, 이름 · 설명 · 가격 · 제공 가능 수량 · 제공 예정일 · 이미지
 *   리워드마다 이미지 파일 경로를 입력받아 파일을 읽는다 (경로에 파일이 없으면 다시 입력)
 *
 * 값이 올바른지(제목 30자, 날짜, 금액, 리워드 수, 이미지 형식 · 크기)는 서버가 검사한다.
 * (발표본: 다른 언어로 만든 클라이언트도 접속한다고 가정해서 최종 검증은 서버)
 * 클라이언트는 숫자 칸에 숫자가 들어갔는지, 이미지 파일이 있는지만 확인한다.
 *
 * [담당] 클라이언트 (발표본 설계)
 */
public final class ProjectForm {

    private ProjectForm() {
    }

    public static ProjectSubmission input(ConsoleInput in, List<Category> categories) {
        ProjectSubmission s = new ProjectSubmission();
        System.out.println("   ── 프로젝트 정보 (한 줄에 하나씩, 복사·붙여넣기 가능) ──");
        s.title = in.line("   제목 (30자 이하): ");
        s.description = in.line("   내용: ");
        s.startDate = in.line("   펀딩 시작일 (yyyy-MM-dd): ");
        s.endDate = in.line("   펀딩 종료일 (yyyy-MM-dd): ");
        s.targetAmount = in.integer("   목표 금액 (원): ");
        StringBuilder cat = new StringBuilder();
        for (Category c : categories) {
            cat.append(c.getCategoryId()).append(' ').append(c.getCategoryName()).append("  ");
        }
        s.categoryId = in.integer("   카테고리 번호 [" + cat.toString().trim() + "]: ");

        int count = in.integer("   리워드 개수 (2개 이상): ");
        for (int i = 1; i <= count; i++) {
            System.out.println("   ── 리워드 " + i + " ──");
            RewardSubmission r = new RewardSubmission();
            r.name = in.line("   리워드 이름: ");
            r.description = in.line("   제공 내용 (설명): ");
            r.price = in.integer("   후원 금액 (원): ");
            r.quantity = in.integer("   제공 가능 수량 (0 = 무제한): ");
            r.deliveryDate = in.line("   제공 예정일 (yyyy-MM-dd, 엔터 = 미정): ");
            readImage(in, r);
            s.rewards.add(r);
        }
        return s;
    }

    /** 이미지 파일 경로 입력 → 파일 읽기. 경로에 파일이 없으면 다시 입력 */
    private static void readImage(ConsoleInput in, RewardSubmission r) {
        while (true) {
            String input = in.line("   이미지 파일 경로 (PNG/JPEG): ");
            String pathText = input.replace("\"", "").strip();   // 윈도우 "경로로 복사" 의 따옴표 제거
            try {
                Path path = Path.of(pathText);
                if (!pathText.isEmpty() && Files.isRegularFile(path)) {
                    r.image = Files.readAllBytes(path);
                    r.imageFormat = formatOf(pathText);
                    System.out.printf("      → %s 읽음 (%,d바이트)%n", path.toAbsolutePath(), r.image.length);
                    return;
                }
            } catch (InvalidPathException | IOException e) {
                // 아래에서 다시 입력받는다
            }
            System.out.println("      파일이 없습니다. 다시 입력해 주세요. (현재 폴더: " + Path.of("").toAbsolutePath() + ")");
        }
    }

    /** 확장자로 이미지 형식 바이트를 정한다. 실제 내용이 맞는지는 서버가 파일 시그니처로 다시 확인한다 */
    private static byte formatOf(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".png")) {
            return Protocol.IMAGE_PNG;
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return Protocol.IMAGE_JPEG;
        }
        return Protocol.IMAGE_UNKNOWN;
    }
}
