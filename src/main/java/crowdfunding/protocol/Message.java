package crowdfunding.protocol;

/**
 * 메시지 한 개 = 헤더(TYPE, CODE, LENGTH) + DATA
 * LENGTH 는 data.length 로 계산되므로 따로 갖고 있지 않는다.
 *
 * [담당] 공통 (네트워크)
 */
public record Message(byte type, byte code, byte[] data) {

    private static final byte[] EMPTY = new byte[0];

    public Message {
        data = data == null ? EMPTY : data;
    }

    /** DATA 없이 헤더만 있는 메시지 (LENGTH = 0) */
    public static Message headerOnly(byte type, byte code) {
        return new Message(type, code, EMPTY);
    }

    public static Message request(byte code, PacketWriter data) {
        return new Message(Protocol.TYPE_REQUEST, code, data == null ? EMPTY : data.toByteArray());
    }

    public static Message success(PacketWriter data) {
        return new Message(Protocol.TYPE_RESULT, Protocol.RESULT_SUCCESS, data == null ? EMPTY : data.toByteArray());
    }

    /** 결과-실패 : DATA = 사유 코드 1바이트 (발표본 ④) */
    public static Message fail(byte reasonCode) {
        return new Message(Protocol.TYPE_RESULT, Protocol.RESULT_FAIL, new byte[]{reasonCode});
    }

    /** 결과-실패(업무 규칙 위반) : DATA = 사유 코드 0x04 + 메시지 문자열 */
    public static Message businessFail(String message) {
        PacketWriter w = new PacketWriter();
        w.writeByte(Protocol.FAIL_BUSINESS);
        w.writeString(message);
        return new Message(Protocol.TYPE_RESULT, Protocol.RESULT_FAIL, w.toByteArray());
    }

    public int length() {
        return data.length;
    }

    public boolean is(byte type, byte code) {
        return this.type == type && this.code == code;
    }

    public boolean isSuccess() {
        return is(Protocol.TYPE_RESULT, Protocol.RESULT_SUCCESS);
    }

    public boolean isFail() {
        return is(Protocol.TYPE_RESULT, Protocol.RESULT_FAIL);
    }

    public PacketReader reader() {
        return new PacketReader(data);
    }

    /** 결과-실패 메시지를 한글 문장으로 바꾼다 (클라이언트 출력용) */
    public String failText() {
        if (data.length == 0) {
            return "실패 (사유 코드 없음)";
        }
        byte reason = data[0];
        if (reason == Protocol.FAIL_BUSINESS && data.length > 1) {
            try {
                PacketReader r = reader();
                r.readByte();
                return r.readString();
            } catch (ProtocolFormatException e) {
                return Protocol.failMessage(reason);
            }
        }
        return String.format("%s (사유 코드 0x%02X)", Protocol.failMessage(reason), reason);
    }

    public byte failReason() {
        return data.length == 0 ? 0 : data[0];
    }

    @Override
    public String toString() {
        return String.format("[TYPE 0x%02X | CODE 0x%02X | LENGTH %d]", type, code, data.length);
    }
}
