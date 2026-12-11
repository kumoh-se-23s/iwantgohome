# 크라우드펀딩 시스템 - 12/07 최종 시연 실행 안내

Service · MyBatis 계층(MVC) 위에 **최종 발표본 "프로젝트 등록 신청 프로토콜 설계"** 의
바이너리 프로토콜(TYPE · CODE · LENGTH + DATA)로 TCP 서버와 텍스트 콘솔 클라이언트를 구현했다.
사용자는 DB 에 직접 접근하지 않고, 서버에 요청 → 서버가 DB 조회/갱신 → 결과를 돌려준다.
수업 방식대로 **Gradle + Lombok + DBCP 커넥션 풀(commons-dbcp2) + MyBatis** 를 사용한다.

시연 입력(복사 · 붙여넣기용)과 순서: **`demo/시연_시나리오.md`**

---

## 1. 처음 한 번만 하는 준비

| 순서 | 할 일 |
|---|---|
| 1 | MySQL Workbench 에서 `sql/crowdfunding.sql` 실행 (이미 했다면 생략). MySQL 은 **8.0.16 이상**이어야 CHECK 제약이 동작한다 (`SELECT VERSION();`) |
| 2 | IntelliJ → File → Open → 프로젝트 폴더(또는 그 안의 `build.gradle`) 선택 → *Trust Project* → Gradle 동기화가 끝날 때까지 기다린다 |
| 3 | File → Project Structure → SDK 를 **JDK 17 또는 21** 로 |
| 4 | **Lombok 설정** : Settings → Plugins 에서 *Lombok* 설치 확인 → Settings → Build, Execution, Deployment → Compiler → Annotation Processors → **Enable annotation processing** 체크 |
| 5 | (서버 노트북만) `src/main/resources/config/db-local.properties` 파일을 만들고 `DB_PWD=내 MySQL 비밀번호` 한 줄을 적는다 (아이디가 root 가 아니면 `DB_USER=...` 도). 이 파일은 `.gitignore` 에 있어 커밋되지 않는다. `db.properties` 는 `CHANGE_ME` 그대로 둔다 |

클라이언트 노트북은 MySQL 이 없어도 된다 (DB 는 서버만 접근).

## 2. 실행

| 무엇 | IntelliJ (초록 ▶ 버튼) | 터미널 |
|---|---|---|
| 서버 | `server/ServerMain` · Program arguments `--init` (사전 데이터 초기화 후 시작, 포트 9000) | `.\gradlew.bat runServer --args="--init"` |
| 클라이언트 | `client/ClientMain` · Program arguments `서버IP` (없으면 실행 후 입력, 엔터 = localhost) | `.\gradlew.bat runClient --console=plain --args="서버IP"` |
| 동시성 시연 | `client/ConcurrencyDemo` (기본: 5번 프로젝트 리워드 1 에 7명 동시 신청) | `.\gradlew.bat runConcurrency` |
| 실행 파일 하나로 | `.\gradlew.bat allJar` → `build\libs\crowdfunding-all.jar` | 클라이언트 `java -jar crowdfunding-all.jar 서버IP` / 서버 `java -cp crowdfunding-all.jar crowdfunding.server.ServerMain --init` |

- 클라이언트 하나로 메이커 · 서포터 · 관리자 모두 사용 (로그인한 사용자 유형에 따라 메뉴가 다름). 로그아웃하면 다시 로그인 화면 → 재시작 없이 계정 전환.
- 시연 구성: 노트북 A = 서버 + 관리자 클라이언트, B = 메이커, C = 서포터. 같은 와이파이/핫스팟에 연결하고, 서버 화면의 `클라이언트 접속 주소` 를 B · C 에 입력.
- 다른 노트북에서 접속이 안 되면 서버 노트북의 Windows 방화벽에서 Java(또는 TCP 9000 인바운드) 허용.
- `--init` 은 시연 당일 서버를 켤 때 한 번 (seed 날짜가 실행한 날 기준). 모든 테이블을 비우고 다시 넣으므로 리허설 후에도 `--init` 한 번이면 처음 상태.
- 서버 콘솔에 접속 · 요청 · ①②③④ 단계 · 검증 실패 사유가 모두 찍힌다 → 시연 때 서버 화면도 같이 보여 주면 좋다.
- `allJar` 에는 `db.properties` · `db-local.properties`(비밀번호) 도 들어간다 → 팀원 노트북 외에는 배포하지 않는다.

