package crowdfunding.client;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * 콘솔 입력 도우미. 한 줄에 값 하나씩 읽는다.
 * → 검사 때 미리 준비한 입력을 여러 줄 한꺼번에 복사 · 붙여넣기 해도 순서대로 들어간다.
 *
 * [담당] 클라이언트
 */
public class ConsoleInput {

    /** 입력이 끝남 (Ctrl+Z / Ctrl+D) */
    public static class EndOfInputException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    /** 한 줄 최대 길이 (UTF-8 바이트) = 프로토콜 문자열 최대 길이 */
    public static final int MAX_LINE_BYTES = 0xFFFF;

    private final BufferedReader reader;

    public ConsoleInput() {
        // 윈도우 cmd 는 MS949, IntelliJ 콘솔은 UTF-8 → 콘솔이 쓰는 문자셋으로 읽는다
        Console console = System.console();
        Charset charset = console != null ? console.charset() : Charset.defaultCharset();
        reader = new BufferedReader(new InputStreamReader(System.in, charset));
    }

    /**
     * 한 줄 (앞뒤 공백 제거).
     * 프로토콜의 문자열 한 칸은 최대 65535바이트(길이 2바이트)라서, 그보다 긴 줄은 보내지 않고 다시 입력받는다.
     * (예전에는 PacketWriter 에서 예외가 나 클라이언트가 그냥 꺼졌다)
     */
    public String line(String prompt) {
        while (true) {
            System.out.print(prompt);
            System.out.flush();
            try {
                String s = reader.readLine();
                if (s == null) {
                    throw new EndOfInputException();
                }
                String text = s.strip();
                int bytes = text.getBytes(StandardCharsets.UTF_8).length;
                if (bytes <= MAX_LINE_BYTES) {
                    return text;
                }
                System.out.printf("   입력이 너무 깁니다. (%,d바이트, 최대 %,d바이트) 다시 입력해 주세요.%n", bytes, MAX_LINE_BYTES);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    /**
     * 이미 들어와 있지만 아직 읽지 않은 입력(여러 줄 붙여넣기의 나머지)을 버린다.
     * 붙여넣은 블록의 처음 단계에서 실패했을 때 남은 줄이 메뉴 번호로 들어가는 것을 막는다
     * (예: 재신청 블록 중간의 0 이 로그아웃으로 처리되는 문제).
     * @return 버린 줄 수
     */
    public int discardPending() {
        int count = 0;
        try {
            Thread.sleep(300);   // 붙여넣은 나머지 줄이 마저 도착할 시간
            while (reader.ready()) {
                if (reader.readLine() == null) {
                    break;
                }
                count++;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (count > 0) {
            System.out.println("   (붙여넣은 나머지 입력 " + count + "줄은 무시했습니다)");
        }
        return count;
    }

    /** 정수. 숫자가 아니면 다시 입력 (값이 맞는지는 서버가 검사한다) */
    public int integer(String prompt) {
        while (true) {
            String s = line(prompt).replace(",", "");
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("   숫자를 입력해 주세요.");
            }
        }
    }

    /** 정수. 엔터만 치면 defaultValue */
    public int integerOr(String prompt, int defaultValue) {
        while (true) {
            String s = line(prompt).replace(",", "");
            if (s.isEmpty()) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("   숫자를 입력해 주세요.");
            }
        }
    }

    /** 예/아니오. y 계열 · n 계열이 아니면 (오타, 엔터만 등) 다시 묻는다 */
    public boolean yes(String prompt) {
        while (true) {
            String s = line(prompt + " (y/n): ");
            if (s.equalsIgnoreCase("y") || s.equalsIgnoreCase("yes") || s.equals("예") || s.equals("ㅛ")) {
                return true;
            }
            if (s.equalsIgnoreCase("n") || s.equalsIgnoreCase("no") || s.equals("아니오") || s.equals("아니요")
                    || s.equals("ㅜ")) {
                return false;
            }
            System.out.println("   y 또는 n 으로 입력해 주세요.");
        }
    }
}
