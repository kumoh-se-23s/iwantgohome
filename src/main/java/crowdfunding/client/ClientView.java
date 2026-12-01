package crowdfunding.client;

import crowdfunding.model.domain.Reward;
import crowdfunding.model.dto.MyFunding;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.model.dto.ProjectOverview;
import crowdfunding.model.dto.ReviewView;
import crowdfunding.model.enums.ApprovalStatus;
import crowdfunding.model.enums.ProjectStatus;
import crowdfunding.view.ResultView;

import java.util.List;

import static crowdfunding.view.ResultView.pad;
import static crowdfunding.view.ResultView.won;

/**
 * 클라이언트 콘솔 출력 (서버에서 받은 결과를 보여 주기만 한다).
 * 프로젝트 목록 · 펀딩 현황 · 리뷰 한 건 출력은 ResultView 를 같이 쓴다.
 *
 * [담당] 클라이언트
 */
public final class ClientView {

    private ClientView() {
    }

    public static void ok(String text) {
        System.out.println("   [성공] " + text);
    }

    public static void fail(String text) {
        System.out.println("   [실패] " + text);
    }

    public static void info(String text) {
        System.out.println("   " + text);
    }

    // ------------------------------------------------------------------ 메이커: 내 프로젝트 / 관리자: 등록 · 승인 현황

    public static void projectStates(List<ProjectOverview> list, boolean showMaker) {
        if (list.isEmpty()) {
            info("프로젝트가 없습니다.");
            return;
        }
        System.out.println("   " + pad("번호", 5) + pad("승인 상태", 11) + pad("진행 상태", 11)
                + (showMaker ? pad("메이커", 9) : "") + pad("카테고리", 11) + pad("프로젝트명", 26)
                + pad("펀딩 기간", 25) + "모인 금액 / 목표 (달성률)");
        System.out.println("   " + "-".repeat(showMaker ? 128 : 119));
        for (ProjectOverview p : list) {
            System.out.println("   " + pad(String.valueOf(p.getProjectId()), 5)
                    + pad(ApprovalStatus.labelOf(p.getApprovalStatus()), 11)
                    + pad(ProjectStatus.labelOf(p.getProjectStatus()), 11)
                    + (showMaker ? pad(p.getMakerName(), 9) : "")
                    + pad(p.getCategoryName(), 11) + pad(p.getProjectName(), 26)
                    + pad(p.getStartDate() + " ~ " + p.getEndDate(), 25)
                    + won(p.getTotalAmount()) + " / " + won(p.getTargetAmount())
                    + String.format(" (%.1f%%)", p.getAchieveRate()));
            if (p.getRejectReason() != null) {
                System.out.println("         └ 거절 사유: " + p.getRejectReason());
            }
        }
        info("총 " + list.size() + "개");
    }

    // ------------------------------------------------------------------ 관리자: 프로젝트별 펀딩 현황

    public static void fundingOverview(List<ProjectOverview> list) {
        if (list.isEmpty()) {
            info("승인된 프로젝트가 없습니다.");
            return;
        }
        System.out.println("   " + pad("번호", 5) + pad("프로젝트명", 26) + pad("메이커", 9) + pad("상태", 11)
                + pad("총 펀딩 금액", 15) + pad("목표 금액", 14) + pad("달성률", 10) + pad("서포터", 8) + "등록일");
        System.out.println("   " + "-".repeat(118));
        for (ProjectOverview p : list) {
            System.out.println("   " + pad(String.valueOf(p.getProjectId()), 5) + pad(p.getProjectName(), 26)
                    + pad(p.getMakerName(), 9) + pad(ProjectStatus.labelOf(p.getProjectStatus()), 11)
                    + pad(won(p.getTotalAmount()), 15) + pad(won(p.getTargetAmount()), 14)
                    + pad(String.format("%.1f%%", p.getAchieveRate()), 10)
                    + pad(p.getSupporterCount() + "명", 8) + ResultView.dateTime(p.getCreatedAt()));
        }
        info("총 " + list.size() + "개");
    }

    // ------------------------------------------------------------------ 공통: 프로젝트 상세