## 3. 사전 데이터 (`--init` 기준 번호, `src/main/resources/sql/seed.sql`)

| 계정 | 비밀번호 | user_id |
|---|---|---|
| admin01 (관리자) | admin1234 | 1 |
| maker01 김민수 | maker1234 | 2 (프로젝트 1·2·3·7) |
| maker02 이수진 | maker1234 | 3 (프로젝트 4·5·6·8) |
| sup01 ~ sup08 (서포터) | pass1234 | 4 ~ 11 |

| 번호 | 프로젝트 | 메이커 | 카테고리 | 상태 | 시연 용도 |
|---|---|---|---|---|---|
| 1 | 접이식 블루투스 키보드 | maker01 | 테크·가전 | 펀딩중 | 리워드 1 한정 3개 중 2개 신청 (잔여 1개 동시성) |
| 2 | 수제 그래놀라 정기배송 | maker01 | 푸드 | 마감·성공 | sup01 후원 → **리뷰 작성** |
| 3 | 휴대용 미니 빔프로젝터 | maker01 | 테크·가전 | 마감·실패 | 펀딩 실패 확인, sup01 도 후원 → 리뷰 "성공한 프로젝트만" 으로 실패 |
| 4 | 제주 감귤 착즙 주스 | maker02 | 푸드 | 펀딩중 | 리워드 2 한정 10개 (sup02 가 2개 신청 = 여러 개 신청 예시) |
| 5 | 스마트 식물 재배기 | maker02 | 테크·가전 | 펀딩중 (마감 임박) | **동시성 시연** (리워드 1 한정 2개) |
| 6 | 비건 단백질 쿠키 | maker02 | 푸드 | 승인 대기 | **관리자 거절 + 사유** |
| 7 | 전통 발효 식초 | maker01 | 푸드 | 승인 거절 | **수정 후 재신청** |
| 8 | 노이즈캔슬링 수면 이어폰 | maker02 | 테크·가전 | 마감·성공 | 리뷰 3개 |

과제 조건: 프로젝트 6개 이상(8개), 카테고리 2개, 프로젝트마다 리워드 2개 이상 + 수량 제한 리워드 포함,
이미 목표를 달성한 프로젝트(2·8번), MyPage 용 후원 기록.

**테스트용 추가 데이터** (1 ~ 8번 시연 데이터는 그대로, 그 뒤에 이어 붙임 → 새로 등록하는 프로젝트는 **31번**)

| 계정 | 비밀번호 | user_id | 확인할 것 |
|---|---|---|---|
| admin02 | admin1234 | 12 | 두 번째 관리자 |
| maker03 박지훈 / maker04 정다은 | maker1234 | 13 / 14 | 여러 상태의 프로젝트를 가진 메이커 |
| maker05 최강 | maker1234 | 15 | 프로젝트 0개 (빈 목록), 이름 2자 |
| sup09 ~ sup18 | pass1234 | 16 ~ 25 | 일반 서포터 (배송지 · 생년월일 다양, 생년월일 NULL 포함) |
| sup19 김휴면 | pass1234 | 26 | 후원 · 좋아요 · 리뷰 0건 (빈 MyPage) |
| longid0010 | 1234567890abcdef | 27 | 아이디 10자 · 비밀번호 16자 · 이름 10자 · 긴 배송지, 리워드 최대 수량 100개 신청 |
| Sup01 박준호 | Pass1234 | 28 | sup01 과 대소문자만 다른 아이디 + 동명이인 (로그인 대소문자 구분) |

