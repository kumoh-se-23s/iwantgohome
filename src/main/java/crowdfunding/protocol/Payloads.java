package crowdfunding.protocol;

import crowdfunding.model.domain.Category;
import crowdfunding.model.domain.Reward;
import crowdfunding.model.domain.Supporter;
import crowdfunding.model.domain.User;
import crowdfunding.model.dto.FunderInfo;
import crowdfunding.model.dto.FundingStatus;
import crowdfunding.model.dto.LikeResult;
import crowdfunding.model.dto.MyFunding;
import crowdfunding.model.dto.MyInfoForm;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.model.dto.ProjectOverview;
import crowdfunding.model.dto.ProjectSearchCondition;
import crowdfunding.model.dto.ProjectSummary;
import crowdfunding.model.dto.RewardStatus;
import crowdfunding.model.dto.ReviewView;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 결과-성공(TYPE 0x03 · CODE 0x01) DATA 와 요청 DATA 의 구성을 한곳에 모아 둔 클래스.
 * write* (서버/클라이언트가 보낼 때) 와 read* (받을 때) 가 항상 짝을 이루고, 필드 순서가 같아야 한다.
 *
 * 공통 약속
 *   - 목록       : 개수(int) + 항목 반복
 *   - 문자열     : 길이(2바이트) + UTF-8, null 은 빈 문자열
 *   - 날짜       : 문자열 yyyy-MM-dd / 날짜시간: yyyy-MM-ddTHH:mm:ss (없으면 빈 문자열)
 *   - 수량       : 0 = 무제한(NULL)
 *
 * [담당] 공통 (네트워크)
 */
public final class Payloads {

    private Payloads() {
    }

    // =====================================================================
    // 로그인 결과 : user_id, 아이디, 역할, 이름
    // =====================================================================
    public static void writeLoginUser(PacketWriter w, User u) {
        w.writeInt(u.getUserId());
        w.writeString(u.getLoginId());
        w.writeString(u.getRole());
        w.writeString(u.getUserName());
    }

    public static User readLoginUser(PacketReader r) throws ProtocolFormatException {
        User u = new User();
        u.setUserId(r.readInt());
        u.setLoginId(r.readString());
        u.setRole(r.readString());
        u.setUserName(r.readString());
        return u;
    }

    // =====================================================================
    // 카테고리 목록
    // =====================================================================
    public static void writeCategories(PacketWriter w, List<Category> list) {
        w.writeInt(list.size());
        for (Category c : list) {
            w.writeInt(c.getCategoryId());
            w.writeString(c.getCategoryName());
        }
    }

