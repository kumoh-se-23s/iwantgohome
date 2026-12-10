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
 * 서버가 검증 실패 사유 코드를 보내면 처음부터 다시 입력하지 않고,
 * 그 사유와 관련된 항목만 다시 입력받는다 (fix). 나머지 입력은 그대로 둔다.
 *
 * [담당] 클라이언트 (발표본 설계)
 */
public final class ProjectForm {

    private ProjectForm() {
    }

    // ------------------------------------------------------------------ 처음 입력

    public static ProjectSubmission input(ConsoleInput in, List<Category> categories) {
        ProjectSubmission s = new ProjectSubmission();
        System.out.println("   ── 프로젝트 정보 (한 줄에 하나씩, 복사·붙여넣기 가능) ──");
        s.title = in.line("   제목 (30자 이하): ");
        s.description = in.line("   내용: ");
        s.startDate = in.line("   펀딩 시작일 (yyyy-MM-dd): ");
        s.endDate = in.line("   펀딩 종료일 (yyyy-MM-dd): ");
        s.targetAmount = in.integer("   목표 금액 (원): ");
        s.categoryId = in.integer("   카테고리 번호 [" + categoryText(categories) + "]: ");

        int count = in.integer("   리워드 개수 (2개 이상): ");
        for (int i = 1; i <= count; i++) {
            s.rewards.add(inputReward(in, i));
        }
        return s;
    }

    private static RewardSubmission inputReward(ConsoleInput in, int no) {
        System.out.println("   ── 리워드 " + no + " ──");
        RewardSubmission r = new RewardSubmission();
        r.name = in.line("   리워드 이름: ");
        r.description = in.line("   제공 내용 (설명): ");
        r.price = in.integer("   후원 금액 (원): ");
        r.quantity = in.integer("   제공 가능 수량 (0 = 무제한): ");
        r.deliveryDate = in.line("   제공 예정일 (yyyy-MM-dd, 엔터 = 미정): ");
        readImage(in, r, false);
        return r;
    }

    // ------------------------------------------------------------------ 틀린 부분만 고치기

    /** 입력값을 고쳐서 다시 보낼 수 있는 실패 사유인지 (권한 · 형식 · 서버 오류 · 업무 규칙 위반은 해당 없음) */
    public static boolean isFixable(byte reason) {
        return switch (reason) {
            case Protocol.FAIL_MISSING, Protocol.FAIL_TITLE_LENGTH, Protocol.FAIL_DATE, Protocol.FAIL_AMOUNT,
                 Protocol.FAIL_REWARD_COUNT, Protocol.FAIL_NO_LIMITED, Protocol.FAIL_CATEGORY,
                 Protocol.FAIL_NO_IMAGE, Protocol.FAIL_IMAGE_TYPE, Protocol.FAIL_IMAGE_SIZE -> true;
            default -> false;
        };
    }

    /**
     * 서버가 알려 준 실패 사유와 관련된 항목만 다시 입력받는다. 각 항목은 현재 값을 보여 주고 엔터 = 그대로.
     * 서버는 처음 걸린 사유 하나만 알려 주므로, 고친 뒤 다시 보냈을 때 다른 사유로 실패하면 그 항목을 또 고친다.
     */
    public static void fix(ConsoleInput in, ProjectSubmission s, List<Category> categories, byte reason) {
        switch (reason) {
            case Protocol.FAIL_MISSING -> fixMissing(in, s);
            case Protocol.FAIL_TITLE_LENGTH -> fixLength(in, s);
            case Protocol.FAIL_DATE -> fixDates(in, s);
            case Protocol.FAIL_AMOUNT -> fixAmounts(in, s);
            case Protocol.FAIL_CATEGORY -> s.categoryId = keepInt(in, "카테고리 번호 [" + categoryText(categories) + "]",
                    s.categoryId);
            case Protocol.FAIL_REWARD_COUNT -> addRewards(in, s);
            case Protocol.FAIL_NO_LIMITED -> fixQuantities(in, s);
            case Protocol.FAIL_NO_IMAGE, Protocol.FAIL_IMAGE_TYPE, Protocol.FAIL_IMAGE_SIZE -> fixImages(in, s);
            default -> { }
        }
    }