| 번호 | 프로젝트 | 상태 | 확인할 것 |
|---|---|---|---|
| 9 | 기계식 키보드 키캡 세트 | 펀딩중 | 리워드 1 **품절**(5/5), 리워드 3 **한정 1개**, 이름 검색 "키보드" → 1·9번 |
| 10 | 스페셜티 커피 원두 정기구독 | 펀딩중 | 이미 **320%** 달성, 좋아요 최다(8), sup01 도 후원(취소 테스트) |
| 11 | 대용량 보조배터리 | 펀딩중 | 진행 중 **정확히 100%**, 신청 0건인 리워드 |
| 12 | 무화과 수제 잼 3종 | 펀딩중 | **종료일 = 오늘** (오늘까지 후원 · 취소 가능) |
| 13 | 접이식 전동 킥보드 | 펀딩중 | **시작일 = 오늘**, 후원 0건(0%), 고가 리워드, 제공 시기 미정 · 이미지 없는 리워드 |
| 14 | 저당 수제 초콜릿 | 펀딩중 | **내일 마감**, 리워드 3 잔여 1개 |
| 15 | 휴대용 커피 그라인더 | 펀딩중 | 리워드 **5개**, 한 사람이 **100개** 신청, 설명 없는 리워드, 이름 검색 "커피" → 10·15번 (카테고리 다름) |
| 16 · 17 | LED 랜턴 · 제철 과일 꾸러미 | **펀딩예정** | 3일 뒤 · 내일 시작 → 후원 불가, 좋아요 가능, "펀딩중" 필터에 안 나옴 |
| 18 | 무선 충전 패드 | DB 는 in_progress, 어제 종료 | 조회하면 **자동 마감 → 성공** (106%) |
| 19 | 수제 단호박 식혜 | DB 는 in_progress, 그저께 종료 | 조회하면 **자동 마감 → 실패** (20%) |
| 20 | 스마트 체중계 | DB 는 in_progress, 어제 종료 | 후원 합계 = 목표 → **자동 마감 → 성공** (경계값 100%) |
| 21 | 전통 수제 한과 세트 | 마감 · 성공 | 리뷰 6개 (별점 1~5, 내용 없음, 한 글자, 긴 리뷰), sup01 · sup15 는 리뷰 작성 가능 |
| 22 | 초소형 액션캠 | 마감 · 성공 | 리워드 품절(10/10), **리뷰 0개** |
| 23 · 24 | 유기농 쌀 · 태양광 발전기 | 마감 · 실패 | 후원 0건(0%) · **99%** 아깝게 실패 |
| 25 · 26 · 27 | 급식기 · 콤부차 · 노트북 거치대 | 승인 대기 | 26 설명 NULL, 27 제목 **정확히 30자** |
| 28 | 수제 막걸리 키트 | 승인 대기 | 종료일이 이미 지남 → **승인하면 실패**해야 함 (거절은 가능) |
| 29 · 30 | 다이어트 젤리 · 드론 키트 | 승인 거절 | maker04 · maker03 재신청, 30 은 긴 거절 사유 |

좋아요 수 동점(9 = 15번 5개, 11 = 14 = 16번 3개)과 0개(19 · 23번)도 섞여 있어 정렬 확인에 쓸 수 있다.
리워드 27 · 35 · 51번은 일부러 대표 이미지가 없다 (화면에 '이미지 없음').

## 4. 프로토콜 (발표본 설계 그대로 + 나머지 기능 확장)

```
┌──────┬──────┬────────────┬─────────────┐
│ TYPE │ CODE │ LENGTH(4)  │ DATA        │   TYPE 0x01 요청 · 0x02 응답 · 0x03 결과
│  1   │  1   │ DATA 길이   │ LENGTH 만큼  │   문자열 · 이미지처럼 길이가 바뀌는 값은 앞에 자기 길이를 붙임
└──────┴──────┴────────────┴─────────────┘
```

