package crowdfunding.client;

import crowdfunding.model.domain.Category;
import crowdfunding.model.domain.Supporter;
import crowdfunding.model.domain.User;
import crowdfunding.model.dto.LikeResult;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.model.dto.MyInfoForm;
import crowdfunding.model.dto.ProjectSearchCondition;
import crowdfunding.model.dto.ReviewView;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;
import crowdfunding.view.ResultView;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 서포터 메뉴
 *
 *   1 프로젝트 보기 (기본 · 최신순)           [검사 11]
 *   2 프로젝트 필터링 · 정렬                  [검사 12·13] 카테고리, 진행/마감, 이름 → 모집금액순 · 마감임박순 · 좋아요순
 *   3 프로젝트 상세 보기                      [검사 14]
 *   4 리워드 신청                             [검사 14·19] 프로젝트당 리워드 1종류, 여러 개 신청 가능
 *   5 리워드 취소                             [검사 15]
 *   6 좋아요 (누를 때마다 좋아요 ↔ 취소)      [검사 16] 따로 고르지 않고 누를 때마다 바뀜
 *   7 (MyPage) 후원 내역                      [검사 17]
 *   8 리뷰와 별점 등록                        [검사 18]
 *   9 (MyPage) 내 정보 보기 · 수정            [검사 10]
 *   10 리워드 이미지 저장
 *
 * [담당] 클라이언트 (서포터)
 */
public class SupporterMenu extends RoleMenu {

    private static final String[] SORTS = {
            ProjectSearchCondition.SORT_LATEST, ProjectSearchCondition.SORT_AMOUNT,
            ProjectSearchCondition.SORT_DEADLINE, ProjectSearchCondition.SORT_LIKES};

    public SupporterMenu(ServerConnection conn, ConsoleInput in, String userName) {
        super(conn, in, userName);
    }

    @Override
    protected String title() {
        return "서포터 메뉴";
    }

    @Override
    protected String[] items() {
        return new String[]{
                "프로젝트 보기 (전체 · 최신순)",
                "프로젝트 필터링 · 정렬 (카테고리 / 진행·마감 / 이름 → 모집금액순 · 마감임박순 · 좋아요순)",
                "프로젝트 상세 보기 (리워드 · 잔여 수량 · 리뷰)",
                "리워드 신청 (후원 · 여러 개 신청 가능)",
                "리워드 취소 (후원 취소)",
                "좋아요 (누를 때마다 좋아요 ↔ 취소)",
                "(MyPage) 후원 내역",
                "리뷰와 별점 등록",
                "(MyPage) 내 정보 보기 · 수정",
                "리워드 이미지 저장"};
    }

    @Override
    protected void select(int choice) throws IOException, ProtocolFormatException {
        switch (choice) {
            case 1 -> search(new ProjectSearchCondition());
            case 2 -> filter();
            case 3 -> showDetail(in.integer("프로젝트 번호: "));
            case 4 -> applyReward();
            case 5 -> cancelFunding();
            case 6 -> toggleLike();
            case 7 -> myFundings();
            case 8 -> writeReview();
            case 9 -> myInfo();
            case 10 -> saveRewardImage();
            default -> { }
        }
    }

    // ------------------------------------------------------------------ 프로젝트 보기 · 필터링 · 정렬

    private void search(ProjectSearchCondition condition) throws IOException, ProtocolFormatException {
        PacketWriter w = new PacketWriter();
        Payloads.writeSearchCondition(w, condition);
        PacketReader r = call(Protocol.REQ_SEARCH, w);
        if (r != null) {
            ClientView.info("조건: " + condition.describe());
            ResultView.projects(Payloads.readSummaries(r));
        }
    }

