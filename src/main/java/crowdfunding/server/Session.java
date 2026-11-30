package crowdfunding.server;

import crowdfunding.model.domain.User;
import crowdfunding.model.enums.Role;

/**
 * 연결 하나(= 스레드 하나)의 로그인 정보.
 *
 * 토큰 없이 사용자를 구분하는 방법 (발표본 예상 질문)
 *   Concurrent 서버라 클라이언트마다 연결과 스레드가 하나씩 있다.
 *   로그인에 성공하면 그 스레드의 Session 에 user_id · role 을 저장하고,
 *   같은 연결로 온 요청은 이 정보로 권한을 확인한다.
 *   연결이 끊기면 스레드와 함께 Session 도 사라지므로 다시 로그인해야 한다.
 *
 * [담당] 서버
 */
public class Session {

    private User user;

    public void login(User user) {
        this.user = user;
    }

    public void logout() {
        this.user = null;
    }

    public boolean isLoggedIn() {
        return user != null;
    }

    public boolean hasRole(Role role) {
        return user != null && role.matches(user.getRole());
    }

    public int userId() {
        return user.getUserId();
    }

    /** 로그 출력용: "maker01(메이커)" 또는 "(로그인 전)" */
    public String describe() {
        return user == null ? "(로그인 전)" : user.getLoginId() + "(" + Role.labelOf(user.getRole()) + ")";
    }
}