**프로젝트 등록 신청 (발표본)** - `server/ProjectRegistrationHandler`, `client/MakerMenu.register`

| 흐름 | TYPE | CODE | 이름 | 방향 | DATA |
|---|---|---|---|---|---|
| ① | 0x01 | 0x01 | 프로젝트 등록 요청 | C → S | 없음 → 서버: 메이커 검증 (아니면 ④ 실패 0x01) |
| ①' | 0x01 | 0x03 | 거절된 프로젝트 수정 · 재신청 요청 | C → S | 프로젝트 번호 → 이후 ②③④ 동일 |
| ② | 0x01 | 0x02 | 프로젝트 정보 요청 | S → C | 없음 → 서버는 300초 대기 |
| ③ | 0x02 | 0x02 | 프로젝트 정보 응답 | C → S | 프로젝트 + 리워드 (`protocol/ProjectSubmission`) |
| ④ | 0x03 | 0x01 / 0x02 | 성공 / 실패 | S → C | 프로젝트 번호(4) / 실패 사유 코드(1) |

검증 순서 (`server/ProjectSubmissionValidator`, 처음 걸린 사유 하나로 실패):
0x11 미입력 → 0x12 제목 30자 → 0x13 날짜 → 0x14 금액 → (0x17 카테고리) → 0x15 리워드 2개 → 0x16 수량 제한 1개 → 0x21 이미지 있음 → 0x22 PNG/JPEG → 0x23 5MB.
공통: 0x01 권한 없음 · 0x02 형식 오류 · 0x03 300초 무응답 · 0x04 업무 규칙 위반(+메시지) · 0x05 로그인 실패 · 0x06 알 수 없는 요청 · 0xFF 서버 저장 오류(롤백).
클라이언트는 결과를 30초 안에 못 받으면 '서버 응답 없음' 출력 후 다시 접속한다.

**발표본에서 추가 · 변경한 점**
- ③ DATA 에 **카테고리, 리워드 설명(제공 내용), 제공 예정일** 추가 (과제 요구사항 + DB `category_id NOT NULL`). 순서:
  `제목 · 내용 · 시작일 · 종료일 · 목표금액 · 카테고리 · 리워드개수 × [이름 · 설명 · 가격 · 수량(0=무제한) · 제공일 · 이미지형식(1) · 이미지(4+N)]`
- 사유 코드 0x17(카테고리), 0x04 · 0x05 · 0x06 추가. 이미지 형식은 형식 바이트 + 파일 시그니처까지 확인.
- 나머지 기능은 같은 헤더에 요청 CODE 만 늘림: 공통 0x10~0x14, 메이커 0x20~0x22, 관리자 0x30~0x35, 서포터 0x40~0x47 (`protocol/Protocol.java` 에 전체 표).
  결과는 모두 TYPE 0x03 + CODE 0x01(성공, DATA = 결과) / 0x02(실패, DATA = 사유 코드).

## 5. 검사표 ↔ 메뉴

