package crowdfunding.protocol;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * 소켓 스트림에서 메시지 한 개를 읽고 쓴다.
 *
 * 메시지 끝을 아는 방법 (발표본 예상 질문): 헤더 6바이트를 먼저 읽고, LENGTH 만큼 더 읽는다.
 *
 * [담당] 공통 (네트워크)
 */
public final class MessageIO {

    private MessageIO() {
    }

    /** DATA 가 허용 최대치보다 커서 읽지 않고 버린 경우 */
    public static class TooLargeException extends IOException {
        private static final long serialVersionUID = 1L;
        private final byte type;
        private final byte code;

        public TooLargeException(byte type, byte code, int length) {
            super("DATA 길이 " + length + "바이트가 허용 최대치(" + Protocol.MAX_DATA_LENGTH + ")를 넘습니다.");
            this.type = type;
            this.code = code;
        }

        public byte type() {
            return type;
        }

        public byte code() {
            return code;
        }
    }

    /** 여러 스레드가 같은 연결에 쓰지 않도록 out 단위로 동기화한다 */
    public static void write(DataOutputStream out, Message message) throws IOException {
        synchronized (out) {
            out.writeByte(message.type());
            out.writeByte(message.code());
            out.writeInt(message.length());
            out.write(message.data());
            out.flush();
        }
    }

    /**
     * 헤더를 읽고 LENGTH 만큼 DATA 를 끝까지 읽는다.
     * LENGTH 가 허용 최대치를 넘으면 DATA 는 저장하지 않고 건너뛴 뒤 TooLargeException
     * (스트림의 다음 메시지 위치는 그대로 맞춰 둔다).
     */
    public static Message read(DataInputStream in) throws IOException {
        byte type = in.readByte();
        byte code = in.readByte();
        int length = in.readInt();
        if (length < 0) {
            throw new IOException("LENGTH 가 음수입니다: " + length);
        }
        if (length > Protocol.MAX_DATA_LENGTH) {
            in.skipNBytes(length);
            throw new TooLargeException(type, code, length);
        }
        byte[] data = new byte[length];
        in.readFully(data);
        return new Message(type, code, data);
    }
}
