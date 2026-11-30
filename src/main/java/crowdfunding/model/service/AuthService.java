package crowdfunding.model.service;

import crowdfunding.model.dao.UserMapper;
import crowdfunding.model.domain.User;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

/**
 * [검사 20] 로그인
 *
 * 계정은 사전 생성되어 있다 (메이커 · 서포터 · 관리자).
 * 로그인에 성공하면 서버의 "이 연결을 맡은 스레드"가 사용자 정보(user_id, role)를 저장하고,
 * 같은 연결로 들어오는 요청은 그 정보로 권한을 확인한다 (발표본: 메이커 검증).
 *
 * [담당] 최종 시스템
 */
@RequiredArgsConstructor
public class AuthService {

    private final SqlSessionFactory sqlSessionFactory;

    /** 아이디 · 비밀번호가 맞으면 사용자, 틀리면 null */
    public User login(String loginId, String password) {
        if (loginId == null || password == null || loginId.isBlank()) {
            return null;
        }
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            User user = session.getMapper(UserMapper.class).findByLoginId(loginId.trim());
            if (user == null || !user.getPw().equals(password)) {
                return null;
            }
            return user;
        }
    }
}