| 검사 | 메뉴 | 처리 위치 |
|---|---|---|
| 1·2 프로젝트 기본 정보 + 리워드 등록 후 신청 | 메이커 1 | ①~④ → `MakerProjectService.registerWithRewards` (한 트랜잭션, 승인 대기) |
| 3 (거절 시) 수정 및 재신청 | 메이커 2 (사유 확인) → 3 | ①'~④ → `resubmitWithRewards` |
| 4 프로젝트별 펀딩 현황 | 메이커 5 | `FundingStatusService` (3단 resultMap) |
| 5 리뷰 조회 (최신순) | 메이커 6 | `ReviewMapper.findByProject` |
| 6 승인 / 7 거절 + 사유 | 관리자 3 / 4 | `AdminService.approveProject / rejectProject` |
| 8·9 펀딩 현황 (최신순 / 총 금액 · 달성률 · 서포터 수, 오름·내림) | 관리자 6 | `ProjectMapper.overview` (MyBatis 동적 쿼리) |
| 10 개인정보 수정 | 서포터 9 | `MyPageService.updateMyInfo` |
| 11·12·13 보기 · 필터링 · 정렬 | 서포터 1 · 2 | `ProjectMapper.search` (MyBatis 동적 쿼리) |
| 14 상세 보기 · 리워드 신청 | 서포터 3 · 4 | `ProjectQueryService.findDetail`, `FundingService.applyReward` |
| 15 리워드 취소 | 서포터 5 | `FundingService.cancelFunding` (FOR UPDATE, 수량 복구) |
| 16 좋아요 / 취소 | 서포터 6 | `LikeService.toggleLike` (토글) |
| 17 후원 내역 | 서포터 7 | `FundingMapper.findMyFundings` |
| 18 리뷰 · 별점 | 서포터 8 | `ReviewService.writeReview` |
| 19 동시성 제어 | `ConcurrencyDemo` | `FundingService.applyReward` (아래 7번) |
| 20 로그인 | 시작 화면 | `AuthService` + 서버 `Session` (연결 = 스레드마다 로그인 정보) |

## 6. 패키지 구조

```
├── build.gradle, settings.gradle     Gradle 설정 (+ runServer / runClient / runConcurrency / allJar)
├── sql/crowdfunding.sql              테이블 생성 스크립트 (처음 한 번)
├── demo/                             시연_시나리오.md, images/ (리워드 이미지 예시, not_image.png = 0x22 시연용)
└── src/main/
    ├── java/crowdfunding
    │   ├── protocol/  Protocol(상수 · 사유 코드), Message, MessageIO(헤더 → LENGTH 만큼 읽기),
    │   │              PacketWriter/PacketReader(필드 순서대로 쓰기/나누기), ProjectSubmission(③ DATA), Payloads(결과 DATA)
    │   ├── server/    ServerMain(접속마다 스레드), ClientHandler(요청 분기 · 권한 확인), Session(로그인 정보),
    │   │              ProjectRegistrationHandler(①~④), ProjectSubmissionValidator(이벤트: 프로젝트 검증),
    │   │              CommonHandler / MakerHandler / AdminHandler / SupporterHandler, Services, Connection, ServerLog
    │   ├── client/    ClientMain(접속 · 로그인), MakerMenu / AdminMenu / SupporterMenu, RoleMenu(공통),
    │   │              ProjectForm(필수 입력정보 입력), ServerConnection(30초 대기), ConsoleInput, ClientView, ConcurrencyDemo
    │   ├── config/    PooledDataSource(DBCP), MyBatisConfig, AppConfig(업무 규칙 숫자), DataInitializer(--init)
    │   ├── exception/ BusinessException, DbErrors
    │   ├── model/
    │   │   ├── domain/  User, Supporter, Category, Project, Reward, Funding, Review   (테이블 1행 = 클래스 1개)
    │   │   ├── dto/     ProjectOverview · ProjectDetail · ProjectSummary · FundingStatus · MyFunding · ReviewView ...
    │   │   ├── enums/   Role, ApprovalStatus, ProjectStatus  (DB ENUM 값 ↔ 한글 이름)
    │   │   ├── dao/     *Mapper 인터페이스 (SQL 은 resources/mapper/*.xml)
    │   │   └── service/ AuthService, MakerProjectService, AdminService, ProjectQueryService, ProjectSearchService,
    │   │                FundingService, FundingStatusService, LikeService, ReviewService, MyPageService,
    │   │                ProjectCloseService · ServiceGuard [공통]
    │   └── view/      ResultView (프로젝트 목록 · 펀딩 현황 · 리뷰 출력)
    └── resources/
        ├── config/db.properties   DB 접속 정보 (서버만 사용)
        ├── mybatis-config.xml     MyBatis 설정 + Mapper 목록
        ├── mapper/*.xml           SQL (동적 쿼리: ProjectMapper.xml 의 search · overview)
        └── sql/seed.sql           --init 이 실행하는 사전 데이터
```