    /** 필터링(카테고리 · 진행/마감 · 이름)을 만족하는 프로젝트에서 정렬 */
    private void filter() throws IOException, ProtocolFormatException {
        StringBuilder cat = new StringBuilder("0 전체");
        for (Category c : categories()) {
            cat.append("  ").append(c.getCategoryId()).append(' ').append(c.getCategoryName());
        }
        ProjectSearchCondition c = new ProjectSearchCondition();
        int categoryId = in.integerOr("카테고리 [" + cat + "] (엔터 = 0): ", 0);
        c.setCategoryId(categoryId == 0 ? null : categoryId);

        int status = in.integerOr("진행 상태 [0 전체  1 펀딩중  2 펀딩종료] (엔터 = 0): ", 0);
        c.setStatus(status == 1 ? ProjectSearchCondition.STATUS_IN_PROGRESS
                : status == 2 ? ProjectSearchCondition.STATUS_CLOSED : null);

        String keyword = in.line("프로젝트명 검색어 (엔터 = 없음): ");
        c.setKeyword(keyword.isEmpty() ? null : keyword);

        int sort = in.integerOr("정렬 [0 최신순  1 모집금액순  2 마감임박순  3 좋아요순] (엔터 = 0): ", 0);
        if (sort < 0 || sort >= SORTS.length) {
            ClientView.fail("정렬은 0 ~ 3 중에서 골라 주세요.");
            return;
        }
        c.setSort(SORTS[sort]);
        search(c);
    }

    // ------------------------------------------------------------------ 리워드 신청 · 취소

    private void applyReward() throws IOException, ProtocolFormatException {
        int projectId = in.integer("후원할 프로젝트 번호: ");
        if (showDetail(projectId) == null) {   // 리워드와 잔여 수량을 먼저 보여 준다
            return;
        }
        int rewardNo = in.integer("신청할 리워드 번호 (위 목록의 [리워드 N]): ");
        int quantity = in.integerOr("신청 수량 (엔터 = 1개): ", 1);
        PacketReader r = call(Protocol.REQ_APPLY_REWARD,
                new PacketWriter().writeInt(projectId).writeInt(rewardNo).writeInt(quantity));
        if (r != null) {
            int no = r.readInt();
            String name = r.readString();
            int price = r.readInt();
            int count = r.readInt();
            long amount = r.readLong();
            int remaining = r.readInt();
            ClientView.ok(String.format("리워드 %d [%s] %d개 신청 완료 - 후원 금액 %s (%s x %d개)%s", no, name, count,
                    ResultView.won(amount), ResultView.won(price), count,
                    remaining < 0 ? "" : " (남은 수량 " + remaining + "개)"));
        }
    }

    private void cancelFunding() throws IOException, ProtocolFormatException {
        int projectId = in.integer("후원을 취소할 프로젝트 번호: ");
        PacketReader r = call(Protocol.REQ_CANCEL_FUNDING, intData(projectId));
        if (r != null) {
            int id = r.readInt();
            int quantity = r.readInt();
            ClientView.ok("프로젝트 " + id + "번 후원(리워드 신청)을 취소했습니다. 리워드 수량이 " + quantity + "개 다시 늘어납니다.");
        }
    }

    // ------------------------------------------------------------------ 좋아요 (토글)

    /**
     * [검사 16] 좋아요 / 취소를 따로 고르게 하지 않는다 (누를 때마다 바뀜, 추가 입력 없음).
     * 대신 누르기 전에 지금 상태와 이번에 일어날 일을 한 줄로 알려 준다.
     */
    private void toggleLike() throws IOException, ProtocolFormatException {
        int projectId = in.integer("프로젝트 번호: ");

        // 지금 상태: 상세 정보를 화면에 출력하지 않고 '내가 좋아요를 눌렀는지'만 본다.
        // 못 받아 오면 (비공개 · 없는 프로젝트 등) 안내 없이 그대로 요청 → 서버의 실패 사유가 출력된다.
        // 펀딩이 끝난 프로젝트는 새로 누를 수 없으므로 (취소는 가능) '누릅니다' 안내 없이 서버의 실패 사유만 보여 준다
        Message detail = conn.request(Message.request(Protocol.REQ_PROJECT_DETAIL, intData(projectId)));
        if (detail.isSuccess()) {
            ProjectDetail d = Payloads.readDetail(detail.reader());
            if (d.isLikedByMe()) {
                ClientView.info("현재: ♥ 좋아요 누름 → 좋아요를 취소합니다");
            } else if (!"펀딩종료".equals(d.getProject().getSupporterState())) {
                ClientView.info("현재: 좋아요 안 누름 → 좋아요를 누릅니다");
            }
        }

        PacketReader r = call(Protocol.REQ_TOGGLE_LIKE, intData(projectId));
        if (r != null) {
            LikeResult result = Payloads.readLikeResult(r);
            ClientView.ok(result.liked()
                    ? "♥ 좋아요를 눌렀습니다. (프로젝트 " + projectId + "번 좋아요 " + result.likeCount()
                            + "개) - 한 번 더 누르면 취소됩니다"
                    : "좋아요를 취소했습니다. (프로젝트 " + projectId + "번 좋아요 " + result.likeCount()
                            + "개) - 다시 누르면 좋아요가 됩니다");
        }
    }

