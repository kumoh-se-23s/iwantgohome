package crowdfunding.client;

import crowdfunding.model.domain.Reward;
import crowdfunding.model.dto.ProjectDetail;
import crowdfunding.protocol.Message;
import crowdfunding.protocol.PacketReader;
import crowdfunding.protocol.PacketWriter;
import crowdfunding.protocol.Payloads;
import crowdfunding.protocol.Protocol;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * [검사 19] 제공 가능 수량 동시성 제어 시연 도구 (네트워크로 실제 동시에 신청)
 *
 * 서포터 여러 명이 각자 서버에 접속 · 로그인해 둔 뒤, 신호에 맞춰 "같은 리워드"를 동시에 1개씩 신청한다.
 * 남은 수량보다 신청자가 많아도, 남은 수량만큼만 성공하고 나머지는 실패해야 한다 (과제 4.1 ~ 4.3).
 *
 *   실행 인자 : [서버 주소] [포트] [프로젝트 번호] [리워드 번호(프로젝트 안의 순번)] [서포터 아이디 ...]
 *   기본값    : localhost 9000 5 1 sup01 sup02 sup03 sup04 sup05 sup06 sup07  (비밀번호 pass1234)
 *               → initDB 직후 5번 프로젝트의 리워드 1 은 한정 2개, 신청 0개 → 7명 중 정확히 2명 성공
 *   예) .\gradlew.bat runConcurrency --args="localhost 9000 1 1 sup04 sup07 sup08"  (1번 프로젝트 리워드 1, 잔여 1개)
 *
 * 출력: 서버가 처리한 순서 (성공 = 남은 수량이 많은 쪽이 먼저 처리됨, 실패는 그 뒤).
 *       "남은 수량"은 서버가 그 신청을 처리한 직후(같은 트랜잭션 안)의 값이다.
 *
 * 서버가 막는 방법: FundingService.applyReward
 *   SELECT ... FOR UPDATE 로 리워드 행 잠금 → 잔여 확인 → 조건부 UPDATE → 후원 기록 INSERT → COMMIT
 *   (같은 리워드 신청은 잠금 순서대로 한 명씩 처리되고, 앞사람이 가져간 뒤의 수량을 본다)
 *
 * [담당] 클라이언트 (동시성 시연)
 */
public class ConcurrencyDemo {

    private static final String PASSWORD = "pass1234";