DB 연결 흐름: `db.properties → PooledDataSource(DBCP, 커넥션 최대 10개) → MyBatisConfig → SqlSessionFactory → Services(ServerMain 에서 조립)`.
Service 는 `@RequiredArgsConstructor` + `private final SqlSessionFactory sqlSessionFactory;` 모양이고, 요청마다 SqlSession 을 새로 열어 여러 클라이언트 스레드가 같이 써도 안전하다.

## 7. 동시성 제어 설명 (검사 19)

`FundingService.applyReward()` 전체가 **하나의 트랜잭션**이다. 서버는 클라이언트마다 스레드 하나(Concurrent 서버)이고, 공유 상태 없이 DB 트랜잭션으로 순서를 정한다.

1. **`SELECT ... FOR UPDATE`** 로 리워드 행을 잠근다 → 같은 리워드를 동시에 신청한 다른 트랜잭션은 여기서 기다렸다가, 앞사람이 끝난 뒤 **줄어든 수량**을 읽는다.
2. 잔여 수량이 신청 수량보다 적으면 예외 → **롤백** → 후원 기록도, 수량 변경도 남지 않는다.
3. **조건부 UPDATE** (`applied_count + 신청 수량 ≤ reward_amount` 일 때만 + 신청 수량) → 0행이면 실패 (이중 안전장치).
4. **funding INSERT** → PK `(user_id, project_id)` 가 같은 서포터의 중복 후원을 막는다.
5. **commit** 해야 3·4가 함께 반영된다. 최종 안전장치: 테이블 CHECK `applied_count ≤ reward_amount`.

후원 취소(`cancelFunding`)도 같은 순서로 리워드 행을 먼저 잠그고 기록 삭제 + 수량 복구를 한 트랜잭션으로 처리한다.
확인 결과: 잔여 2개에 7명이 네트워크로 동시 신청 → 정확히 2명 성공, 모든 리워드에서 `applied_count` = 실제 후원 행 수.

## 8. 코드에서 정한 규칙

