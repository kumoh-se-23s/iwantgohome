package crowdfunding.server;

import crowdfunding.config.MyBatisConfig;
import crowdfunding.config.PooledDataSource;
import crowdfunding.dbtest.DataInitializer;
import crowdfunding.protocol.Protocol;
import org.apache.ibatis.session.SqlSessionFactory;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 크라우드펀딩 서버 실행 클래스
 *
 *   실행 인자 : [포트] [--init]
 *     포트    기본 9000
 *     --init  시작할 때 사전 데이터(seed.sql)를 다시 넣는다 (시연 전 초기화)
 *
 *   예) IntelliJ Program arguments 에 "--init" → 데이터 초기화 후 9000번 포트로 시작
 *       .\gradlew.bat runServer --args="--init"
 *
 * 구조
 *   사용자는 DB 에 직접 접근하지 않는다. TCP 로 서버에 요청하면 서버가 DB 를 조회/갱신한 뒤 결과를 돌려준다.
 *   클라이언트가 접속할 때마다 스레드를 하나 만들어 맡긴다 (Concurrent 서버)
 *   → 여러 메이커 · 서포터가 동시에 접속해도 각자 처리되고,
 *     같은 리워드를 동시에 신청하면 DB 트랜잭션(FOR UPDATE)이 순서를 정한다.
 *
 * [담당] 서버
 */
public class ServerMain {

    public static void main(String[] args) throws IOException {
        int port = Protocol.DEFAULT_PORT;
        boolean init = false;
        for (String arg : args) {
            if ("--init".equalsIgnoreCase(arg) || "initDB".equalsIgnoreCase(arg)) {
                init = true;
            } else {
                port = Integer.parseInt(arg);
            }
        }

        // ① 커넥션 풀(DBCP) → ② MyBatis → ③ Service (1차 검사와 같은 조립 방식)
        SqlSessionFactory factory = MyBatisConfig.createSqlSessionFactory(PooledDataSource.getDataSource());
        Services services = Services.create(factory);
        if (init) {
            DataInitializer.initDB();
        }

        AtomicInteger clientNo = new AtomicInteger();
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            System.out.println("==============================================================");
            System.out.println(" 크라우드펀딩 서버 시작 (포트 " + port + ")");
            System.out.println(" 클라이언트 접속 주소: " + String.join(", ", localAddresses()) + "  /  localhost");
            System.out.println(" 종료: Ctrl + C (IntelliJ 는 빨간 정지 버튼)");
            System.out.println("==============================================================");
            while (true) {
                Socket socket = serverSocket.accept();
                Thread worker = new Thread(new ClientHandler(socket, services), "client-" + clientNo.incrementAndGet());
                worker.setDaemon(true);
                worker.start();
            }
        }
    }

    /** 다른 노트북의 클라이언트가 입력할 이 컴퓨터의 IPv4 주소 */
    private static List<String> localAddresses() {
        List<String> list = new ArrayList<>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback() || ni.isVirtual()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(ni.getInetAddresses())) {
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        list.add(addr.getHostAddress());
                    }
                }
            }
        } catch (SocketException ignored) {
            // 주소를 못 구해도 서버는 동작한다
        }
        return list.isEmpty() ? List.of("(IP 확인: ipconfig)") : list;
    }
}
