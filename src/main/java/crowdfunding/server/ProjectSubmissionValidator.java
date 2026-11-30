package crowdfunding.server;

import crowdfunding.model.domain.Project;
import crowdfunding.model.domain.Reward;
import crowdfunding.protocol.ProjectSubmission;
import crowdfunding.protocol.ProjectSubmission.RewardSubmission;
import crowdfunding.protocol.Protocol;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 이벤트: 프로젝트 검증 (발표본 03 이벤트 동작)
 *   이벤트 = 정보 응답 메시지 수신 (TYPE 0x02 · CODE 0x02), 주체 = 서버
 *
 * 위에서부터 차례로 검사하고, 처음 걸린 사유 하나로 결과-실패를 보낸다.
 *
 *   순서  사유    검사 내용
 *   1     0x11   미입력        제목 · 내용 · 날짜 · 리워드 이름
 *   2     0x12   제목          30글자 이하 (리워드 이름 · 설명 255자 이하)
 *   3     0x13   날짜          시작일 ≥ 오늘, 시작일 ≤ 종료일, 리워드 제공일 ≥ 종료일, 형식 yyyy-MM-dd
 *   4     0x14   금액 · 값     목표 금액 · 가격 0보다 큼, 수량 0 이상 (0 = 무제한)
 *   (+)   0x17   카테고리      존재하는 카테고리 (발표본에 추가한 항목)
 *   5     0x15   리워드 수     2개 이상
 *   6     0x16   수량 제한     1개 이상은 수량 제한
 *   7     0x21   이미지 있음   리워드마다 1개
 *   8     0x22   이미지 형식   PNG · JPEG (형식 바이트 + 파일 앞부분 시그니처까지 확인)
 *   9     0x23   이미지 크기   5MB 이하
 *
 * [담당] 서버 (발표본 설계)
 */
public final class ProjectSubmissionValidator {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private ProjectSubmissionValidator() {
    }

    /** @return 0 이면 모두 통과, 아니면 처음 걸린 실패 사유 코드 */
    public static byte validate(ProjectSubmission s, Set<Integer> categoryIds, LocalDate today) {
        // 1) 미입력
        if (isBlank(s.title) || isBlank(s.description) || isBlank(s.startDate) || isBlank(s.endDate)) {
            return Protocol.FAIL_MISSING;
        }
        for (RewardSubmission r : s.rewards) {
            if (isBlank(r.name)) {
                return Protocol.FAIL_MISSING;
            }
        }

        // 2) 제목 30글자 이하 (+ 리워드 이름 · 설명은 DB 컬럼 길이 255자 이하)
        if (s.title.strip().length() > Protocol.MAX_TITLE_LENGTH) {
            return Protocol.FAIL_TITLE_LENGTH;
        }
        for (RewardSubmission r : s.rewards) {
            if (r.name.strip().length() > 255 || (r.description != null && r.description.strip().length() > 255)) {
                return Protocol.FAIL_TITLE_LENGTH;
            }
        }

        // 3) 날짜
        LocalDate start;
        LocalDate end;
        try {
            start = LocalDate.parse(s.startDate.strip());
            end = LocalDate.parse(s.endDate.strip());
        } catch (DateTimeParseException e) {
            return Protocol.FAIL_DATE;
        }
        if (start.isBefore(today) || start.isAfter(end)) {
            return Protocol.FAIL_DATE;
        }
        for (RewardSubmission r : s.rewards) {
            if (!isBlank(r.deliveryDate)) {
                try {
                    if (LocalDate.parse(r.deliveryDate.strip()).isBefore(end)) {
                        return Protocol.FAIL_DATE;
                    }
                } catch (DateTimeParseException e) {
                    return Protocol.FAIL_DATE;
                }
            }
        }

        // 4) 금액 · 값
        if (s.targetAmount <= 0) {
            return Protocol.FAIL_AMOUNT;
        }
        for (RewardSubmission r : s.rewards) {
            if (r.price <= 0 || r.quantity < 0) {
                return Protocol.FAIL_AMOUNT;
            }
        }

        // (+) 카테고리
        if (!categoryIds.contains(s.categoryId)) {
            return Protocol.FAIL_CATEGORY;
        }

        // 5) 리워드 2개 이상
        if (s.rewards.size() < 2) {
            return Protocol.FAIL_REWARD_COUNT;
        }

        // 6) 수량 제한 리워드 1개 이상 (quantity 0 = 무제한)
        if (s.rewards.stream().noneMatch(r -> r.quantity > 0)) {
            return Protocol.FAIL_NO_LIMITED;
        }

        // 7) 이미지 있음
        for (RewardSubmission r : s.rewards) {
            if (r.image == null || r.image.length == 0) {
                return Protocol.FAIL_NO_IMAGE;
            }
        }

        // 8) 이미지 형식 : 형식 바이트와 실제 파일 시그니처가 모두 PNG 또는 JPEG
        for (RewardSubmission r : s.rewards) {
            boolean png = r.imageFormat == Protocol.IMAGE_PNG && startsWith(r.image, PNG_SIGNATURE);
            boolean jpeg = r.imageFormat == Protocol.IMAGE_JPEG && startsWith(r.image, JPEG_SIGNATURE);
            if (!png && !jpeg) {
                return Protocol.FAIL_IMAGE_TYPE;
            }
        }

        // 9) 이미지 크기 5MB 이하
        for (RewardSubmission r : s.rewards) {
            if (r.image.length > Protocol.MAX_IMAGE_BYTES) {
                return Protocol.FAIL_IMAGE_SIZE;
            }
        }
        return 0;
    }

    /** 검증을 통과한 값을 DB 에 저장할 Project 로 바꾼다 */
    public static Project toProject(ProjectSubmission s) {
        Project p = new Project();
        p.setProjectName(s.title.strip());
        p.setProjectDescription(s.description.strip());
        p.setStartDate(LocalDate.parse(s.startDate.strip()));
        p.setEndDate(LocalDate.parse(s.endDate.strip()));
        p.setTargetAmount(s.targetAmount);
        p.setCategoryId(s.categoryId);
        return p;
    }

    /** 검증을 통과한 값을 DB 에 저장할 Reward 목록으로 바꾼다 */
    public static List<Reward> toRewards(ProjectSubmission s) {
        List<Reward> list = new ArrayList<>();
        for (RewardSubmission r : s.rewards) {
            Reward reward = Reward.of(
                    r.name.strip(),
                    isBlank(r.description) ? null : r.description.strip(),
                    r.price,
                    r.quantity == 0 ? null : r.quantity,
                    isBlank(r.deliveryDate) ? null : LocalDate.parse(r.deliveryDate.strip()).atStartOfDay());
            reward.setRewardImage(r.image);
            reward.setRewardImageType(r.imageFormat == Protocol.IMAGE_PNG ? "image/png" : "image/jpeg");
            list.add(reward);
        }
        return list;
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static boolean startsWith(byte[] data, byte[] signature) {
        if (data.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (data[i] != signature[i]) {
                return false;
            }
        }
        return true;
    }
}
