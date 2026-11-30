package crowdfunding.protocol;

/**
 * DATA 를 필드 순서대로 나누다가 길이가 모자라거나 남을 때 (발표본: 실패 0x02 형식 오류)
 *
 * [담당] 공통 (네트워크)
 */
public class ProtocolFormatException extends Exception {

    private static final long serialVersionUID = 1L;

    public ProtocolFormatException(String message) {
        super(message);
    }
}
