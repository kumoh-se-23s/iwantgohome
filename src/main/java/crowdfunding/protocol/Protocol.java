package crowdfunding.protocol;

import java.util.Map;

/**
 * 서버 ↔ 클라이언트 프로토콜 상수 (최종 발표본 "프로젝트 등록 신청 프로토콜 설계" 기준)
 *
 * <pre>
 *  ┌──────┬──────┬────────────┬──────────────────┐
 *  │ TYPE │ CODE │  LENGTH    │      DATA        │
 *  │ 1    │ 1    │  4 (int)   │  LENGTH 바이트    │
 *  └──────┴──────┴────────────┴──────────────────┘
 *    헤더 6바이트                 바디 (LENGTH 가 0 이면 없음)
 * </pre>
 *
 * TYPE  : 0x01 요청 · 0x02 응답 · 0x03 결과
 * CODE  : TYPE 에 따른 상세 코드 (TYPE 을 먼저 보고 해석)
 * DATA  : 메시지마다 다름. 길이가 바뀌는 값(문자열·이미지)은 앞에 자기 길이를 붙인다.
 *
 * 발표본에서 설계한 "프로젝트 등록 신청"(①~④)을 그대로 구현하고,
 * 나머지 기능(로그인, 승인, 후원 등)도 같은 헤더 형식 위에 CODE 만 늘려서 구현했다.
 *   - 요청 : TYPE 0x01 + 기능 CODE + 요청 DATA
 *   - 결과 : TYPE 0x03 + CODE 0x01(성공, DATA = 결과 값) / 0x02(실패, DATA = 사유 코드)
 *
 * [담당] 공통 (네트워크)
 */
public final class Protocol {

    private Protocol() {
    }

    /** 헤더 크기: TYPE(1) + CODE(1) + LENGTH(4) */
    public static final int HEADER_SIZE = 6;

    /** 서버 기본 포트 */
    public static final int DEFAULT_PORT = 9000;

    /**
     * 받을 수 있는 DATA 최대 길이.
     * 이미지 한 장 5MB × 리워드 여러 개를 고려해 30MB. 넘으면 읽지 않고 실패(0x23) - 발표본 이벤트 1단계
     */
    public static final int MAX_DATA_LENGTH = 30 * 1024 * 1024;

    /** 서버가 ② 프로젝트 정보 요청 후 ③ 정보 응답을 기다리는 시간 (발표본: 300초) */
    public static final int SERVER_INFO_WAIT_MILLIS = 300_000;

    /** 클라이언트가 요청 후 결과를 기다리는 시간 (발표본: 30초) */
    public static final int CLIENT_RESULT_WAIT_MILLIS = 30_000;

    // =====================================================================
    // TYPE
    // =====================================================================
    public static final byte TYPE_REQUEST = 0x01;   // 요청
    public static final byte TYPE_RESPONSE = 0x02;  // 응답
    public static final byte TYPE_RESULT = 0x03;    // 결과

    // =====================================================================
    // CODE - TYPE 0x01 요청
    // =====================================================================
    // ---- 발표본 설계 (프로젝트 등록 신청) ----
    /** ① 프로젝트 등록 요청 (C → S, DATA 없음) */
    public static final byte REQ_PROJECT_REGISTER = 0x01;
    /** ② 프로젝트 정보 요청 (S → C, DATA 없음) */
    public static final byte REQ_PROJECT_INFO = 0x02;
    /** ①' 거절된 프로젝트 수정·재신청 요청 (C → S, DATA: 프로젝트 번호) → 이후 ②③④ 는 등록과 같다 */
    public static final byte REQ_PROJECT_RESUBMIT = 0x03;

    // ---- 공통 ----
    public static final byte REQ_LOGIN = 0x10;            // DATA: 아이디, 비밀번호
    public static final byte REQ_LOGOUT = 0x11;
    public static final byte REQ_CATEGORIES = 0x12;
    public static final byte REQ_PROJECT_DETAIL = 0x13;   // DATA: 프로젝트 번호
    public static final byte REQ_REWARD_IMAGE = 0x14;     // DATA: 프로젝트 번호, 리워드 번호(프로젝트 안의 순번)

