package crowdfunding.protocol;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DATA 를 만드는 도우미. 필드를 순서대로 이어 붙인다 (빅 엔디안, DataOutputStream 방식).
 *
 *   writeByte   : 1바이트
 *   writeInt    : 4바이트
 *   writeLong   : 8바이트
 *   writeString : 길이(2바이트) + UTF-8 바이트   ← "길이가 바뀌는 값은 앞에 자기 길이를 붙인다"
 *   writeBytes  : 길이(4바이트) + 바이트 (이미지)
 *   writeDate   : 문자열 "yyyy-MM-dd" (null 이면 빈 문자열)
 *
 * [담당] 공통 (네트워크)
 */
public class PacketWriter {

    private final ByteArrayOutputStream buffer = new ByteArrayOutputStream();
    private final DataOutputStream out = new DataOutputStream(buffer);

    public PacketWriter writeByte(int value) {
        try {
            out.writeByte(value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }

    public PacketWriter writeBoolean(boolean value) {
        return writeByte(value ? 1 : 0);
    }

    public PacketWriter writeInt(int value) {
        try {
            out.writeInt(value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }

    public PacketWriter writeLong(long value) {
        try {
            out.writeLong(value);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }

    /** 문자열: 길이(2바이트, 최대 65535) + UTF-8. null 은 빈 문자열로 보낸다 */
    public PacketWriter writeString(String value) {
        byte[] bytes = value == null ? new byte[0] : value.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 0xFFFF) {
            throw new IllegalArgumentException("문자열이 너무 깁니다. (최대 65535바이트)");
        }
        try {
            out.writeShort(bytes.length);
            out.write(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }

    /** 바이트 배열(이미지): 길이(4바이트) + 바이트. null 은 길이 0 */
    public PacketWriter writeBytes(byte[] value) {
        byte[] bytes = value == null ? new byte[0] : value;
        try {
            out.writeInt(bytes.length);
            out.write(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return this;
    }

    public PacketWriter writeDate(LocalDate date) {
        return writeString(date == null ? "" : date.toString());
    }

    public PacketWriter writeDateTime(LocalDateTime dateTime) {
        return writeString(dateTime == null ? "" : dateTime.withNano(0).toString());
    }

    /** null 가능한 정수: 0 = 없음(무제한) 으로 약속한 곳에서 쓴다 */
    public PacketWriter writeNullableInt(Integer value) {
        return writeInt(value == null ? 0 : value);
    }

    public byte[] toByteArray() {
        return buffer.toByteArray();
    }

    public int size() {
        return buffer.size();
    }
}