    public static void main(String[] args) throws Exception {
        String host = args.length > 0 ? args[0] : "localhost";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : Protocol.DEFAULT_PORT;
        int projectId = args.length > 2 ? Integer.parseInt(args[2]) : 5;
        int rewardNo = args.length > 3 ? Integer.parseInt(args[3]) : 1;
        List<String> accounts = args.length > 4
                ? Arrays.asList(args).subList(4, args.length)
                : List.of("sup01", "sup02", "sup03", "sup04", "sup05", "sup06", "sup07");

        System.out.println("==============================================================");
        System.out.printf(" 동시성 시연: 서포터 %d명이 프로젝트 %d번의 리워드 %d번을 동시에 1개씩 신청%n",
                accounts.size(), projectId, rewardNo);
        System.out.println("==============================================================");
        printRemaining(host, port, accounts, projectId, rewardNo, "신청 전");

        CountDownLatch ready = new CountDownLatch(accounts.size());
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger order = new AtomicInteger();
        AtomicInteger success = new AtomicInteger();
        AtomicInteger attempted = new AtomicInteger();
        List<Outcome> outcomes = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        List<Thread> threads = new ArrayList<>();

        for (String account : accounts) {
            Thread t = new Thread(() -> {
                try (ServerConnection conn = new ServerConnection(host, port)) {
                    // 1) 각자 접속 · 로그인 (클라이언트마다 서버 스레드가 하나씩 생긴다)
                    Message login = conn.request(Message.request(Protocol.REQ_LOGIN,
                            new PacketWriter().writeString(account).writeString(PASSWORD)));
                    ready.countDown();
                    if (!login.isSuccess()) {
                        record(errors, account + " : 로그인 실패 - " + login.failText());
                        return;
                    }
                    // 2) 모두 준비될 때까지 기다렸다가 동시에 출발
                    start.await();
                    attempted.incrementAndGet();
                    Message result = conn.request(Message.request(Protocol.REQ_APPLY_REWARD,
                            new PacketWriter().writeInt(projectId).writeInt(rewardNo).writeInt(1)));
                    boolean ok = result.isSuccess();
                    int remaining = -1;
                    String text;
                    if (ok) {
                        success.incrementAndGet();
                        PacketReader r = result.reader();
                        r.readInt();      // 리워드 번호
                        r.readString();   // 리워드 이름
                        r.readInt();      // 가격
                        r.readInt();      // 신청 수량
                        r.readLong();     // 후원 금액
                        remaining = r.readInt();
                        text = String.format("%-6s : [성공] 남은 수량 %s", account,
                                remaining < 0 ? "무제한" : remaining + "개");
                    } else {
                        text = String.format("%-6s : [실패] %s", account, result.failText());
                    }
                    record(outcomes, new Outcome(ok, remaining, order.incrementAndGet(), text));
                } catch (Exception e) {
                    ready.countDown();
                    record(errors, account + " : 오류 - " + e.getMessage());
                }
            }, account);
            threads.add(t);
            t.start();
        }

        ready.await();
        System.out.println("   모든 서포터 접속 · 로그인 완료 → 동시에 신청 시작!");
        start.countDown();
        for (Thread t : threads) {
            t.join();
        }

        System.out.println();
        // 출력 순서 = 서버가 처리한 순서: 성공은 남은 수량이 많은(먼저 처리된) 순, 실패는 그 뒤에 응답이 온 순서
        //   (응답이 도착하는 순서는 스레드 스케줄에 따라 commit 순서와 조금 달라질 수 있어서 그대로 찍으면 섞여 보인다)
        outcomes.sort(Comparator.comparing((Outcome o) -> !o.ok())
                .thenComparing(o -> o.ok() ? -o.remaining() : 0)
                .thenComparingInt(Outcome::arrival));
        for (int i = 0; i < outcomes.size(); i++) {
            System.out.println("   " + (i + 1) + ". " + outcomes.get(i).text());
        }
        errors.forEach(line -> System.out.println("   " + line));
        System.out.println();
        System.out.printf("   결과: 동시에 신청한 %d명 중 %d명 성공, %d명 실패%n", attempted.get(), success.get(),
                attempted.get() - success.get());
        printRemaining(host, port, accounts, projectId, rewardNo, "신청 후");
    }

    /** 신청 결과 하나: 성공 여부, 남은 수량(성공일 때), 응답 도착 순서, 출력할 문장 */
    private record Outcome(boolean ok, int remaining, int arrival, String text) {
    }

    private static synchronized <T> void record(List<T> list, T item) {
        list.add(item);
    }

    /** 프로젝트 상세로 리워드의 제공 수량 · 신청 수량 · 잔여 수량을 출력 (로그인되는 계정 하나로 확인) */
    private static void printRemaining(String host, int port, List<String> accounts, int projectId, int rewardNo,
                                       String label) throws Exception {
        try (ServerConnection conn = new ServerConnection(host, port)) {
            boolean loggedIn = false;
            for (String account : accounts) {
                Message login = conn.request(Message.request(Protocol.REQ_LOGIN,
                        new PacketWriter().writeString(account).writeString(PASSWORD)));
                if (login.isSuccess()) {
                    loggedIn = true;
                    break;
                }
            }
            if (!loggedIn) {
                System.out.println("   (" + label + " 수량 확인 실패: 로그인되는 계정이 없습니다)");
                return;
            }
            Message res = conn.request(Message.request(Protocol.REQ_PROJECT_DETAIL, new PacketWriter().writeInt(projectId)));
            if (!res.isSuccess()) {
                System.out.println("   (" + label + " 수량 확인 실패: " + res.failText() + ")");
                return;
            }
            ProjectDetail detail = Payloads.readDetail(res.reader());
            for (Reward r : detail.getRewards()) {
                if (r.getRewardNo() == rewardNo) {
                    System.out.printf("   [%s] 리워드 %d [%s] 제공 수량 %s / 신청 %d개 → 잔여 %s%n", label, rewardNo,
                            r.getRewardName(), r.getRewardAmount() == null ? "무제한" : r.getRewardAmount() + "개",
                            r.getAppliedCount(), r.getRewardAmount() == null ? "무제한" : r.getRemaining() + "개");
                    return;
                }
            }
            System.out.println("   (" + label + ") 프로젝트 " + projectId + "번에 리워드 " + rewardNo + "번이 없습니다.");
        }
    }
}
