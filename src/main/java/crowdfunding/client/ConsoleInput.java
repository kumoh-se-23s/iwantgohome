package crowdfunding.client;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;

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

    private final BufferedReader reader;

    public ConsoleInput() {
        // 윈도우 cmd 는 MS949, IntelliJ 콘솔은 UTF-8 → 콘솔이 쓰는 문자셋으로 읽는다
        Console console = System.console();
        Charset charset = console != null ? console.charset() : Charset.defaultCharset();
        reader = new BufferedReader(new InputStreamReader(System.in, charset));
    }

    /** 한 줄 (앞뒤 공백 제거) */
    public String line(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        try {
            String s = reader.readLine();
            if (s == null) {
                throw new EndOfInputException();
            }
            return s.strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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

    public boolean yes(String prompt) {
        String s = line(prompt + " (y/n): ");
        return s.equalsIgnoreCase("y") || s.equalsIgnoreCase("yes") || s.equals("예") || s.equals("ㅛ");
    }
}