    /** 0x11 미입력 : 비어 있는 칸만 */
    private static void fixMissing(ConsoleInput in, ProjectSubmission s) {
        if (isBlank(s.title)) {
            s.title = in.line("   제목 (30자 이하): ");
        }
        if (isBlank(s.description)) {
            s.description = in.line("   내용: ");
        }
        if (isBlank(s.startDate)) {
            s.startDate = in.line("   펀딩 시작일 (yyyy-MM-dd): ");
        }
        if (isBlank(s.endDate)) {
            s.endDate = in.line("   펀딩 종료일 (yyyy-MM-dd): ");
        }
        for (int i = 0; i < s.rewards.size(); i++) {
            if (isBlank(s.rewards.get(i).name)) {
                s.rewards.get(i).name = in.line("   리워드 " + (i + 1) + " 이름: ");
            }
        }
    }

    /** 0x12 길이 : 제목(30자) · 리워드 이름/설명(255자) 중 긴 칸만 */
    private static void fixLength(ConsoleInput in, ProjectSubmission s) {
        boolean asked = false;
        if (length(s.title) > Protocol.MAX_TITLE_LENGTH) {
            s.title = keepLine(in, "제목 (30자 이하, 지금 " + length(s.title) + "자)", s.title);
            asked = true;
        }
        for (int i = 0; i < s.rewards.size(); i++) {
            RewardSubmission r = s.rewards.get(i);
            if (length(r.name) > 255) {
                r.name = keepLine(in, "리워드 " + (i + 1) + " 이름 (255자 이하, 지금 " + length(r.name) + "자)", r.name);
                asked = true;
            }
            if (length(r.description) > 255) {
                r.description = keepLine(in, "리워드 " + (i + 1) + " 설명 (255자 이하, 지금 " + length(r.description)
                        + "자)", r.description);
                asked = true;
            }
        }
        if (!asked) {   // 클라이언트가 세는 글자 수와 서버가 다를 때를 대비해 제목은 꼭 한 번 묻는다
            s.title = keepLine(in, "제목 (30자 이하)", s.title);
        }
    }

    /** 0x13 날짜 : 시작일 · 종료일 · 리워드 제공 예정일 */
    private static void fixDates(ConsoleInput in, ProjectSubmission s) {
        System.out.println("   (시작일은 오늘 이후, 시작일 ≤ 종료일, 리워드 제공일 ≥ 종료일, 형식 yyyy-MM-dd)");
        s.startDate = keepLine(in, "펀딩 시작일", s.startDate);
        s.endDate = keepLine(in, "펀딩 종료일", s.endDate);
        for (int i = 0; i < s.rewards.size(); i++) {
            RewardSubmission r = s.rewards.get(i);
            String current = isBlank(r.deliveryDate) ? "미정" : r.deliveryDate;
            String input = in.line("   리워드 " + (i + 1) + " 제공 예정일 [현재: " + current + "] (엔터 = 그대로, - = 미정): ");
            if (input.equals("-")) {
                r.deliveryDate = "";
            } else if (!input.isEmpty()) {
                r.deliveryDate = input;
            }
        }
    }

    /** 0x14 금액 · 값 : 목표 금액 · 리워드 가격 · 수량 */
    private static void fixAmounts(ConsoleInput in, ProjectSubmission s) {
        System.out.println("   (목표 금액 · 가격은 0보다 크게, 수량은 0 이상 - 0 = 무제한)");
        s.targetAmount = keepInt(in, "목표 금액 (원)", s.targetAmount);
        for (int i = 0; i < s.rewards.size(); i++) {
            RewardSubmission r = s.rewards.get(i);
            r.price = keepInt(in, "리워드 " + (i + 1) + " [" + r.name + "] 후원 금액 (원)", r.price);
            r.quantity = keepInt(in, "리워드 " + (i + 1) + " [" + r.name + "] 제공 가능 수량", r.quantity);
        }
    }