    public static List<Category> readCategories(PacketReader r) throws ProtocolFormatException {
        int n = r.readInt();
        List<Category> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Category c = new Category();
            c.setCategoryId(r.readInt());
            c.setCategoryName(r.readString());
            list.add(c);
        }
        return list;
    }

    // =====================================================================
    // 프로젝트 현황 (메이커 내 프로젝트 · 관리자 목록 · 상세 윗부분)
    // =====================================================================
    public static void writeOverview(PacketWriter w, ProjectOverview p) {
        w.writeInt(p.getProjectId());
        w.writeString(p.getProjectName());
        w.writeString(p.getProjectDescription());
        w.writeInt(p.getCategoryId());
        w.writeString(p.getCategoryName());
        w.writeInt(p.getMakerId());
        w.writeString(p.getMakerName());
        w.writeString(p.getMakerPhone());
        w.writeString(p.getApprovalStatus());
        w.writeString(p.getRejectReason());
        w.writeString(p.getProjectStatus());
        w.writeString(p.getSupporterState());
        w.writeDate(p.getStartDate());
        w.writeDate(p.getEndDate());
        w.writeInt(p.getTargetAmount());
        w.writeLong(p.getTotalAmount());
        w.writeInt(p.getSupporterCount());
        w.writeInt(p.getLikeCount());
        w.writeDateTime(p.getCreatedAt());
    }

    public static ProjectOverview readOverview(PacketReader r) throws ProtocolFormatException {
        ProjectOverview p = new ProjectOverview();
        p.setProjectId(r.readInt());
        p.setProjectName(r.readString());
        p.setProjectDescription(r.readString());
        p.setCategoryId(r.readInt());
        p.setCategoryName(r.readString());
        p.setMakerId(r.readInt());
        p.setMakerName(r.readString());
        p.setMakerPhone(r.readString());
        p.setApprovalStatus(r.readString());
        p.setRejectReason(emptyToNull(r.readString()));
        p.setProjectStatus(emptyToNull(r.readString()));
        p.setSupporterState(r.readString());
        p.setStartDate(readDate(r));
        p.setEndDate(readDate(r));
        p.setTargetAmount(r.readInt());
        p.setTotalAmount(r.readLong());
        p.setSupporterCount(r.readInt());
        p.setLikeCount(r.readInt());
        p.setCreatedAt(r.readDateTime());
        return p;
    }

    public static void writeOverviews(PacketWriter w, List<ProjectOverview> list) {
        w.writeInt(list.size());
        for (ProjectOverview p : list) {
            writeOverview(w, p);
        }
    }

    public static List<ProjectOverview> readOverviews(PacketReader r) throws ProtocolFormatException {
        int n = r.readInt();
        List<ProjectOverview> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            list.add(readOverview(r));
        }
        return list;
    }

    // =====================================================================
    // 서포터 프로젝트 목록 (검색 결과)
    // =====================================================================
    public static void writeSummaries(PacketWriter w, List<ProjectSummary> list) {
        w.writeInt(list.size());
        for (ProjectSummary p : list) {
            w.writeInt(p.getProjectId());
            w.writeString(p.getProjectName());
            w.writeString(p.getCategoryName());
            w.writeString(p.getMakerName());
            w.writeString(p.getProjectStatus());
            w.writeString(p.getSupporterState());
            w.writeDate(p.getStartDate());
            w.writeDate(p.getEndDate());
            w.writeInt(p.getTargetAmount());
            w.writeLong(p.getTotalAmount());
            w.writeInt(p.getSupporterCount());
            w.writeInt(p.getLikeCount());
        }
    }

    public static List<ProjectSummary> readSummaries(PacketReader r) throws ProtocolFormatException {
        int n = r.readInt();
        List<ProjectSummary> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ProjectSummary p = new ProjectSummary();
            p.setProjectId(r.readInt());
            p.setProjectName(r.readString());
            p.setCategoryName(r.readString());
            p.setMakerName(r.readString());
            p.setProjectStatus(r.readString());
            p.setSupporterState(r.readString());
            p.setStartDate(readDate(r));
            p.setEndDate(readDate(r));
            p.setTargetAmount(r.readInt());
            p.setTotalAmount(r.readLong());
            p.setSupporterCount(r.readInt());
            p.setLikeCount(r.readInt());
            list.add(p);
        }
        return list;
    }

    /** 검색 요청 DATA : 검색어 · 카테고리(0 = 전체) · 진행 상태("" = 전체) · 정렬 */
    public static void writeSearchCondition(PacketWriter w, ProjectSearchCondition c) {
        w.writeString(c.getKeyword());
        w.writeInt(c.getCategoryId() == null ? 0 : c.getCategoryId());
        w.writeString(c.getStatus());
        w.writeString(c.getSort());
    }

    public static ProjectSearchCondition readSearchCondition(PacketReader r) throws ProtocolFormatException {
        ProjectSearchCondition c = new ProjectSearchCondition();
        c.setKeyword(emptyToNull(r.readString()));
        int categoryId = r.readInt();
        c.setCategoryId(categoryId == 0 ? null : categoryId);
        c.setStatus(emptyToNull(r.readString()));
        String sort = emptyToNull(r.readString());
        c.setSort(sort == null ? ProjectSearchCondition.SORT_LATEST : sort);
        return c;
    }

    // =====================================================================
    // 프로젝트 상세 : 현황 + 리워드 목록 + 리뷰 목록 + 좋아요 여부 + 내가 신청한 리워드
    // =====================================================================
    public static void writeDetail(PacketWriter w, ProjectDetail d) {
        writeOverview(w, d.getProject());
        w.writeInt(d.getRewards().size());
        Integer myRewardNo = null;
        for (Reward rw : d.getRewards()) {
            w.writeInt(rw.getRewardNo());   // 화면 번호 (프로젝트 안의 순번). DB 의 reward_id 는 보내지 않는다
            w.writeString(rw.getRewardName());
            w.writeString(rw.getRewardDescription());
            w.writeInt(rw.getRewardPrice());
            w.writeNullableInt(rw.getRewardAmount());
            w.writeInt(rw.getAppliedCount());
            w.writeDate(rw.getRewardDeliveryDate() == null ? null : rw.getRewardDeliveryDate().toLocalDate());
            w.writeString(rw.getRewardImageType());
            w.writeInt(rw.getImageSize());
            if (Integer.valueOf(rw.getRewardId()).equals(d.getMyRewardId())) {
                myRewardNo = rw.getRewardNo();
            }
        }
        writeReviews(w, d.getReviews());
        w.writeBoolean(d.isLikedByMe());
        w.writeNullableInt(myRewardNo);
        w.writeInt(d.getMyQuantity());
    }

    public static ProjectDetail readDetail(PacketReader r) throws ProtocolFormatException {
        ProjectDetail d = new ProjectDetail();
        d.setProject(readOverview(r));
        int n = r.readInt();
        for (int i = 0; i < n; i++) {
            Reward rw = new Reward();
            rw.setRewardNo(r.readInt());
            rw.setRewardName(r.readString());
            rw.setRewardDescription(emptyToNull(r.readString()));
            rw.setRewardPrice(r.readInt());
            rw.setRewardAmount(r.readNullableInt());
            rw.setAppliedCount(r.readInt());
            LocalDate delivery = readDate(r);
            rw.setRewardDeliveryDate(delivery == null ? null : delivery.atStartOfDay());
            rw.setRewardImageType(emptyToNull(r.readString()));
            rw.setImageSize(r.readInt());
            rw.setProjectId(d.getProject().getProjectId());
            d.getRewards().add(rw);
        }
        d.setReviews(readReviews(r));
        d.setLikedByMe(r.readBoolean());
        d.setMyRewardNo(r.readNullableInt());
        d.setMyQuantity(r.readInt());
        return d;
    }

    // =====================================================================
    // 리뷰 목록
    // =====================================================================
    public static void writeReviews(PacketWriter w, List<ReviewView> list) {
        w.writeInt(list.size());
        for (ReviewView v : list) {
            w.writeInt(v.getReviewId());
            w.writeString(v.getProjectName());
            w.writeString(v.getRewardName());
            w.writeString(v.getUserName());
            w.writeByte(v.getRating());
            w.writeString(v.getReviewContent());
            w.writeDateTime(v.getReviewAt());
        }
    }

    public static List<ReviewView> readReviews(PacketReader r) throws ProtocolFormatException {
        int n = r.readInt();
        List<ReviewView> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ReviewView v = new ReviewView();
            v.setReviewId(r.readInt());
            v.setProjectName(r.readString());
            v.setRewardName(r.readString());
            v.setUserName(r.readString());
            v.setRating(r.readByte());
            v.setReviewContent(emptyToNull(r.readString()));
            v.setReviewAt(r.readDateTime());
            list.add(v);
        }
        return list;
    }

    // =====================================================================
    // 펀딩 현황 (프로젝트 → 리워드 → 서포터 3단)
    // =====================================================================
    public static void writeFundingStatuses(PacketWriter w, List<FundingStatus> list) {
        w.writeInt(list.size());
        for (FundingStatus fs : list) {
            w.writeInt(fs.getProjectId());
            w.writeString(fs.getProjectName());
            w.writeString(fs.getProjectStatus());
            w.writeDate(fs.getStartDate());
            w.writeDate(fs.getEndDate());
            w.writeInt(fs.getTargetAmount());
            w.writeInt(fs.getRewards().size());
            for (RewardStatus rs : fs.getRewards()) {
                w.writeInt(rs.getRewardNo());   // 화면 번호 (프로젝트 안의 순번)
                w.writeString(rs.getRewardName());
                w.writeInt(rs.getRewardPrice());
                w.writeNullableInt(rs.getRewardAmount());
                w.writeInt(rs.getAppliedCount());
                w.writeInt(rs.getFunders().size());
                for (FunderInfo f : rs.getFunders()) {
                    w.writeInt(f.getUserId());
                    w.writeString(f.getUserName());
                    w.writeString(f.getPhoneNumber());
                    w.writeString(f.getDeliveryAddress());
                    w.writeInt(f.getQuantity());
                    w.writeDateTime(f.getFundedDate());
                }
            }
        }
    }

    public static List<FundingStatus> readFundingStatuses(PacketReader r) throws ProtocolFormatException {
        int n = r.readInt();
        List<FundingStatus> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            FundingStatus fs = new FundingStatus();
            fs.setProjectId(r.readInt());
            fs.setProjectName(r.readString());
            fs.setProjectStatus(emptyToNull(r.readString()));
            fs.setStartDate(readDate(r));
            fs.setEndDate(readDate(r));
            fs.setTargetAmount(r.readInt());
            int rewardCount = r.readInt();
            for (int j = 0; j < rewardCount; j++) {
                RewardStatus rs = new RewardStatus();
                rs.setRewardNo(r.readInt());
                rs.setRewardName(r.readString());
                rs.setRewardPrice(r.readInt());
                rs.setRewardAmount(r.readNullableInt());
                rs.setAppliedCount(r.readInt());
                int funderCount = r.readInt();
                for (int k = 0; k < funderCount; k++) {
                    FunderInfo f = new FunderInfo();
                    f.setUserId(r.readInt());
                    f.setUserName(r.readString());
                    f.setPhoneNumber(r.readString());
                    f.setDeliveryAddress(r.readString());
                    f.setQuantity(r.readInt());
                    f.setFundedDate(r.readDateTime());
                    rs.getFunders().add(f);
                }
                fs.getRewards().add(rs);
            }
            list.add(fs);
        }
        return list;
    }

    // =====================================================================
    // 서포터 후원 내역
    // =====================================================================
    public static void writeMyFundings(PacketWriter w, List<MyFunding> list) {
        w.writeInt(list.size());
        for (MyFunding f : list) {
            w.writeInt(f.getProjectId());
            w.writeString(f.getProjectName());
            w.writeInt(f.getRewardNo());
            w.writeString(f.getRewardName());
            w.writeInt(f.getRewardPrice());
            w.writeInt(f.getQuantity());
            w.writeLong(f.getFundingAmount());
            w.writeDateTime(f.getFundedDate());
            w.writeString(f.getProjectStatus());
            w.writeString(f.getSupporterState());
            w.writeBoolean(f.isReviewed());
        }
    }

    public static List<MyFunding> readMyFundings(PacketReader r) throws ProtocolFormatException {
        int n = r.readInt();
        List<MyFunding> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            MyFunding f = new MyFunding();
            f.setProjectId(r.readInt());
            f.setProjectName(r.readString());
            f.setRewardNo(r.readInt());
            f.setRewardName(r.readString());
            f.setRewardPrice(r.readInt());
            f.setQuantity(r.readInt());
            f.setFundingAmount(r.readLong());
            f.setFundedDate(r.readDateTime());
            f.setProjectStatus(r.readString());
            f.setSupporterState(r.readString());
            f.setReviewed(r.readBoolean());
            list.add(f);
        }
        return list;
    }

    // =====================================================================
    // 내 정보 (MyPage) : user + supporter
    // =====================================================================
    public static void writeMyInfo(PacketWriter w, User u, Supporter s) {
        w.writeInt(u.getUserId());
        w.writeString(u.getLoginId());
        w.writeString(u.getUserName());
        w.writeString(u.getPhoneNumber());
        w.writeString(s == null ? "" : s.getDeliveryAddress());
        w.writeDate(s == null ? null : s.getBirthDate());
    }

    /** [0] User, [1] Supporter */
    public static Object[] readMyInfo(PacketReader r) throws ProtocolFormatException {
        User u = new User();
        u.setUserId(r.readInt());
        u.setLoginId(r.readString());
        u.setUserName(r.readString());
        u.setPhoneNumber(r.readString());
        Supporter s = new Supporter();
        s.setUserId(u.getUserId());
        s.setDeliveryAddress(r.readString());
        s.setBirthDate(readDate(r));
        return new Object[]{u, s};
    }

    /** 내 정보 수정 요청 DATA : 이름 · 연락처 · 현재 비밀번호 · 새 비밀번호 · 배송지 · 생년월일 ("" = 바꾸지 않음) */
    public static void writeMyInfoForm(PacketWriter w, MyInfoForm f) {
        w.writeString(f.getUserName());
        w.writeString(f.getPhoneNumber());
        w.writeString(f.getCurrentPassword());
        w.writeString(f.getNewPassword());
        w.writeString(f.getDeliveryAddress());
        w.writeDate(f.getBirthDate());
    }

    public static MyInfoForm readMyInfoForm(PacketReader r) throws ProtocolFormatException {
        MyInfoForm f = new MyInfoForm();
        f.setUserName(emptyToNull(r.readString()));
        f.setPhoneNumber(emptyToNull(r.readString()));
        f.setCurrentPassword(emptyToNull(r.readString()));
        f.setNewPassword(emptyToNull(r.readString()));
        f.setDeliveryAddress(emptyToNull(r.readString()));
        f.setBirthDate(readDate(r));
        return f;
    }

    // =====================================================================
    // 좋아요 결과
    // =====================================================================
    public static void writeLikeResult(PacketWriter w, LikeResult result) {
        w.writeBoolean(result.liked());
        w.writeInt(result.likeCount());
    }

    public static LikeResult readLikeResult(PacketReader r) throws ProtocolFormatException {
        return new LikeResult(r.readBoolean(), r.readInt());
    }

    // =====================================================================
    // 도우미
    // =====================================================================
    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /** 날짜 문자열을 읽는다. 형식이 틀리면 형식 오류 */
    private static LocalDate readDate(PacketReader r) throws ProtocolFormatException {
        try {
            return r.readDate();
        } catch (DateTimeParseException e) {
            throw new ProtocolFormatException("날짜 형식이 올바르지 않습니다: " + e.getParsedString());
        }
    }
}
