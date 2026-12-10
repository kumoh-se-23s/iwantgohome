package crowdfunding.view;

import crowdfunding.model.dto.FunderInfo;
import crowdfunding.model.dto.FundingStatus;
import crowdfunding.model.dto.ProjectSummary;
import crowdfunding.model.dto.RewardStatus;
import crowdfunding.model.dto.ReviewView;
import crowdfunding.model.enums.ProjectStatus;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 콘솔 출력 담당 (MVC 의 View). 클라이언트가 서버에서 받은 결과를 보여 줄 때 쓴다.
 * 데이터를 받아서 보여 주기만 하고, 계산이나 판단은 하지 않는다.
 * (메뉴별 나머지 출력은 client/ClientView)
 *
 * [담당] D (공통 출력)
 */
public final class ResultView {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private ResultView() {
    }

    // ------------------------------------------------------------------ 공통

    private static void info(String text) {
        System.out.println("   " + text);
    }

    public static String won(long amount) {
        return String.format("%,d원", amount);
    }

    public static String dateTime(LocalDateTime t) {
        return t == null ? "-" : t.format(DATE_TIME);
    }

    // ------------------------------------------------------------------ 펀딩 현황 (메이커 · 관리자)

    public static void fundingStatus(List<FundingStatus> list) {
        if (list.isEmpty()) {
            info("승인된 프로젝트가 없습니다.");
            return;
        }
        for (FundingStatus fs : list) {
            fundingStatus(fs);
        }
    }

    public static void fundingStatus(FundingStatus fs) {
        System.out.println();
        System.out.printf("   [프로젝트 %d] %s  | %s | %s ~ %s%n", fs.getProjectId(), fs.getProjectName(),
                ProjectStatus.labelOf(fs.getProjectStatus()), fs.getStartDate(), fs.getEndDate());
        System.out.printf("     총 펀딩 금액 %s / 목표 %s (달성률 %.1f%%)  |  후원 서포터 %d명%n",
                won(fs.getTotalAmount()), won(fs.getTargetAmount()), fs.getAchieveRate(), fs.getSupporterCount());

        for (RewardStatus r : fs.getRewards()) {
            String remain = r.getRewardAmount() == null
                    ? "잔여 무제한"
                    : "잔여 " + r.getRemaining() + "개 (총 " + r.getRewardAmount() + "개)";
            System.out.printf("     - 리워드 %d [%s] %s  |  신청 %d개 / %s%n",
                    r.getRewardNo(), r.getRewardName(), won(r.getRewardPrice()), r.getAppliedCount(), remain);
            if (r.getFunders().isEmpty()) {
                System.out.println("         (아직 신청한 서포터 없음)");
            }
            for (FunderInfo f : r.getFunders()) {
                System.out.printf("         · %s (user %d)  %d개 %s  %s  배송지: %s  [신청 %s]%n",
                        f.getUserName(), f.getUserId(), f.getQuantity(),
                        won((long) r.getRewardPrice() * f.getQuantity()), f.getPhoneNumber(), f.getDeliveryAddress(),
                        dateTime(f.getFundedDate()));
            }
        }
    }

    // ------------------------------------------------------------------ 서포터 프로젝트 목록

    public static void projects(List<ProjectSummary> list) {
        if (list.isEmpty()) {
            info("조건에 맞는 프로젝트가 없습니다.");
            return;
        }
        System.out.println("   " + pad("번호", 4) + pad("상태", 10) + pad("카테고리", 11) + pad("프로젝트명", 26)
                + pad("모인 금액 / 목표 (달성률)", 34) + pad("마감일", 12) + pad("후원", 6) + "좋아요");
        System.out.println("   " + "-".repeat(110));
        for (ProjectSummary p : list) {
            String money = won(p.getTotalAmount()) + " / " + won(p.getTargetAmount())
                    + String.format(" (%.1f%%)", p.getAchieveRate());
            System.out.println("   " + pad(String.valueOf(p.getProjectId()), 4) + pad(p.getSupporterState(), 10)
                    + pad(p.getCategoryName(), 11) + pad(p.getProjectName(), 26) + pad(money, 34)
                    + pad(String.valueOf(p.getEndDate()), 12) + pad(p.getSupporterCount() + "명", 6)
                    + p.getLikeCount());
        }
        info("총 " + list.size() + "개");
    }

    // ------------------------------------------------------------------ 리뷰 한 건 (리워드명 / 별점 / 리뷰)

    public static void review(ReviewView v) {
        if (v == null) {
            info("리뷰 없음");
            return;
        }
        info("프로젝트 : " + v.getProjectName());
        info("작성자   : " + v.getUserName() + "  (" + dateTime(v.getReviewAt()) + ")");
        info("리워드명 : " + v.getRewardName());
        info("별점     : " + v.getStars() + " (" + v.getRating() + "점)");
        info("리뷰     : " + (v.getReviewContent() == null ? "(내용 없음)" : v.getReviewContent()));
    }

    // ------------------------------------------------------------------ 한글 정렬

    /**
     * 콘솔에서 한글은 영문보다 두 칸을 차지해서 String.format("%-10s") 로는 줄이 안 맞는다.
     * 화면에 보이는 폭을 직접 세서 공백을 채운다.
     */
    public static String pad(String s, int width) {
        String text = s == null ? "-" : s;
        int w = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            w += (c >= 0x1100 && c <= 0x11FF) || (c >= 0x3130 && c <= 0x318F)
                    || (c >= 0xAC00 && c <= 0xD7A3) || (c >= 0xFF00 && c <= 0xFFEF) ? 2 : 1;
        }
        return w >= width ? text + " " : text + " ".repeat(width - w);
    }
}