    public static void detail(ProjectDetail d) {
        ProjectOverview p = d.getProject();
        System.out.println();
        System.out.printf("   [프로젝트 %d] %s   (%s · %s)%n", p.getProjectId(), p.getProjectName(),
                p.getCategoryName(), stateText(p));
        System.out.printf("     메이커 %s | 펀딩 기간 %s ~ %s | 목표 %s%n",
                p.getMakerName(), p.getStartDate(), p.getEndDate(), won(p.getTargetAmount()));
        System.out.printf("     모인 금액 %s (달성률 %.1f%%) | 후원 %d명 | 좋아요 %d%s%n",
                won(p.getTotalAmount()), p.getAchieveRate(), p.getSupporterCount(), p.getLikeCount(),
                d.isLikedByMe() ? "  (♥ 내가 좋아요 누름)" : "");
        if (p.getRejectReason() != null) {
            System.out.println("     거절 사유: " + p.getRejectReason());
        }
        System.out.println("     설명: " + (p.getProjectDescription() == null ? "-" : p.getProjectDescription()));

        System.out.println("     ── 리워드 ──");
        for (Reward r : d.getRewards()) {
            String stock = r.getRewardAmount() == null
                    ? "수량 무제한 (신청 " + r.getAppliedCount() + "개)"
                    : "잔여 " + r.getRemaining() + "개 / 총 " + r.getRewardAmount() + "개";
            String image = r.getRewardImageType() == null ? "이미지 없음"
                    : "이미지 " + (r.getRewardImageType().endsWith("png") ? "PNG" : "JPEG")
                    + String.format(" %,dKB", Math.max(1, r.getImageSize() / 1024));
            System.out.printf("     - [리워드 %d] %s  %s  | %s | 제공 예정 %s | %s%s%n",
                    r.getRewardNo(), r.getRewardName(), won(r.getRewardPrice()), stock,
                    r.getRewardDeliveryDate() == null ? "미정" : r.getRewardDeliveryDate().toLocalDate(),
                    image, Integer.valueOf(r.getRewardNo()).equals(d.getMyRewardNo())
                            ? "   ← 내가 신청한 리워드 (" + d.getMyQuantity() + "개, " + won((long) r.getRewardPrice() * d.getMyQuantity()) + ")" : "");
            if (r.getRewardDescription() != null) {
                System.out.println("         " + r.getRewardDescription());
            }
        }

        System.out.println("     ── 리뷰 (최신순) ──");
        reviews(d.getReviews());
    }

    private static String stateText(ProjectOverview p) {
        if (!ApprovalStatus.APPROVED.matches(p.getApprovalStatus())) {
            return ApprovalStatus.labelOf(p.getApprovalStatus());
        }
        return p.getSupporterState() + " / " + ProjectStatus.labelOf(p.getProjectStatus());
    }

    // ------------------------------------------------------------------ 리뷰 목록

    public static void reviews(List<ReviewView> list) {
        if (list.isEmpty()) {
            System.out.println("       (리뷰 없음)");
            return;
        }
        for (ReviewView v : list) {
            System.out.printf("       %s %d점  %s  [%s]  %s%n", v.getStars(), v.getRating(), v.getUserName(),
                    v.getRewardName(), ResultView.dateTime(v.getReviewAt()));
            System.out.println("         " + (v.getReviewContent() == null ? "(내용 없음)" : v.getReviewContent()));
        }
    }

    // ------------------------------------------------------------------ 서포터: 후원 내역

    public static void myFundings(List<MyFunding> list) {
        if (list.isEmpty()) {
            info("후원 내역이 없습니다.");
            return;
        }
        System.out.println("   " + pad("번호", 5) + pad("프로젝트명", 26) + pad("신청한 리워드 (수량)", 30) + pad("후원 금액", 13)
                + pad("신청일", 18) + pad("펀딩 상태", 11) + "리뷰");
        System.out.println("   " + "-".repeat(111));
        for (MyFunding f : list) {
            String state = f.getSupporterState()
                    + ("펀딩종료".equals(f.getSupporterState()) ? "(" + ProjectStatus.labelOf(f.getProjectStatus()) + ")" : "");
            System.out.println("   " + pad(String.valueOf(f.getProjectId()), 5) + pad(f.getProjectName(), 26)
                    + pad(f.getRewardNo() + ". " + f.getRewardName() + " x" + f.getQuantity(), 30)
                    + pad(won(f.getFundingAmount()), 13)
                    + pad(ResultView.dateTime(f.getFundedDate()), 18) + pad(state, 11)
                    + (f.isReviewed() ? "작성함" : "미작성"));
        }
        info("총 " + list.size() + "건");
    }
}
