package crowdfunding.config;

import org.apache.ibatis.jdbc.ScriptRunner;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;

/**
 * 시연용 사전 데이터 입력 (서버를 --init 으로 시작할 때 실행)
 *
 * - 데이터 내용은 src/main/resources/sql/seed.sql 에 있다 (계정 · 프로젝트 30개 · 리워드 · 후원 · 좋아요 · 리뷰).
 *   1 ~ 8번은 시연용, 9 ~ 30번은 여러 상태 · 경계값을 확인하기 위한 테스트용 추가 데이터.
 * - seed.sql 은 맨 앞에서 모든 테이블을 비우므로, 리허설을 몇 번 해도 --init 한 번이면 처음 상태로 돌아온다.
 * - 날짜는 실행한 날(한국 날짜) 기준으로 계산된다 → 언제 실행해도 '펀딩중 / 마감·성공 / 마감·실패' 가 생긴다.
 * - ScriptRunner 는 MyBatis 에 들어 있는 SQL 파일 실행기, 커넥션은 DBCP 커넥션 풀에서 빌린다.
 * - SQL 파일로는 이미지(바이트)를 넣을 수 없어서, seed.sql 실행 뒤 리워드마다 대표 이미지를
 *   src/main/resources/seed-images/reward_NN.png (NN = reward_id) 에서 읽어 넣는다.
 *   파일이 없는 리워드는 이미지 없이 둔다 (테스트용으로 일부러 빼 둔 27 · 35 · 51번).
 * - 예전에 만든 DB 에 funding.quantity(신청 수량) 컬럼이 없으면 먼저 추가한다 (crowdfunding.sql 을 다시 실행하지 않아도 됨).
 *
 * [담당] 공통 기반
 */
public final class DataInitializer {

    private static final String SEED_SQL = "sql/seed.sql";
    private static final String SEED_IMAGE = "seed-images/reward_%02d.png";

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

            ensureSchema(conn);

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

            int images = insertSeedImages(conn);

            System.out.println("   [성공] 사전 데이터 입력 완료 (기준일 " + today + ", 리워드 이미지 " + images + "개)");
        } catch (IOException | SQLException e) {
            throw new RuntimeException("사전 데이터 입력 실패: " + e.getMessage(), e);
        }
    }

    /** 예전 스키마로 만든 DB 에 funding.quantity 컬럼(신청 수량)이 없으면 추가한다 */
    private static void ensureSchema(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS"
                + " WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'funding' AND COLUMN_NAME = 'quantity'";
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            if (rs.getInt(1) > 0) {
                return;
            }
        }
        try (Statement st = conn.createStatement()) {
            st.execute("ALTER TABLE funding"
                    + " ADD COLUMN quantity INT NOT NULL DEFAULT 1 COMMENT '신청 수량',"
                    + " ADD CONSTRAINT ck_funding_quantity CHECK (quantity >= 1)");
        }
        if (!conn.getAutoCommit()) {
            conn.commit();
        }
        System.out.println("   [안내] funding 테이블에 신청 수량(quantity) 컬럼을 추가했습니다.");
    }

    /** 리워드마다 seed-images/reward_NN.png 가 있으면 대표 이미지(PNG)로 넣는다. 넣은 개수를 반환 */
    private static int insertSeedImages(Connection conn) throws IOException, SQLException {
        boolean autoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        int count = 0;
        try (Statement st = conn.createStatement();
             ResultSet ids = st.executeQuery("SELECT reward_id FROM reward ORDER BY reward_id");
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE reward SET reward_image = ?, reward_image_type = 'image/png' WHERE reward_id = ?")) {
            while (ids.next()) {
                int id = ids.getInt(1);
                String path = String.format(SEED_IMAGE, id);
                try (InputStream img = DataInitializer.class.getClassLoader().getResourceAsStream(path)) {
                    if (img == null) {
                        continue;   // 이미지 없는 리워드 (일부러 빼 둔 테스트 케이스)
                    }
                    ps.setBytes(1, img.readAllBytes());
                    ps.setInt(2, id);
                    count += ps.executeUpdate();
                }
            }
            conn.commit();
        } catch (IOException | SQLException | RuntimeException e) {
            conn.rollback();
            throw e;
        } finally {
            conn.setAutoCommit(autoCommit);
        }
        return count;
    }
}
