package crowdfunding.model.service;

import crowdfunding.config.AppConfig;
import crowdfunding.exception.BusinessException;
import crowdfunding.model.dao.SupporterMapper;
import crowdfunding.model.dao.UserMapper;
import crowdfunding.model.domain.Supporter;
import crowdfunding.model.domain.User;
import crowdfunding.model.dao.FundingMapper;
import crowdfunding.model.dto.MyFunding;
import crowdfunding.model.dto.MyInfoForm;
import crowdfunding.model.enums.Role;
import lombok.RequiredArgsConstructor;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * MyPage 개인정보 수정
 *
 *   [검사 10] updateMyInfo : 이름 · 연락처 · 비밀번호(user) + 배송지 · 생년월일(supporter)
 *            → 두 테이블을 한 트랜잭션으로 수정 (하나만 바뀌고 하나는 실패하는 일이 없도록)
 *
 * 입력 규칙은 DB CHECK 제약과 같게 맞췄다.
 *   이름 2~10자, 연락처 010-0000-0000, 비밀번호 8~16자
 *
 * [담당] D
 */
@RequiredArgsConstructor
public class MyPageService {

    private final SqlSessionFactory sqlSessionFactory;   // ServerMain(Services) 에서 생성자로 넣어 준다
    private final ProjectCloseService closeService;

    private static final Pattern PHONE = Pattern.compile("^010-\\d{4}-\\d{4}$");

    /** [검사 10] 개인정보 수정. form 에서 null 인 항목은 바꾸지 않는다. */
    public void updateMyInfo(int userId, MyInfoForm form) {
        if (form == null) {
            throw new BusinessException("수정할 내용이 없습니다.");
        }
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            try {
                UserMapper userMapper = session.getMapper(UserMapper.class);
                SupporterMapper supporterMapper = session.getMapper(SupporterMapper.class);

                User user = ServiceGuard.requireUser(session, userId, Role.SUPPORTER);
                Supporter supporter = supporterMapper.findByUserId(userId);
                if (supporter == null) {
                    throw new BusinessException("서포터 프로필이 없는 사용자입니다. (user_id=" + userId + ")");
                }

                // 틀린 항목이 있어도 바로 멈추지 않고 모두 검사한 뒤, 틀린 항목을 한 번에 알려 준다
                // (입력 순서와 같은 순서: 이름 → 연락처 → 배송지 → 생년월일 → 비밀번호)
                List<String> errors = new ArrayList<>();

                // 1) user 테이블: 이름 · 연락처
                if (form.getUserName() != null) {
                    String name = form.getUserName().trim();
                    if (name.length() < 2 || name.length() > 10) {
                        errors.add("이름은 2~10자로 입력해 주세요.");
                    } else {
                        user.setUserName(name);
                    }
                }
                if (form.getPhoneNumber() != null) {
                    String phone = form.getPhoneNumber().trim();
                    if (!PHONE.matcher(phone).matches()) {
                        errors.add("연락처는 010-0000-0000 형식으로 입력해 주세요.");
                    } else {
                        user.setPhoneNumber(phone);
                    }
                }

                // 2) supporter 테이블: 배송지 · 생년월일
                if (form.getDeliveryAddress() != null) {
                    String address = form.getDeliveryAddress().trim();
                    if (address.isEmpty() || address.length() > 255) {
                        errors.add("배송지는 1~255자로 입력해 주세요.");
                    } else {
                        supporter.setDeliveryAddress(address);
                    }
                }
                if (form.getBirthDate() != null) {
                    if (form.getBirthDate().isAfter(AppConfig.today())) {
                        errors.add("생년월일이 오늘 이후일 수 없습니다.");
                    } else {
                        supporter.setBirthDate(form.getBirthDate());
                    }
                }

                // 3) user 테이블: 비밀번호 (바꿀 때는 현재 비밀번호를 한 번 더 확인한다)
                if (form.getNewPassword() != null) {
                    String pw = form.getNewPassword();
                    if (pw.length() < 8 || pw.length() > 16) {
                        errors.add("새 비밀번호는 8~16자로 입력해 주세요.");
                    }
                    if (!user.getPw().equals(form.getCurrentPassword())) {
                        errors.add("현재 비밀번호가 일치하지 않습니다.");
                    }
                    user.setPw(pw);   // 위에서 하나라도 틀렸으면 아래에서 저장하지 않고 실패한다
                }

                if (errors.size() == 1) {
                    throw new BusinessException(errors.get(0));   // 하나만 틀리면 예전과 같은 문구
                }
                if (!errors.isEmpty()) {
                    throw new BusinessException("입력을 확인해 주세요. (" + errors.size() + "개 항목)\n      - "
                            + String.join("\n      - ", errors));
                }

                userMapper.updateProfile(user);
                supporterMapper.update(supporter);
                session.commit();   // 두 테이블이 함께 반영된다
            } catch (RuntimeException e) {
                session.rollback();
                throw e;
            }
        }
    }

    // ---------------------------------------------------------------- 조회

    /** [검사 17] (MyPage) 후원 내역: 프로젝트명, 리워드, 후원 금액, 신청일, 펀딩 상태, 리뷰 작성 여부 */
    public List<MyFunding> findMyFundings(int userId) {
        closeService.closeExpiredProjects();
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            ServiceGuard.requireUser(session, userId, Role.SUPPORTER);
            return session.getMapper(FundingMapper.class).findMyFundings(userId, AppConfig.today());
        }
    }

    public User findUser(int userId) {
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            return session.getMapper(UserMapper.class).findById(userId);
        }
    }

    public Supporter findSupporter(int userId) {
        try (SqlSession session = sqlSessionFactory.openSession(false)) {
            return session.getMapper(SupporterMapper.class).findByUserId(userId);
        }
    }
}