| 규칙 | 위치 |
|---|---|
| 등록 신청에는 리워드 **2개 이상** + 수량 제한 리워드 1개 이상 (구현 범위 2.1, 2.2) | `AppConfig.MIN_REWARDS_TO_SUBMIT`, `REQUIRE_LIMITED_REWARD` |
| 프로젝트 + 리워드는 한 트랜잭션으로 저장 → 바로 승인 대기 | `MakerProjectService.registerWithRewards` |
| 재신청은 거절된 프로젝트만, 정보와 리워드를 모두 다시 입력 (기존 리워드는 지우고 새로 저장) | `MakerProjectService.resubmitWithRewards` |
| 한 번의 후원에서 리워드 1종류를 여러 개 신청 (1 ~ 100개, `funding.quantity`). 후원 금액 = 리워드 가격 × 수량 | `FundingService`, `AppConfig.MAX_QUANTITY_PER_FUNDING` |
| 화면의 리워드 번호 = 프로젝트 안의 순번 1, 2, ... (DB 의 reward_id 는 서버 안에서만 사용) | `RewardMapper.xml` (reward_no) |
| 펀딩 시작일 ≥ 오늘, 종료일 ≥ 시작일, 리워드 제공 시기 ≥ 펀딩 종료일 | `ProjectSubmissionValidator`, `MakerProjectService` |
| **승인된 프로젝트도 펀딩 시작일 전에는 후원 불가** → 목록에는 "펀딩예정" 으로 보이고 "펀딩중" 필터에는 안 나온다 | `FundingService`, `ProjectMapper.xml` |
| 마감임박순: 펀딩중(종료일 빠른 순) → 펀딩예정 → 펀딩종료(최근에 끝난 순) | `ProjectMapper.search` |
| 종료일이 지난 진행 중 프로젝트 → 총액 ≥ 목표면 success, 아니면 fail (조회 · 리뷰 전에 자동 처리) | `ProjectCloseService` |
| 후원 취소는 펀딩 중인 프로젝트에서만 | `FundingService.cancelFunding` |
| 좋아요는 토글 (추가 입력 없음, 누르기 전 현재 상태 안내), 새로 누르는 좋아요는 진행 중인 프로젝트에만 (취소는 언제든) | `LikeService`, `SupporterMenu.toggleLike` |
| 리뷰: 본인이 후원 + 마감 + 펀딩 성공 + 1회, 별점 1~5 | `ReviewService` |
| 비밀번호 변경 시 현재 비밀번호 확인, 개인정보 수정에서 틀린 항목은 모두 모아 한 번에 알려 줌 (하나라도 틀리면 저장 안 함) | `MyPageService` |
| y/n 질문은 y · n 계열만 받고 그 밖의 입력은 다시 묻는다 | `ConsoleInput.yes` |
| seed 의 리워드에도 대표 이미지가 1개씩 있다 (`--init` 때 `resources/seed-images/reward_NN.png` 에서 넣음, 파일이 없는 27 · 35 · 51번은 이미지 없음. Workbench 에서 seed.sql 만 실행하면 전부 이미지 없음) | `DataInitializer` |
| 날짜 판단은 자바의 한국 날짜 기준 (`AppConfig.today()`) | `AppConfig` |

## 9. 자주 나는 오류

| 메시지 | 해결 |
|---|---|
| `db-local.properties 파일을 만들고 ...` | `src/main/resources/config/db-local.properties` 에 `DB_PWD=...` |
| `Access denied for user` | `config/db-local.properties` 의 `DB_USER` / `DB_PWD` 확인 |
| `Unknown column 'quantity'` | 서버를 `--init` 으로 한 번 시작 (예전 DB 에 신청 수량 컬럼을 자동으로 추가함) |
| `Unknown database 'crowdfunding'` / `Table ... doesn't exist` | Workbench 에서 `sql/crowdfunding.sql` 먼저 실행 |
| `Communications link failure` | MySQL 서버가 켜져 있는지, 포트 3306 확인 |
| 목록이 비어 있음, FK 오류 | 서버를 `--init` 으로 시작 |
| 클라이언트: `서버에 연결할 수 없습니다` | 서버가 켜져 있는지, IP · 포트(9000) 확인, 같은 네트워크인지, 서버 노트북 방화벽 |
| `Address already in use` (서버 시작 실패) | 서버가 이미 실행 중 → 기존 서버를 끄거나 다른 포트로 (`ServerMain 9001`, 클라이언트 `서버IP 9001`) |
| `cannot find symbol ... getXxx()` / `setXxx()` (빨간 줄) | Lombok 설정 안 됨 → 1번 표의 4번 후 IntelliJ 재시작 |
| Lombok 관련 `ExceptionInInitializerError` / `TypeTag :: UNKNOWN` | JDK 가 너무 최신(24 이상) → SDK 를 17 또는 21 로 (또는 `build.gradle` 의 lombok 두 줄을 1.18.40 이상으로) |
| `Unsupported class file major version` (Gradle 동기화 실패) | Settings → Build Tools → Gradle → **Gradle JVM** 을 17 또는 21 로 |
| 콘솔 한글 깨짐 | Settings → Build Tools → Gradle → *Build and run using* 을 **IntelliJ IDEA** 로 바꾸고, Run Configuration 의 VM options 에 `-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8` |
| MyBatis 가 실행하는 SQL 을 보고 싶다 | `mybatis-config.xml` 의 `STDOUT_LOGGING` 줄 주석 해제 |
