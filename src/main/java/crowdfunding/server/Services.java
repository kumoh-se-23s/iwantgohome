package crowdfunding.server;

import crowdfunding.model.service.AdminService;
import crowdfunding.model.service.AuthService;
import crowdfunding.model.service.FundingService;
import crowdfunding.model.service.FundingStatusService;
import crowdfunding.model.service.LikeService;
import crowdfunding.model.service.MakerProjectService;
import crowdfunding.model.service.MyPageService;
import crowdfunding.model.service.ProjectCloseService;
import crowdfunding.model.service.ProjectQueryService;
import crowdfunding.model.service.ProjectSearchService;
import crowdfunding.model.service.ReviewService;
import org.apache.ibatis.session.SqlSessionFactory;

/**
 * 서버가 쓰는 Service 묶음. ServerMain 에서 한 번 만들어 모든 클라이언트 스레드가 같이 쓴다.
 * (Service 는 상태를 갖지 않고 요청마다 SqlSession 을 새로 열기 때문에 여러 스레드가 같이 써도 안전하다)
 *
 * [담당] 서버
 */
public record Services(
        AuthService auth,
        MakerProjectService makerProject,
        AdminService admin,
        FundingStatusService fundingStatus,
        ProjectSearchService projectSearch,
        ProjectQueryService projectQuery,
        MyPageService myPage,
        FundingService funding,
        ReviewService review,
        LikeService like) {

    /** 커넥션 풀 → MyBatis → Service 순서로 조립한다 */
    public static Services create(SqlSessionFactory factory) {
        ProjectCloseService close = new ProjectCloseService(factory);
        return new Services(
                new AuthService(factory),
                new MakerProjectService(factory),
                new AdminService(factory),
                new FundingStatusService(factory, close),
                new ProjectSearchService(factory, close),
                new ProjectQueryService(factory, close),
                new MyPageService(factory, close),
                new FundingService(factory),
                new ReviewService(factory, close),
                new LikeService(factory));
    }
}
