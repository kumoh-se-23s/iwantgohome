package crowdfunding.protocol;

import java.util.ArrayList;
import java.util.List;

/**
 * ③ 프로젝트 정보 응답 (TYPE 0x02 · CODE 0x02) 의 DATA 구성.
 * 클라이언트가 입력받은 값을 그대로 담고, 검증은 서버가 한다 (발표본: 최종 검증은 서버).
 * 그래서 날짜도 문자열 그대로 보낸다 → 형식 오류는 서버가 0x13 으로 알려 준다.
 *
 * <pre>
 *  제목(str) · 내용(str) · 시작일(str) · 종료일(str) · 목표 금액(int) · 카테고리(int) · 리워드 개수(int)
 *  리워드 개수만큼 반복 ↓
 *    이름(str) · 설명(str) · 가격(int) · 제공 가능 수량(int, 0 = 무제한) · 제공 시기(str)
 *    · 이미지 형식(1바이트: 0x01 PNG / 0x02 JPEG) · 이미지(길이 4바이트 + 바이트)
 *
 *  str = 길이(2바이트) + UTF-8 → "길이가 바뀌는 값은 앞에 자기 길이를 붙여 서버가 어디서 끊을지 알게 함"
 * </pre>
 *
 * ※ 발표본 필드에 카테고리 · 리워드 설명 · 제공 시기를 추가했다
 *    (과제 요구사항: "카테고리 ... 입력", "리워드는 명칭, 제공 내용, ... 제공 시기 포함" / DB category_id NOT NULL)
 *
 * [담당] 공통 (네트워크)
 */
public class ProjectSubmission {

    public String title;
    public String description;
    public String startDate;     // yyyy-MM-dd
    public String endDate;       // yyyy-MM-dd
    public int targetAmount;
    public int categoryId;
    public List<RewardSubmission> rewards = new ArrayList<>();

    public static class RewardSubmission {
        public String name;
        public String description;
        public int price;
        public int quantity;          // 0 = 무제한
        public String deliveryDate;   // yyyy-MM-dd (비우면 미정)
        public byte imageFormat;      // Protocol.IMAGE_PNG / IMAGE_JPEG / IMAGE_UNKNOWN
        public byte[] image;          // 이미지 원본 바이트
        public String imageFile;      // 클라이언트 화면 표시용 파일 이름 (전송하지 않는다)
    }

    public byte[] encode() {
        PacketWriter w = new PacketWriter();
        w.writeString(title);
        w.writeString(description);
        w.writeString(startDate);
        w.writeString(endDate);
        w.writeInt(targetAmount);
        w.writeInt(categoryId);
        w.writeInt(rewards.size());
        for (RewardSubmission r : rewards) {
            w.writeString(r.name);
            w.writeString(r.description);
            w.writeInt(r.price);
            w.writeInt(r.quantity);
            w.writeString(r.deliveryDate);
            w.writeByte(r.imageFormat);
            w.writeBytes(r.image);
        }
        return w.toByteArray();
    }

    /** LENGTH 만큼 받은 DATA 를 필드 순서대로 나눈다. 모자라거나 남으면 ProtocolFormatException (0x02) */
    public static ProjectSubmission decode(byte[] data) throws ProtocolFormatException {
        PacketReader r = new PacketReader(data);
        ProjectSubmission s = new ProjectSubmission();
        s.title = r.readString();
        s.description = r.readString();
        s.startDate = r.readString();
        s.endDate = r.readString();
        s.targetAmount = r.readInt();
        s.categoryId = r.readInt();
        int count = r.readInt();
        if (count < 0 || count > 100) {
            throw new ProtocolFormatException("리워드 개수가 올바르지 않습니다: " + count);
        }
        for (int i = 0; i < count; i++) {
            RewardSubmission rs = new RewardSubmission();
            rs.name = r.readString();
            rs.description = r.readString();
            rs.price = r.readInt();
            rs.quantity = r.readInt();
            rs.deliveryDate = r.readString();
            rs.imageFormat = r.readByte();
            rs.image = r.readBytes();
            s.rewards.add(rs);
        }
        r.expectEnd();
        return s;
    }
}