    // ------------------------------------------------------------------ MyPage

    private void myFundings() throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_MY_FUNDINGS, null);
        if (r != null) {
            ClientView.myFundings(Payloads.readMyFundings(r));
        }
    }

    private void myInfo() throws IOException, ProtocolFormatException {
        PacketReader r = call(Protocol.REQ_MY_INFO, null);
        if (r == null) {
            return;
        }
        printMyInfo(Payloads.readMyInfo(r));
        if (!in.yes("개인정보를 수정하시겠습니까?")) {
            return;
        }
        ClientView.info("바꾸지 않을 항목은 엔터만 누르세요.");
        MyInfoForm form = new MyInfoForm();
        form.setUserName(blankToNull(in.line("이름 (2~10자): ")));
        form.setPhoneNumber(blankToNull(in.line("연락처 (010-0000-0000): ")));
        form.setDeliveryAddress(blankToNull(in.line("배송지: ")));
        String birth = in.line("생년월일 (yyyy-MM-dd): ");
        if (!birth.isEmpty()) {
            try {
                form.setBirthDate(LocalDate.parse(birth));
            } catch (DateTimeParseException e) {
                ClientView.fail("생년월일 형식이 올바르지 않습니다. (yyyy-MM-dd)");
                return;
            }
        }
        String newPw = in.line("새 비밀번호 (8~16자): ");
        if (!newPw.isEmpty()) {
            form.setNewPassword(newPw);
            form.setCurrentPassword(in.line("현재 비밀번호: "));
        }

        PacketWriter w = new PacketWriter();
        Payloads.writeMyInfoForm(w, form);
        PacketReader result = call(Protocol.REQ_UPDATE_MY_INFO, w);
        if (result != null) {
            ClientView.ok("개인정보를 수정했습니다.");
            printMyInfo(Payloads.readMyInfo(result));
        }
    }

    private void printMyInfo(Object[] info) {
        User u = (User) info[0];
        Supporter s = (Supporter) info[1];
        ClientView.info("아이디   : " + u.getLoginId());
        ClientView.info("이름     : " + u.getUserName());
        ClientView.info("연락처   : " + u.getPhoneNumber());
        ClientView.info("배송지   : " + s.getDeliveryAddress());
        ClientView.info("생년월일 : " + (s.getBirthDate() == null ? "-" : s.getBirthDate()));
    }

    // ------------------------------------------------------------------ 리뷰

    private void writeReview() throws IOException, ProtocolFormatException {
        int projectId = in.integer("리뷰를 작성할 프로젝트 번호: ");
        int rating = in.integer("별점 (1~5): ");
        String content = in.line("리뷰 내용: ");
        PacketWriter w = new PacketWriter().writeInt(projectId).writeInt(rating).writeString(content);
        PacketReader r = call(Protocol.REQ_WRITE_REVIEW, w);
        if (r != null) {
            List<ReviewView> list = Payloads.readReviews(r);
            ClientView.ok("리뷰를 등록했습니다.");
            ResultView.review(list.get(0));
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
