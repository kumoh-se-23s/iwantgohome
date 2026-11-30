package crowdfunding.server;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * 서버 콘솔 로그. 시연 때 어떤 클라이언트가 어떤 메시지를 보냈는지 서버 화면에서 확인할 수 있다.
 *
 * [담당] 서버
 */
public final class ServerLog {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private ServerLog() {
    }

    public static synchronized void info(String message) {
        System.out.printf("[%s][%s] %s%n", LocalTime.now().format(TIME), Thread.currentThread().getName(), message);
    }

    public static synchronized void error(String message, Throwable e) {
        System.out.printf("[%s][%s] [오류] %s%n", LocalTime.now().format(TIME), Thread.currentThread().getName(), message);
        if (e != null) {
            e.printStackTrace(System.out);
        }
    }
}