    /** 0x15 리워드 수 : 2개가 될 때까지 리워드를 더 입력 (이미 입력한 리워드는 그대로) */
    private static void addRewards(ConsoleInput in, ProjectSubmission s) {
        System.out.println("   지금 리워드 " + s.rewards.size() + "개 → " + (2 - s.rewards.size()) + "개를 더 입력합니다.");
        while (s.rewards.size() < 2) {
            s.rewards.add(inputReward(in, s.rewards.size() + 1));
        }
    }

    /** 0x16 수량 제한 : 리워드별 제공 가능 수량 (1개 이상은 1 이상으로) */
    private static void fixQuantities(ConsoleInput in, ProjectSubmission s) {
        System.out.println("   (리워드 중 1개 이상은 제공 수량을 1 이상으로 제한해야 합니다. 0 = 무제한)");
        for (int i = 0; i < s.rewards.size(); i++) {
            RewardSubmission r = s.rewards.get(i);
            r.quantity = keepInt(in, "리워드 " + (i + 1) + " [" + r.name + "] 제공 가능 수량", r.quantity);
        }
    }

    /** 0x21 · 0x22 · 0x23 이미지 : 리워드별 이미지 파일 (이미지가 없는 리워드는 꼭 입력) */
    private static void fixImages(ConsoleInput in, ProjectSubmission s) {
        System.out.println("   (리워드마다 PNG 또는 JPEG 이미지 1개, 5MB 이하)");
        for (int i = 0; i < s.rewards.size(); i++) {
            RewardSubmission r = s.rewards.get(i);
            System.out.println("   ── 리워드 " + (i + 1) + " [" + r.name + "] 이미지: " + imageText(r) + " ──");
            readImage(in, r, r.image != null && r.image.length > 0);
        }
    }

    // ------------------------------------------------------------------ 입력 도우미

    /** 현재 값을 보여 주고 엔터 = 그대로 */
    private static String keepLine(ConsoleInput in, String label, String current) {
        String input = in.line("   " + label + " [현재: " + shorten(current) + "] (엔터 = 그대로): ");
        return input.isEmpty() ? current : input;
    }

    private static int keepInt(ConsoleInput in, String label, int current) {
        return in.integerOr(String.format("   %s [현재: %,d] (엔터 = 그대로): ", label, current), current);
    }

    /**
     * 이미지 파일 경로 입력 → 파일 읽기. 경로에 파일이 없으면 다시 입력
     * @param allowKeep true 면 엔터 = 지금 이미지 그대로
     */
    private static void readImage(ConsoleInput in, RewardSubmission r, boolean allowKeep) {
        while (true) {
            String input = in.line(allowKeep ? "   이미지 파일 경로 (PNG/JPEG, 엔터 = 그대로): " : "   이미지 파일 경로 (PNG/JPEG): ");
            String pathText = input.replace("\"", "").strip();   // 윈도우 "경로로 복사" 의 따옴표 제거
            if (allowKeep && pathText.isEmpty()) {
                return;
            }
            try {
                Path path = Path.of(pathText);
                if (!pathText.isEmpty() && Files.isRegularFile(path)) {
                    r.image = Files.readAllBytes(path);
                    r.imageFormat = formatOf(pathText);
                    r.imageFile = path.getFileName().toString();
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

    private static String imageText(RewardSubmission r) {
        if (r.image == null || r.image.length == 0) {
            return "없음";
        }
        return String.format("%s (%,d바이트)", r.imageFile == null ? "파일" : r.imageFile, r.image.length);
    }

    private static String categoryText(List<Category> categories) {
        StringBuilder cat = new StringBuilder();
        for (Category c : categories) {
            cat.append(c.getCategoryId()).append(' ').append(c.getCategoryName()).append("  ");
        }
        return cat.toString().trim();
    }

    /** 긴 값은 화면에 앞부분만 보여 준다 */
    private static String shorten(String s) {
        if (isBlank(s)) {
            return "(비어 있음)";
        }
        return s.length() <= 40 ? s : s.substring(0, 40) + "…";
    }

    private static int length(String s) {
        return s == null ? 0 : s.strip().length();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
