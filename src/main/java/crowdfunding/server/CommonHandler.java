package crowdfunding.server;

import crowdfunding.model.domain.Reward;
import crowdfunding.model.domain.User;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;
import crowdfunding.protocol.ProtocolFormatException;

/**
 * 공통 요청: 로그인 · 로그아웃 · 카테고리 · 프로젝트 상세 · 리워드 이미지
 *
 * [담당] 서버 (공통)
 */
public class CommonHandler {

    private final Services services;

    public CommonHandler(Services services) {
        this.services = services;
    }

    /** [검사 20] 로그인. DATA: 아이디(str), 비밀번호(str) → 성공 DATA: user_id, 아이디, 역할, 이름 */
    public Message login(Session session, PacketReader r) throws ProtocolFormatException {
        String loginId = r.readString();
        String password = r.readString();
        r.expectEnd();

        User user = services.auth().login(loginId, password);
        if (user == null) {
            ServerLog.info("로그인 실패: " + loginId);
            return Message.fail(Protocol.FAIL_LOGIN);
        }
        session.login(user);
        ServerLog.info("로그인 성공: " + session.describe());
        PacketWriter w = new PacketWriter();
        Payloads.writeLoginUser(w, user);
        return Message.success(w);
    }

    public Message logout(Session session) {
        ServerLog.info("로그아웃: " + session.describe());
        session.logout();
        return Message.success(null);
    }

    public Message categories() {
        PacketWriter w = new PacketWriter();
        Payloads.writeCategories(w, services.projectQuery().findCategories());
        return Message.success(w);
    }

    /** 프로젝트 상세 (리워드 · 잔여 수량 · 리뷰). DATA: 프로젝트 번호 */
    public Message projectDetail(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        r.expectEnd();
        ProjectDetail detail = services.projectQuery().findDetail(session.userId(), projectId);
        PacketWriter w = new PacketWriter();
        Payloads.writeDetail(w, detail);
        return Message.success(w);
    }

    /**
     * 리워드 이미지 받기. DATA: 프로젝트 번호, 리워드 번호(프로젝트 안의 순번 1, 2, ...)
     * → 성공 DATA: 리워드 이름, 이미지 형식, 이미지(길이 + 바이트)
     */
    public Message rewardImage(Session session, PacketReader r) throws ProtocolFormatException {
        int projectId = r.readInt();
        int rewardNo = r.readInt();
        r.expectEnd();
        Reward reward = services.projectQuery().findRewardImage(session.userId(), projectId, rewardNo);
        PacketWriter w = new PacketWriter();
        w.writeString(reward.getRewardName());
        w.writeString(reward.getRewardImageType());
        w.writeBytes(reward.getRewardImage());
        return Message.success(w);
    }
}
