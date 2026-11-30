package crowdfunding.config;

import org.apache.ibatis.jdbc.ScriptRunner;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;

/**
 * 시연용 사전 데이터 입력 (서버를 --init 으로 시작할 때 실행)
 *
 * - 데이터 내용은 src/main/resources/sql/seed.sql 에 있다 (계정 · 프로젝트 8개 · 리워드 · 후원 · 좋아요 · 리뷰).
 * - seed.sql 은 맨 앞에서 모든 테이블을 비우므로, 리허설을 몇 번 해도 --init 한 번이면 처음 상태로 돌아온다.
 * - 날짜는 실행한 날(한국 날짜) 기준으로 계산된다 → 언제 실행해도 '펀딩중 / 마감·성공 / 마감·실패' 가 생긴다.
 * - ScriptRunner 는 MyBatis 에 들어 있는 SQL 파일 실행기, 커넥션은 DBCP 커넥션 풀에서 빌린다.
 *
 * [담당] 공통 기반
 */
public final class DataInitializer {

    private static final String SEED_SQL = "sql/seed.sql";

    private DataInitializer() {
    }

    public static void initDB() {
        LocalDate today = AppConfig.today();

        InputStream in = DataInitializer.class.getClassLoader().getResourceAsStream(SEED_SQL);
        if (in == null) {
            throw new IllegalStateException("src/main/resources/" + SEED_SQL + " 파일이 없습니다.");
        }

        try (Connection conn = PooledDataSource.getDataSource().getConnection();
             Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {

            // seed.sql 의 날짜 기준(@today)을 자바의 '오늘'(한국 시간)과 맞춘다
            try (PreparedStatement ps = conn.prepareStatement("SET @today = ?")) {
                ps.setString(1, today.toString());
                ps.execute();
            }

            ScriptRunner runner = new ScriptRunner(conn);
            runner.setStopOnError(true);   // 한 문장이라도 실패하면 즉시 멈춘다
            runner.setRemoveCRs(true);     // 윈도우 줄바꿈(\r\n) 정리
            runner.setLogWriter(null);     // 실행한 SQL 을 전부 출력하지 않음
            runner.runScript(reader);      // 스크립트 마지막에 commit 된다

            System.out.println("   [성공] 사전 데이터 입력 완료 (기준일 " + today + ")");
        } catch (IOException | SQLException e) {
            throw new RuntimeException("사전 데이터 입력 실패: " + e.getMessage(), e);
        }
    }
}
