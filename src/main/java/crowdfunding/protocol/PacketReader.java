package crowdfunding.protocol;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

/**
 * DATA 를 필드 순서대로 나누는 도우미 (PacketWriter 와 짝).
 * 남은 바이트보다 많이 읽으려 하면 ProtocolFormatException (발표본: 모자라면 실패 0x02).
 * 다 읽은 뒤 expectEnd() 로 남는 바이트가 없는지 확인한다 (남으면 실패 0x02).
 *
 * [담당] 공통 (네트워크)
 */
public class PacketReader {

    private final ByteBuffer buffer;

    public PacketReader(byte[] data) {
        this.buffer = ByteBuffer.wrap(data);   // 기본이 빅 엔디안 → DataOutputStream 과 같다
    }

    private void need(int size, String field) throws ProtocolFormatException {
        if (size < 0 || buffer.remaining() < size) {
            throw new ProtocolFormatException(field + " 을(를) 읽을 데이터가 모자랍니다. (필요 " + size
                    + "바이트, 남은 " + buffer.remaining() + "바이트)");
        }
    }

    public byte readByte() throws ProtocolFormatException {
        need(1, "1바이트 값");
        return buffer.get();
    }

    public boolean readBoolean() throws ProtocolFormatException {
        return readByte() != 0;
    }

    public int readInt() throws ProtocolFormatException {
        need(4, "정수");
        return buffer.getInt();
    }

    public long readLong() throws ProtocolFormatException {
        need(8, "정수(8바이트)");
        return buffer.getLong();
    }

    public String readString() throws ProtocolFormatException {
        need(2, "문자열 길이");
        int length = Short.toUnsignedInt(buffer.getShort());
        need(length, "문자열");
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    public byte[] readBytes() throws ProtocolFormatException {
        need(4, "바이트 길이");
        int length = buffer.getInt();
        need(length, "바이트 배열");
        byte[] bytes = new byte[length];
        buffer.get(bytes);
        return bytes;
    }

    /** 빈 문자열이면 null. 형식이 틀리면 null 대신 예외 */
    public LocalDate readDate() throws ProtocolFormatException, DateTimeParseException {
        String s = readString();
        return s.isBlank() ? null : LocalDate.parse(s.trim());
    }

    public LocalDateTime readDateTime() throws ProtocolFormatException {
        String s = readString();
        return s.isBlank() ? null : LocalDateTime.parse(s.trim());
    }

    /** 0 이면 null (수량 무제한 등) */
    public Integer readNullableInt() throws ProtocolFormatException {
        int v = readInt();
        return v == 0 ? null : v;
    }

    public int remaining() {
        return buffer.remaining();
    }

    /** DATA 를 끝까지 다 읽었는지 확인. 남으면 형식 오류 */
    public void expectEnd() throws ProtocolFormatException {
        if (buffer.hasRemaining()) {
            throw new ProtocolFormatException("DATA 에 읽지 않은 " + buffer.remaining() + "바이트가 남았습니다.");
        }
    }
}