    // ---- 메이커 ----
    public static final byte REQ_MY_PROJECTS = 0x20;      // 내 프로젝트 (승인 상태 · 진행 상태)
    public static final byte REQ_MY_FUNDING_STATUS = 0x21;// DATA: 프로젝트 번호 (0 = 전체)
    public static final byte REQ_PROJECT_REVIEWS = 0x22;  // DATA: 프로젝트 번호

    // ---- 관리자 ----
    public static final byte REQ_WAITING_PROJECTS = 0x30; // 승인 대기 목록
    public static final byte REQ_APPROVE = 0x31;          // DATA: 프로젝트 번호
    public static final byte REQ_REJECT = 0x32;           // DATA: 프로젝트 번호, 사유
    public static final byte REQ_ALL_FUNDING = 0x33;      // DATA: 정렬 기준(1), 오름차순 여부(1)
    public static final byte REQ_ALL_PROJECTS = 0x34;     // 전체 프로젝트 등록 · 승인 현황
    public static final byte REQ_PROJECT_FUNDERS = 0x35;  // DATA: 프로젝트 번호 → 개설자 · 후원자 정보

    // ---- 서포터 ----
    public static final byte REQ_SEARCH = 0x40;           // DATA: 검색어, 카테고리, 진행 상태, 정렬
    public static final byte REQ_APPLY_REWARD = 0x41;     // DATA: 프로젝트 번호, 리워드 번호(프로젝트 안의 순번), 신청 수량
    public static final byte REQ_CANCEL_FUNDING = 0x42;   // DATA: 프로젝트 번호
    public static final byte REQ_TOGGLE_LIKE = 0x43;      // DATA: 프로젝트 번호
    public static final byte REQ_MY_FUNDINGS = 0x44;
    public static final byte REQ_WRITE_REVIEW = 0x45;     // DATA: 프로젝트 번호, 별점(int), 리뷰
    public static final byte REQ_MY_INFO = 0x46;
    public static final byte REQ_UPDATE_MY_INFO = 0x47;   // DATA: 수정할 항목들

    // =====================================================================
    // CODE - TYPE 0x02 응답
    // =====================================================================
    /** ③ 프로젝트 정보 응답 (C → S, DATA: 프로젝트 + 리워드) */
    public static final byte RES_PROJECT_INFO = 0x02;

    // =====================================================================
    // CODE - TYPE 0x03 결과
    // =====================================================================
    public static final byte RESULT_SUCCESS = 0x01;   // DATA: 결과 값 (등록이면 프로젝트 번호)
    public static final byte RESULT_FAIL = 0x02;      // DATA: 실패 사유 코드 1바이트 (+ 0x04 일 때만 메시지)

    // =====================================================================
    // 실패 사유 코드 (DATA 첫 바이트) - 첫 자리로 분류
    //   0x0_ 공통 · 0x1_ 입력 · 0x2_ 이미지 · 0xF_ 서버
    // =====================================================================
    public static final byte FAIL_NO_PERMISSION = 0x01;   // 로그인 안 됨 · 역할이 맞지 않음
    public static final byte FAIL_FORMAT = 0x02;          // DATA 길이가 모자라거나 남음
    public static final byte FAIL_TIMEOUT = 0x03;         // ② 이후 300초 동안 정보 응답 없음
    public static final byte FAIL_BUSINESS = 0x04;        // 업무 규칙 위반 (뒤에 메시지 문자열이 붙음)
    public static final byte FAIL_LOGIN = 0x05;           // 아이디 또는 비밀번호 불일치
    public static final byte FAIL_UNKNOWN_REQUEST = 0x06; // 알 수 없는 요청

    public static final byte FAIL_MISSING = 0x11;         // 필수 항목 미입력 (제목 · 내용 · 날짜 · 리워드 이름)
    public static final byte FAIL_TITLE_LENGTH = 0x12;    // 제목 30글자 초과 (그 밖의 길이 초과 포함)
    public static final byte FAIL_DATE = 0x13;            // 시작일 > 종료일 · 시작일이 과거 · 날짜 형식 오류
    public static final byte FAIL_AMOUNT = 0x14;          // 목표 금액 · 가격 0 이하, 수량 음수
    public static final byte FAIL_REWARD_COUNT = 0x15;    // 리워드 2개 미만
    public static final byte FAIL_NO_LIMITED = 0x16;      // 수량 제한 리워드 없음
    public static final byte FAIL_CATEGORY = 0x17;        // 존재하지 않는 카테고리

    public static final byte FAIL_NO_IMAGE = 0x21;        // 이미지 없음
    public static final byte FAIL_IMAGE_TYPE = 0x22;      // PNG · JPEG 아님
    public static final byte FAIL_IMAGE_SIZE = 0x23;      // 5MB 초과 (또는 DATA 가 허용 최대치 초과)

    public static final byte FAIL_SERVER = (byte) 0xFF;   // DB 저장 중 오류 → 롤백

    /** 사유 코드 → 클라이언트가 출력할 한글 문장 */
    private static final Map<Byte, String> FAIL_MESSAGES = Map.ofEntries(
            Map.entry(FAIL_NO_PERMISSION, "권한이 없습니다. (로그인하지 않았거나 이 기능을 쓸 수 없는 사용자)"),
            Map.entry(FAIL_FORMAT, "메시지 형식이 올바르지 않습니다."),
            Map.entry(FAIL_TIMEOUT, "입력 시간(300초)이 지나 등록이 취소되었습니다."),
            Map.entry(FAIL_BUSINESS, "요청을 처리할 수 없습니다."),
            Map.entry(FAIL_LOGIN, "아이디 또는 비밀번호가 일치하지 않습니다."),
            Map.entry(FAIL_UNKNOWN_REQUEST, "알 수 없는 요청입니다."),
            Map.entry(FAIL_MISSING, "필수 항목(제목 · 내용 · 날짜 · 리워드 이름)이 비어 있습니다."),
            Map.entry(FAIL_TITLE_LENGTH, "제목은 30글자 이하로 입력해 주세요. (리워드 설명은 255자 이하)"),
            Map.entry(FAIL_DATE, "날짜가 올바르지 않습니다. (시작일은 오늘 이후, 시작일 ≤ 종료일, 리워드 제공일 ≥ 종료일)"),
            Map.entry(FAIL_AMOUNT, "목표 금액과 리워드 가격은 0보다 커야 하고, 수량은 0 이상이어야 합니다."),
            Map.entry(FAIL_REWARD_COUNT, "리워드는 2개 이상 등록해야 합니다."),
            Map.entry(FAIL_NO_LIMITED, "제공 수량이 제한된 리워드가 1개 이상 있어야 합니다."),
            Map.entry(FAIL_CATEGORY, "존재하지 않는 카테고리입니다."),
            Map.entry(FAIL_NO_IMAGE, "리워드마다 이미지가 1개 있어야 합니다."),
            Map.entry(FAIL_IMAGE_TYPE, "이미지는 PNG 또는 JPEG 만 가능합니다."),
            Map.entry(FAIL_IMAGE_SIZE, "이미지는 5MB 이하만 가능합니다."),
            Map.entry(FAIL_SERVER, "서버에서 저장 중 오류가 발생했습니다. 다시 시도해 주세요."));

    public static String failMessage(byte reasonCode) {
        return FAIL_MESSAGES.getOrDefault(reasonCode, String.format("알 수 없는 실패 (0x%02X)", reasonCode));
    }

    // =====================================================================
    // DATA 안에서 쓰는 값
    // =====================================================================
    /** 이미지 형식 (리워드 DATA 의 "이미지 형식" 1바이트) */
    public static final byte IMAGE_UNKNOWN = 0x00;
    public static final byte IMAGE_PNG = 0x01;
    public static final byte IMAGE_JPEG = 0x02;

    /** 이미지 최대 크기 5MB (DB CHECK 제약과 같다) */
    public static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;

    /** 제목 최대 길이 (발표본: 30글자) */
    public static final int MAX_TITLE_LENGTH = 30;

    /** 관리자 펀딩 현황 정렬 기준 (REQ_ALL_FUNDING DATA 첫 바이트) */
    public static final byte SORT_LATEST = 0x00;
    public static final byte SORT_TOTAL_AMOUNT = 0x01;
    public static final byte SORT_ACHIEVE_RATE = 0x02;
    public static final byte SORT_SUPPORTERS = 0x03;
}
