-- =====================================================================
-- seed.sql : 최종 시연용 사전 데이터
--   - 서버를 --init 으로 시작하면 DataInitializer.initDB() 가 실행한다. (Workbench 에서 직접 실행해도 된다)
--   - 맨 앞에서 모든 테이블을 비우므로 몇 번을 실행해도 PK 가 항상 같다.
--   - 날짜는 실행한 날(@today) 기준 상대값 → 언제 실행해도 '펀딩중 / 마감·성공 / 마감·실패' 가 생긴다.
--   - crowdfunding.sql 의 CHECK 제약(아이디 5~10자, 비밀번호 8~16자, 연락처 형식 등)을 모두 지킨다.
--   - 문자열 안에 세미콜론을 쓰지 말 것 (줄 끝 세미콜론으로 문장을 나눠서 실행한다)
--   - 리워드 대표 이미지는 SQL 로 넣을 수 없어서, 이 스크립트를 실행한 뒤 DataInitializer 가
--     src/main/resources/seed-images/reward_NN.png (NN = reward_id) 를 읽어 넣는다 (27 · 35 · 51번은 일부러 이미지 없음).
--     (Workbench 에서 이 파일만 직접 실행하면 이미지가 비어 있으므로, 시연 전에는 반드시 서버를 --init 으로 시작)
--   - 화면에서 리워드 번호는 프로젝트 안의 순번(1, 2, ...)으로 보인다. 아래 reward_id 는 DB 내부 번호.
--
-- [ID 맵] 테스트 클래스 맨 위 상수는 모두 이 번호 기준
--   사용자   1 admin01(관리자)  2 maker01 김민수  3 maker02 이수진  4~11 sup01~sup08 (서포터)
--            12~28 : 테스트용 추가 계정 (admin02, maker03~05, sup09~sup19, longid0010, Sup01)
--   카테고리 1 테크·가전  2 푸드
--   프로젝트 1 키보드(maker01, 펀딩중)        2 그래놀라(maker01, 마감·성공)  3 빔프로젝터(maker01, 마감·실패)
--            4 감귤주스(maker02, 펀딩중)      5 식물재배기(maker02, 펀딩중·마감임박)
--            6 비건쿠키(maker02, 승인 대기)   7 발효식초(maker01, 승인 거절)  8 수면이어폰(maker02, 마감·성공)
--            9 ~ 30 : 테스트용 추가 프로젝트 (아래 '추가 테스트 데이터' 주석 참고)
--            → 새로 등록하는 프로젝트는 31번이 된다 (demo/시연_시나리오.md 의 '9번' = 지금은 31번)
--   시연용   리뷰     : sup01 → 2번 프로젝트 (마감·성공, sup01 후원)
--                       실패 확인: sup01 → 3번 프로젝트 (마감·실패, sup01 도 후원함 → "펀딩에 성공한 프로젝트에만" 으로 실패)
--            거절·재신청: 6번(승인 대기) 거절 시연, 7번(maker01, 거절됨) 수정 후 재신청
--            동시성   : 5번 프로젝트의 리워드 1 (reward_id 9, 한정 2개, 신청 0개) → ConcurrencyDemo 로 7명 동시 신청 → 정확히 2명 성공
--                       1번 프로젝트의 리워드 1 (reward_id 1, 한정 3개 중 2개 신청됨 → 잔여 1개)
--            여러 개 신청: sup02 → 4번 프로젝트 리워드 2 (reward_id 8) 2개 신청
-- =====================================================================

SET @today = DATE(IFNULL(@today, CURDATE()));

-- ---------------------------------------------------------------------
-- 0. 전체 비우기 (FK 순서와 상관없이 비우기 위해 잠시 FK 검사를 끈다)
-- ---------------------------------------------------------------------
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE review;
TRUNCATE TABLE project_like;
TRUNCATE TABLE funding;
TRUNCATE TABLE reward;
TRUNCATE TABLE project;
TRUNCATE TABLE category;
TRUNCATE TABLE supporter;
TRUNCATE TABLE `user`;
SET FOREIGN_KEY_CHECKS = 1;

-- ---------------------------------------------------------------------
-- 1. 사용자 (메이커 · 서포터 · 관리자 계정은 사전 생성)
-- ---------------------------------------------------------------------
INSERT INTO `user` (user_id, id, pw, role, user_name, phone_number) VALUES
  ( 1, 'admin01', 'admin1234', 'admin',     '관리자', '010-1000-0001'),
  ( 2, 'maker01', 'maker1234', 'maker',     '김민수', '010-2000-0001'),
  ( 3, 'maker02', 'maker1234', 'maker',     '이수진', '010-2000-0002'),
  ( 4, 'sup01',   'pass1234',  'supporter', '박준호', '010-3000-0001'),
  ( 5, 'sup02',   'pass1234',  'supporter', '최유나', '010-3000-0002'),
  ( 6, 'sup03',   'pass1234',  'supporter', '정하늘', '010-3000-0003'),
  ( 7, 'sup04',   'pass1234',  'supporter', '손흥민', '010-3000-0004'),
  ( 8, 'sup05',   'pass1234',  'supporter', '윤서연', '010-3000-0005'),
  ( 9, 'sup06',   'pass1234',  'supporter', '장민재', '010-3000-0006'),
  (10, 'sup07',   'pass1234',  'supporter', '임채원', '010-3000-0007'),
  (11, 'sup08',   'pass1234',  'supporter', '한소율', '010-3000-0008');

-- 서포터 프로필 (배송지 · 생년월일)
INSERT INTO supporter (user_id, delivery_address, birth_date) VALUES
  ( 4, '서울특별시 강남구 테헤란로 152, 101동 1203호',   '2003-04-12'),
  ( 5, '부산광역시 해운대구 센텀중앙로 79, 202호',        '2002-11-03'),
  ( 6, '대구광역시 중구 동성로 12, 3층',                  '2004-01-25'),
  ( 7, '인천광역시 연수구 송도과학로 32, 1502호',         '2001-07-19'),
  ( 8, '광주광역시 북구 용봉로 77, 기숙사 B동 315호',     '2003-09-30'),
  ( 9, '대전광역시 유성구 대학로 99, 505호',              NULL),
  (10, '경기도 수원시 영통구 광교로 145, 801호',          '2002-02-14'),
  (11, '경상북도 구미시 구미대로 100, 1203호',             '2004-06-08');

-- [추가 테스트 데이터] 사용자 12 ~ 28 (시연용 1 ~ 11 번호는 그대로)
--   12 admin02            : 두 번째 관리자
--   13 maker03 / 14 maker04 : 프로젝트가 많은 메이커 (여러 상태 섞임)
--   15 maker05 (이름 2자)  : 프로젝트가 하나도 없는 메이커 → 빈 목록 확인
--   16 ~ 25 sup09 ~ sup18  : 일반 서포터
--   26 sup19              : 후원 · 좋아요 · 리뷰가 하나도 없는 서포터 → 빈 MyPage 확인
--   27 longid0010         : 경계값 계정 (아이디 10자, 비밀번호 16자, 이름 10자, 긴 배송지)
--   28 Sup01              : sup01 과 대소문자만 다른 아이디 + 같은 이름(박준호) → 로그인 대소문자 구분 확인
INSERT INTO `user` (user_id, id, pw, role, user_name, phone_number) VALUES
  (12, 'admin02',    'admin1234',        'admin',     '운영자',               '010-1000-0002'),
  (13, 'maker03',    'maker1234',        'maker',     '박지훈',               '010-2000-0003'),
  (14, 'maker04',    'maker1234',        'maker',     '정다은',               '010-2000-0004'),
  (15, 'maker05',    'maker1234',        'maker',     '최강',                 '010-2000-0005'),
  (16, 'sup09',      'pass1234',         'supporter', '강도윤',               '010-3000-0009'),
  (17, 'sup10',      'pass1234',         'supporter', '조예린',               '010-3000-0010'),
  (18, 'sup11',      'pass1234',         'supporter', '신우진',               '010-3000-0011'),
  (19, 'sup12',      'pass1234',         'supporter', '배지아',               '010-3000-0012'),
  (20, 'sup13',      'pass1234',         'supporter', '문태양',               '010-3000-0013'),
  (21, 'sup14',      'pass1234',         'supporter', '류하은',               '010-3000-0014'),
  (22, 'sup15',      'pass1234',         'supporter', '권시우',               '010-3000-0015'),
  (23, 'sup16',      'pass1234',         'supporter', '홍다인',               '010-3000-0016'),
  (24, 'sup17',      'pass1234',         'supporter', '송건우',               '010-3000-0017'),
  (25, 'sup18',      'pass1234',         'supporter', '안나래',               '010-3000-0018'),
  (26, 'sup19',      'pass1234',         'supporter', '김휴면',               '010-3000-0019'),
  (27, 'longid0010', '1234567890abcdef', 'supporter', '남궁아름다운하늘별님', '010-9999-9999'),
  (28, 'Sup01',      'Pass1234',         'supporter', '박준호',               '010-3000-0101');

INSERT INTO supporter (user_id, delivery_address, birth_date) VALUES
  (16, '서울특별시 마포구 월드컵북로 400, 302호',                 '1999-03-21'),
  (17, '경기도 성남시 분당구 판교역로 235, 1101호',               '2000-12-01'),
  (18, '강원특별자치도 춘천시 중앙로 1, 2층',                     '1988-08-15'),
  (19, '제주특별자치도 제주시 첨단로 242, 105동 707호',           '2005-05-05'),
  (20, '세종특별자치시 한누리대로 2130, 1403호',                  '1995-10-10'),
  (21, '울산광역시 남구 삼산로 274, 오피스텔 902호',              NULL),
  (22, '전북특별자치도 전주시 완산구 효자로 225, 501호',          '1965-01-31'),
  (23, '충청남도 천안시 동남구 신부동 1, 상가 2층',               '2007-02-28'),
  (24, '경상남도 창원시 의창구 중앙대로 151, 12층',               '1992-07-07'),
  (25, '서울특별시 송파구 올림픽로 300, 롯데월드타워 레지던스 58층', '1998-11-11'),
  (26, '경상북도 구미시 대학로 61, 금오공대 푸름관 101호',        '2004-03-02'),
  (27, '경기도 고양시 일산동구 중앙로 1275번길 38-10, 무지개마을 주공아파트 1203동 1502호 (마두동, 정발산역 3번 출구 앞 편의점 옆 건물 뒤편 출입구, 부재 시 경비실에 맡겨 주세요)', '2000-02-29'),
  (28, '서울특별시 강남구 테헤란로 152, 101동 1203호',            '2003-04-12');

-- ---------------------------------------------------------------------
-- 2. 카테고리 (2개로 제한)
-- ---------------------------------------------------------------------
INSERT INTO category (category_id, category_name) VALUES
  (1, '테크·가전'),
  (2, '푸드');

-- ---------------------------------------------------------------------
-- 3. 프로젝트 8개
--    승인된 프로젝트만 project_status 가 있다 (DB CHECK 제약)
--    성공/실패 프로젝트는 아래 후원 금액 합계가 목표 금액 이상/미만이 되도록 맞춰 두었다
-- ---------------------------------------------------------------------
INSERT INTO project (project_id, project_name, project_description, approval_status, reject_reason,
                     project_status, start_date, end_date, target_amount, created_at, user_id, category_id) VALUES
  (1, '접이식 블루투스 키보드',
      '주머니에 들어가는 3단 접이식 키보드. 기기 3대까지 연결',
      'approved', NULL, 'in_progress',
      @today - INTERVAL 10 DAY, @today + INTERVAL 20 DAY, 1000000,
      TIMESTAMP(@today - INTERVAL 12 DAY, '10:00:00'), 2, 1),
  (2, '수제 그래놀라 정기배송',
      '설탕 대신 꿀로 구운 수제 그래놀라를 매주 배송',
      'approved', NULL, 'success',
      @today - INTERVAL 40 DAY, @today - INTERVAL 10 DAY, 300000,
      TIMESTAMP(@today - INTERVAL 42 DAY, '09:30:00'), 2, 2),
  (3, '휴대용 미니 빔프로젝터',
      '손바닥만 한 1080p 빔프로젝터',
      'approved', NULL, 'fail',
      @today - INTERVAL 50 DAY, @today - INTERVAL 20 DAY, 2000000,
      TIMESTAMP(@today - INTERVAL 52 DAY, '14:00:00'), 2, 1),
  (4, '제주 감귤 착즙 주스',
      '제주 노지 감귤 100퍼센트 착즙, 무첨가',
      'approved', NULL, 'in_progress',
      @today - INTERVAL 5 DAY, @today + INTERVAL 25 DAY, 500000,
      TIMESTAMP(@today - INTERVAL 7 DAY, '11:00:00'), 3, 2),
  (5, '스마트 식물 재배기',
      '물과 빛을 알아서 조절하는 실내 식물 재배기',
      'approved', NULL, 'in_progress',
      @today - INTERVAL 25 DAY, @today + INTERVAL 2 DAY, 800000,
      TIMESTAMP(@today - INTERVAL 27 DAY, '16:00:00'), 3, 1),
  (6, '비건 단백질 쿠키',
      '식물성 단백질 12g 이 들어간 비건 쿠키',
      'waiting', NULL, NULL,
      @today, @today + INTERVAL 30 DAY, 400000,
      TIMESTAMP(@today - INTERVAL 2 DAY, '13:00:00'), 3, 2),
  (7, '전통 발효 식초',
      '3년 숙성 전통 현미 식초',
      'reject', '리워드 제공 시기와 원재료 정보가 부족합니다. 보완 후 다시 신청해 주세요.', NULL,
      @today + INTERVAL 5 DAY, @today + INTERVAL 35 DAY, 300000,
      TIMESTAMP(@today - INTERVAL 4 DAY, '15:00:00'), 2, 2),
  (8, '노이즈캔슬링 수면 이어폰',
      '옆으로 누워도 아프지 않은 초소형 수면 이어폰',
      'approved', NULL, 'success',
      @today - INTERVAL 60 DAY, @today - INTERVAL 30 DAY, 500000,
      TIMESTAMP(@today - INTERVAL 62 DAY, '10:30:00'), 3, 1);

-- [추가 테스트 데이터] 프로젝트 9 ~ 30 (상태 · 경계값이 골고루 나오도록)
--   펀딩중     9  키캡 세트      (리워드 1 품절, 리워드 3 한정 1개)
--             10 커피 원두 구독  (이미 목표 320% 달성)
--             11 보조배터리     (진행 중에 목표 정확히 100%)
--             12 무화과 잼      (종료일 = 오늘 → 오늘까지 후원 가능)
--             13 전동 킥보드    (시작일 = 오늘, 후원 0건 = 0%, 고가 리워드)
--             14 수제 초콜릿    (내일 마감, 리워드 3 잔여 1개)
--             15 커피 그라인더  (리워드 5개, 한 사람이 최대 수량 100개 신청)
--   펀딩예정   16 LED 랜턴 (3일 뒤 시작)   17 과일 꾸러미 (내일 시작)  → 후원 불가, 좋아요는 가능
--   자동 마감  18 무선 충전 패드 (어제 종료, 목표 이상 → 조회 시 success)
--   (DB 에는    19 단호박 식혜   (그저께 종료, 목표 미달 → 조회 시 fail)
--   in_progress) 20 스마트 체중계 (어제 종료, 후원 합계 = 목표 정확히 → 조회 시 success, 경계값)
--   마감·성공  21 한과 세트 (리뷰 6개: 별점 1~5 + 내용 없음 + 긴 리뷰)  22 액션캠 (리워드 품절, 리뷰 0개)
--   마감·실패  23 유기농 쌀 (후원 0건)  24 태양광 발전기 (99% 아깝게 실패)
--   승인 대기  25 급식기  26 콤부차 (설명 NULL)  27 제목 정확히 30자  28 종료일이 이미 지남 → 승인하면 실패해야 함
--   승인 거절  29 다이어트 젤리  30 드론 키트
INSERT INTO project (project_id, project_name, project_description, approval_status, reject_reason,
                     project_status, start_date, end_date, target_amount, created_at, user_id, category_id) VALUES
  ( 9, '기계식 키보드 키캡 세트',
       'PBT 이중사출 키캡 풀세트. 영문 · 한글 각인, 체리 프로파일',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 3 DAY, @today + INTERVAL 27 DAY, 500000,
       TIMESTAMP(@today - INTERVAL 5 DAY, '09:00:00'), 13, 1),
  (10, '스페셜티 커피 원두 정기구독',
       '매주 로스팅한 싱글 오리진 원두를 집 앞까지',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 15 DAY, @today + INTERVAL 15 DAY, 200000,
       TIMESTAMP(@today - INTERVAL 17 DAY, '08:00:00'), 13, 2),
  (11, '대용량 보조배터리 20000mAh',
       '노트북까지 충전되는 65W PD 보조배터리',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 7 DAY, @today + INTERVAL 7 DAY, 300000,
       TIMESTAMP(@today - INTERVAL 9 DAY, '13:20:00'), 14, 1),
  (12, '무화과 수제 잼 3종',
       '영암 무화과로 만든 저당 수제 잼 (무화과 · 무화과레몬 · 무화과바닐라)',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 20 DAY, @today, 400000,
       TIMESTAMP(@today - INTERVAL 22 DAY, '17:45:00'), 14, 2),
  (13, '접이식 전동 킥보드',
       '11kg 초경량, 한 번 충전으로 40km 주행',
       'approved', NULL, 'in_progress',
       @today, @today + INTERVAL 45 DAY, 5000000,
       TIMESTAMP(@today - INTERVAL 3 DAY, '10:10:00'), 2, 1),
  (14, '저당 수제 초콜릿',
       '알룰로스로 단맛을 낸 수제 초콜릿',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 1 DAY, @today + INTERVAL 1 DAY, 250000,
       TIMESTAMP(@today - INTERVAL 4 DAY, '15:30:00'), 3, 2),
  (15, '휴대용 커피 그라인더',
       '세라믹 버 내장 핸드 그라인더, 분쇄도 40단계 조절',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 30 DAY, @today + INTERVAL 60 DAY, 1500000,
       TIMESTAMP(@today - INTERVAL 33 DAY, '11:11:00'), 13, 1),
  (16, '캠핑용 LED 랜턴',
       '자석 거치 · 3단 밝기 · 보조배터리 겸용 랜턴',
       'approved', NULL, 'in_progress',
       @today + INTERVAL 3 DAY, @today + INTERVAL 33 DAY, 600000,
       TIMESTAMP(@today - INTERVAL 6 DAY, '19:00:00'), 14, 1),
  (17, '제철 과일 꾸러미',
       '산지에서 바로 보내는 제철 과일 모음',
       'approved', NULL, 'in_progress',
       @today + INTERVAL 1 DAY, @today + INTERVAL 14 DAY, 350000,
       TIMESTAMP(@today - INTERVAL 5 DAY, '07:30:00'), 3, 2),
  (18, '무선 충전 패드 3in1',
       '휴대폰 · 이어폰 · 워치를 한 번에 충전',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 31 DAY, @today - INTERVAL 1 DAY, 400000,
       TIMESTAMP(@today - INTERVAL 33 DAY, '12:00:00'), 14, 1),
  (19, '수제 단호박 식혜',
       '단호박을 듬뿍 넣어 직접 끓인 식혜',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 30 DAY, @today - INTERVAL 2 DAY, 500000,
       TIMESTAMP(@today - INTERVAL 31 DAY, '09:40:00'), 13, 2),
  (20, '스마트 체중계',
       '체지방 · 근육량 측정, 앱 연동 체중계',
       'approved', NULL, 'in_progress',
       @today - INTERVAL 21 DAY, @today - INTERVAL 1 DAY, 240000,
       TIMESTAMP(@today - INTERVAL 23 DAY, '14:50:00'), 2, 1),
  (21, '전통 수제 한과 세트',
       '찹쌀 유과 · 약과 · 정과를 담은 명절 선물 세트',
       'approved', NULL, 'success',
       @today - INTERVAL 70 DAY, @today - INTERVAL 40 DAY, 300000,
       TIMESTAMP(@today - INTERVAL 72 DAY, '10:00:00'), 14, 2),
  (22, '초소형 액션캠',
       '엄지손가락만 한 4K 액션캠, 자석 마운트',
       'approved', NULL, 'success',
       @today - INTERVAL 45 DAY, @today - INTERVAL 15 DAY, 1000000,
       TIMESTAMP(@today - INTERVAL 46 DAY, '16:20:00'), 13, 1),
  (23, '유기농 쌀 10kg',
       '무농약 인증 철원 오대쌀',
       'approved', NULL, 'fail',
       @today - INTERVAL 40 DAY, @today - INTERVAL 10 DAY, 1000000,
       TIMESTAMP(@today - INTERVAL 41 DAY, '08:10:00'), 3, 2),
  (24, '태양광 캠핑 발전기',
       '1000Wh 대용량 휴대용 파워뱅크 + 접이식 태양광 패널',
       'approved', NULL, 'fail',
       @today - INTERVAL 60 DAY, @today - INTERVAL 5 DAY, 2000000,
       TIMESTAMP(@today - INTERVAL 61 DAY, '18:00:00'), 14, 1),
  (25, '반려동물 자동 급식기',
       '정해진 시간에 사료를 주고 앱으로 남은 양 확인',
       'waiting', NULL, NULL,
       @today + INTERVAL 7 DAY, @today + INTERVAL 37 DAY, 700000,
       TIMESTAMP(@today - INTERVAL 1 DAY, '21:00:00'), 14, 1),
  (26, '천연 발효 콤부차',
       NULL,
       'waiting', NULL, NULL,
       @today, @today + INTERVAL 20 DAY, 150000,
       TIMESTAMP(@today - INTERVAL 3 DAY, '11:30:00'), 13, 2),
  (27, '초경량 탄소섬유 노트북 거치대 프로 맥스 한정판 에디션',
       '제목이 정확히 30자인 경계값 테스트용 프로젝트',
       'waiting', NULL, NULL,
       @today + INTERVAL 2 DAY, @today + INTERVAL 32 DAY, 900000,
       TIMESTAMP(@today, '00:05:00'), 2, 1),
  (28, '수제 막걸리 키트',
       '집에서 3일 만에 만드는 막걸리 키트 (승인이 늦어 종료일이 이미 지남)',
       'waiting', NULL, NULL,
       @today - INTERVAL 20 DAY, @today - INTERVAL 1 DAY, 300000,
       TIMESTAMP(@today - INTERVAL 25 DAY, '10:00:00'), 3, 2),
  (29, '다이어트 보조 젤리',
       '먹기만 하면 체지방이 빠지는 젤리',
       'reject', '체지방 감소를 보장하는 과장 광고 표현이 있습니다. 식품 표시 기준에 맞게 수정해 주세요.', NULL,
       @today + INTERVAL 10 DAY, @today + INTERVAL 40 DAY, 500000,
       TIMESTAMP(@today - INTERVAL 6 DAY, '09:15:00'), 14, 2),
  (30, '드론 촬영 키트',
       '입문용 4K 드론 + 예비 배터리 + 가방',
       'reject', '전파인증(KC) 정보가 없습니다. 인증 번호와 제품 사양, 배송 일정, 교환 · 환불 정책을 상세 설명에 추가한 뒤 다시 신청해 주세요. 리워드 구성(드론 단품 / 배터리 포함 세트)의 차이도 명확히 적어 주세요.', NULL,
       @today + INTERVAL 3 DAY, @today + INTERVAL 33 DAY, 3000000,
       TIMESTAMP(@today - INTERVAL 8 DAY, '22:40:00'), 13, 1);

-- ---------------------------------------------------------------------
-- 4. 리워드 16개 (프로젝트마다 2개 이상 + 수량 제한 리워드 1개 이상)
--    reward_amount NULL = 수량 무제한 / 제공 시기 = 펀딩 종료 2주 뒤
--    applied_count 는 0 으로 넣고, 맨 아래에서 실제 후원 건수로 맞춘다
-- ---------------------------------------------------------------------
INSERT INTO reward (reward_id, project_id, reward_name, reward_description, reward_price, reward_amount,
                    applied_count, reward_delivery_date) VALUES
  ( 1, 1, '얼리버드 키보드',        '키보드 1개 (얼리버드 할인)',          39000,    3, 0, @today + INTERVAL 34 DAY),
  ( 2, 1, '키보드 기본',            '키보드 1개',                          49000, NULL, 0, @today + INTERVAL 34 DAY),
  ( 3, 2, '1개월 정기배송',         '그래놀라 500g 4회 배송',              29000, NULL, 0, @today + INTERVAL  4 DAY),
  ( 4, 2, '3개월 정기배송',         '그래놀라 500g 12회 배송',             79000,   20, 0, @today + INTERVAL  4 DAY),
  ( 5, 3, '얼리버드 빔프로젝터',    '빔프로젝터 1대 (얼리버드 할인)',      59000,   50, 0, @today - INTERVAL  6 DAY),
  ( 6, 3, '빔프로젝터 + 거치대',    '빔프로젝터 1대와 삼각 거치대',        69000, NULL, 0, @today - INTERVAL  6 DAY),
  ( 7, 4, '착즙 주스 10병',         '감귤 주스 200ml 10병',                25000, NULL, 0, @today + INTERVAL 39 DAY),
  ( 8, 4, '착즙 주스 30병 세트',    '감귤 주스 200ml 30병 (한정 수량)',    65000,   10, 0, @today + INTERVAL 39 DAY),
  ( 9, 5, '식물 재배기 1대',        '재배기 1대 (한정 수량)',              99000,    2, 0, @today + INTERVAL 16 DAY),
  (10, 5, '식물 재배기 2대 세트',   '재배기 2대',                         189000, NULL, 0, @today + INTERVAL 16 DAY),
  (11, 6, '쿠키 10개입',            '비건 쿠키 10개',                      15000,  100, 0, @today + INTERVAL 44 DAY),
  (12, 6, '쿠키 30개입',            '비건 쿠키 30개',                      39000, NULL, 0, @today + INTERVAL 44 DAY),
  (13, 7, '발효 식초 500ml',        '현미 식초 1병',                       18000,   50, 0, @today + INTERVAL 49 DAY),
  (14, 7, '발효 식초 3병 세트',     '현미 식초 3병',                       49000, NULL, 0, @today + INTERVAL 49 DAY),
  (15, 8, '수면 이어폰',            '이어폰 1세트',                       129000,   30, 0, @today - INTERVAL 16 DAY),
  (16, 8, '수면 이어폰 + 케이스',   '이어폰 1세트와 충전 케이스',          149000, NULL, 0, @today - INTERVAL 16 DAY);

-- [추가 테스트 데이터] 리워드 17 ~ 65
--   제공 시기 NULL(미정) = 27번, 설명 NULL = 35번
--   대표 이미지가 일부러 없는 리워드 = 27 · 35 · 51번 (화면에 '이미지 없음')
INSERT INTO reward (reward_id, project_id, reward_name, reward_description, reward_price, reward_amount,
                    applied_count, reward_delivery_date) VALUES
  (17,  9, '얼리버드 키캡',            '키캡 풀세트 1개 (얼리버드 할인)',          35000,    5, 0, @today + INTERVAL 41 DAY),
  (18,  9, '키캡 + 스위치 세트',       '키캡 풀세트와 리니어 스위치 90개',         59000, NULL, 0, @today + INTERVAL 41 DAY),
  (19,  9, '한정판 아티산 키캡',       '수작업 레진 키캡 (단 1개 한정)',          120000,    1, 0, @today + INTERVAL 41 DAY),
  (20, 10, '원두 200g 1회',            '이번 주 원두 200g 1봉',                    15000, NULL, 0, @today + INTERVAL 29 DAY),
  (21, 10, '원두 200g 4주 구독',       '원두 200g 4회 배송',                       52000,   30, 0, @today + INTERVAL 29 DAY),
  (22, 11, '보조배터리 1개',           '보조배터리 1개와 C to C 케이블',           30000,   20, 0, @today + INTERVAL 21 DAY),
  (23, 11, '보조배터리 2개',           '보조배터리 2개 (아무도 신청하지 않음)',    55000, NULL, 0, @today + INTERVAL 21 DAY),
  (24, 12, '잼 1병',                   '무화과 잼 250g 1병',                       12000, NULL, 0, @today + INTERVAL 14 DAY),
  (25, 12, '잼 3종 선물세트',          '잼 3종 각 1병 + 선물 상자',                33000,   15, 0, @today + INTERVAL 14 DAY),
  (26, 13, '얼리버드 킥보드',          '킥보드 1대 (얼리버드 할인)',              390000,   10, 0, @today + INTERVAL 59 DAY),
  (27, 13, '킥보드 + 헬멧 패키지',     '킥보드 1대와 헬멧 (제공 시기 미정)',      450000, NULL, 0, NULL),
  (28, 14, '초콜릿 6구',               '초콜릿 6개',                               18000,   40, 0, @today + INTERVAL 15 DAY),
  (29, 14, '초콜릿 12구',              '초콜릿 12개',                              32000,   20, 0, @today + INTERVAL 15 DAY),
  (30, 14, '초콜릿 24구 + 선물 포장',  '초콜릿 24개와 선물 포장 (3개 한정)',       60000,    3, 0, @today + INTERVAL 15 DAY),
  (31, 15, '그라인더 블랙',            '그라인더 1개 (블랙)',                      79000,   50, 0, @today + INTERVAL 74 DAY),
  (32, 15, '그라인더 실버',            '그라인더 1개 (실버)',                      79000,   50, 0, @today + INTERVAL 74 DAY),
  (33, 15, '그라인더 + 파우치',        '그라인더 1개와 가죽 파우치',               89000, NULL, 0, @today + INTERVAL 74 DAY),
  (34, 15, '그라인더 2개 세트',        '그라인더 2개 (블랙 + 실버)',              150000,   10, 0, @today + INTERVAL 74 DAY),
  (35, 15, '교체용 필터 묶음',         NULL,                                        5000, NULL, 0, @today + INTERVAL 74 DAY),
  (36, 16, '랜턴 1개',                 'LED 랜턴 1개',                             25000,  100, 0, @today + INTERVAL 47 DAY),
  (37, 16, '랜턴 2개 + 거치대',        'LED 랜턴 2개와 자석 거치대',               48000, NULL, 0, @today + INTERVAL 47 DAY),
  (38, 17, '꾸러미 S',                 '제철 과일 2kg',                            29000, NULL, 0, @today + INTERVAL 28 DAY),
  (39, 17, '꾸러미 L',                 '제철 과일 5kg',                            49000,   30, 0, @today + INTERVAL 28 DAY),
  (40, 18, '충전 패드',                '3in1 충전 패드 1개',                       45000,   30, 0, @today + INTERVAL 13 DAY),
  (41, 18, '충전 패드 + 케이블',       '충전 패드와 1m 케이블 2개',                52000, NULL, 0, @today + INTERVAL 13 DAY),
  (42, 19, '식혜 6병',                 '단호박 식혜 500ml 6병',                    21000,   50, 0, @today + INTERVAL 12 DAY),
  (43, 19, '식혜 12병',                '단호박 식혜 500ml 12병',                   39000, NULL, 0, @today + INTERVAL 12 DAY),
  (44, 20, '체중계',                   '스마트 체중계 1대',                        40000,   20, 0, @today + INTERVAL 13 DAY),
  (45, 20, '체중계 2대',               '스마트 체중계 2대',                        76000, NULL, 0, @today + INTERVAL 13 DAY),
  (46, 21, '한과 소',                  '한과 12개입',                              25000, NULL, 0, @today - INTERVAL 26 DAY),
  (47, 21, '한과 대',                  '한과 30개입 + 보자기 포장',                55000,   30, 0, @today - INTERVAL 26 DAY),
  (48, 22, '액션캠',                   '액션캠 1대 (10개 한정, 품절)',            149000,   10, 0, @today - INTERVAL  1 DAY),
  (49, 22, '액션캠 + 방수케이스',      '액션캠 1대와 방수 케이스',                179000, NULL, 0, @today - INTERVAL  1 DAY),
  (50, 23, '쌀 10kg',                  '오대쌀 10kg',                              45000,  100, 0, @today + INTERVAL  4 DAY),
  (51, 23, '쌀 20kg',                  '오대쌀 20kg',                              85000, NULL, 0, @today + INTERVAL  4 DAY),
  (52, 24, '발전기',                   '파워뱅크 1대',                            330000,    5, 0, @today + INTERVAL  9 DAY),
  (53, 24, '발전기 + 패널',            '파워뱅크 1대와 태양광 패널',              495000, NULL, 0, @today + INTERVAL  9 DAY),
  (54, 25, '급식기',                   '자동 급식기 1대',                          39000,   30, 0, @today + INTERVAL 51 DAY),
  (55, 25, '급식기 + 카메라',          '자동 급식기와 실내 카메라',                69000, NULL, 0, @today + INTERVAL 51 DAY),
  (56, 26, '콤부차 6병',               '콤부차 350ml 6병',                         18000,   50, 0, @today + INTERVAL 34 DAY),
  (57, 26, '콤부차 12병',              '콤부차 350ml 12병',                        33000, NULL, 0, @today + INTERVAL 34 DAY),
  (58, 27, '거치대',                   '노트북 거치대 1개',                        45000,   20, 0, @today + INTERVAL 46 DAY),
  (59, 27, '거치대 + 파우치',          '노트북 거치대와 보관 파우치',              52000, NULL, 0, @today + INTERVAL 46 DAY),
  (60, 28, '막걸리 키트 1세트',        '키트 1세트 (막걸리 2L 분량)',              19000,   40, 0, @today + INTERVAL 13 DAY),
  (61, 28, '막걸리 키트 3세트',        '키트 3세트',                               52000, NULL, 0, @today + INTERVAL 13 DAY),
  (62, 29, '젤리 1박스',               '젤리 30포',                                22000,  100, 0, @today + INTERVAL 54 DAY),
  (63, 29, '젤리 3박스',               '젤리 90포',                                60000, NULL, 0, @today + INTERVAL 54 DAY),
  (64, 30, '드론 단품',                '드론 1대',                                299000,   10, 0, @today + INTERVAL 47 DAY),
  (65, 30, '드론 + 배터리 세트',       '드론 1대와 예비 배터리 2개, 가방',        349000, NULL, 0, @today + INTERVAL 47 DAY);

-- ---------------------------------------------------------------------
-- 5. 후원 17건 (PK = 서포터 + 프로젝트 → 프로젝트당 1회, quantity = 신청 수량)
--    후원 금액 = 리워드 가격 x 신청 수량
--    maker01 의 프로젝트 1·2·3 모두 실제 후원 기록이 있다 (MyPage · 펀딩 현황 시연용)
--    2번: 79,000 x 4 + 29,000 = 345,000 ≥ 목표 300,000 → 성공
--    3번: 59,000 x 2 + 69,000 = 187,000 < 목표 2,000,000 → 실패 (sup01 도 후원 → 리뷰 실패 시연)
--    4번: sup02 가 리워드 2(reward_id 8)를 2개 신청 = 130,000 (여러 개 신청 예시)
--    8번: 129,000 x 2 + 149,000 x 2 = 556,000 ≥ 목표 500,000 → 성공
-- ---------------------------------------------------------------------
INSERT INTO funding (user_id, project_id, reward_id, quantity, funded_date) VALUES
  ( 5, 1,  1, 1, TIMESTAMP(@today - INTERVAL  8 DAY, '10:12:00')),
  ( 6, 1,  1, 1, TIMESTAMP(@today - INTERVAL  6 DAY, '21:40:00')),
  ( 7, 1,  2, 1, TIMESTAMP(@today - INTERVAL  3 DAY, '09:05:00')),
  ( 4, 2,  4, 1, TIMESTAMP(@today - INTERVAL 35 DAY, '08:20:00')),
  ( 5, 2,  4, 1, TIMESTAMP(@today - INTERVAL 33 DAY, '12:45:00')),
  ( 6, 2,  3, 1, TIMESTAMP(@today - INTERVAL 30 DAY, '19:10:00')),
  ( 8, 2,  4, 1, TIMESTAMP(@today - INTERVAL 25 DAY, '22:30:00')),
  ( 9, 2,  4, 1, TIMESTAMP(@today - INTERVAL 15 DAY, '07:55:00')),
  ( 4, 3,  5, 1, TIMESTAMP(@today - INTERVAL 48 DAY, '13:30:00')),
  ( 7, 3,  5, 1, TIMESTAMP(@today - INTERVAL 45 DAY, '11:00:00')),
  (10, 3,  6, 1, TIMESTAMP(@today - INTERVAL 30 DAY, '17:25:00')),
  ( 5, 4,  8, 2, TIMESTAMP(@today - INTERVAL  2 DAY, '13:15:00')),
  (11, 5, 10, 1, TIMESTAMP(@today - INTERVAL 10 DAY, '20:00:00')),
  ( 4, 8, 15, 1, TIMESTAMP(@today - INTERVAL 55 DAY, '09:00:00')),
  ( 6, 8, 16, 1, TIMESTAMP(@today - INTERVAL 50 DAY, '14:30:00')),
  ( 7, 8, 15, 1, TIMESTAMP(@today - INTERVAL 45 DAY, '18:40:00')),
  (10, 8, 16, 1, TIMESTAMP(@today - INTERVAL 40 DAY, '23:10:00'));

-- [추가 테스트 데이터] 후원 (프로젝트 9 ~ 24)
--    9번: 35,000 x 5 + 59,000                         =   234,000 / 500,000   (47%, 리워드 1 품절 5/5)
--   10번: 15,000 x 15 + 52,000 x 8                    =   641,000 / 200,000   (320%)
--   11번: 30,000 x 10                                 =   300,000 / 300,000   (진행 중 정확히 100%)
--   12번: 33,000 x 4 + 12,000 x 2                     =   156,000 / 400,000   (오늘 마감, 오늘 아침 후원 1건)
--   14번: 18,000 x 2 + 32,000 x 2 + 60,000 x 2        =   220,000 / 250,000   (리워드 3 잔여 1개)
--   15번: 79,000 + 89,000 + 150,000 + 5,000 x 100     =   818,000 / 1,500,000 (longid0010 이 최대 수량 100개)
--   18번: 45,000 x 6 + 52,000 x 3                     =   426,000 / 400,000   → 자동 마감 시 success
--   19번: 21,000 + 39,000 x 2                         =    99,000 / 500,000   → 자동 마감 시 fail
--   20번: 40,000 x 6                                  =   240,000 / 240,000   → 자동 마감 시 success (경계값)
--   21번: 25,000 x 5 + 55,000 x 5                     =   400,000 / 300,000   (성공)
--   22번: 149,000 x 10 + 179,000                      = 1,669,000 / 1,000,000 (성공, 리워드 1 품절)
--   24번: 330,000 x 3 + 495,000 x 2                   = 1,980,000 / 2,000,000 (99% 실패)
--   sup01 은 10번(펀딩중 → 취소 테스트)과 21번(성공 · 리뷰 미작성 → 리뷰 테스트)에도 후원
INSERT INTO funding (user_id, project_id, reward_id, quantity, funded_date) VALUES
  (16,  9, 17,   2, TIMESTAMP(@today - INTERVAL  3 DAY, '09:10:00')),
  (17,  9, 17,   1, TIMESTAMP(@today - INTERVAL  3 DAY, '09:10:30')),
  (18,  9, 17,   2, TIMESTAMP(@today - INTERVAL  2 DAY, '22:00:00')),
  (19,  9, 18,   1, TIMESTAMP(@today - INTERVAL  1 DAY, '12:00:00')),
  (16, 10, 20,  10, TIMESTAMP(@today - INTERVAL 14 DAY, '07:30:00')),
  (17, 10, 21,   2, TIMESTAMP(@today - INTERVAL 12 DAY, '13:00:00')),
  (20, 10, 21,   1, TIMESTAMP(@today - INTERVAL 10 DAY, '18:20:00')),
  (21, 10, 20,   4, TIMESTAMP(@today - INTERVAL  7 DAY, '23:59:00')),
  (22, 10, 21,   3, TIMESTAMP(@today - INTERVAL  5 DAY, '06:00:00')),
  ( 4, 10, 20,   1, TIMESTAMP(@today - INTERVAL  2 DAY, '20:10:00')),
  (23, 10, 21,   2, TIMESTAMP(@today - INTERVAL  1 DAY, '10:45:00')),
  (16, 11, 22,   4, TIMESTAMP(@today - INTERVAL  6 DAY, '11:00:00')),
  (25, 11, 22,   2, TIMESTAMP(@today - INTERVAL  4 DAY, '15:15:00')),
  (24, 11, 22,   4, TIMESTAMP(@today - INTERVAL  1 DAY, '21:30:00')),
  (17, 12, 25,   1, TIMESTAMP(@today - INTERVAL 18 DAY, '09:00:00')),
  (18, 12, 24,   2, TIMESTAMP(@today - INTERVAL  9 DAY, '14:40:00')),
  (27, 12, 25,   3, TIMESTAMP(@today,                   '08:30:00')),
  (19, 14, 28,   1, TIMESTAMP(@today - INTERVAL  1 DAY, '10:00:00')),
  (20, 14, 29,   2, TIMESTAMP(@today - INTERVAL  1 DAY, '11:00:00')),
  (21, 14, 30,   2, TIMESTAMP(@today - INTERVAL  1 DAY, '18:00:00')),
  (22, 14, 28,   1, TIMESTAMP(@today,                   '07:00:00')),
  (23, 15, 31,   1, TIMESTAMP(@today - INTERVAL 28 DAY, '10:00:00')),
  (24, 15, 33,   1, TIMESTAMP(@today - INTERVAL 20 DAY, '16:30:00')),
  (25, 15, 34,   1, TIMESTAMP(@today - INTERVAL 11 DAY, '19:00:00')),
  (27, 15, 35, 100, TIMESTAMP(@today - INTERVAL  4 DAY, '02:15:00')),
  (16, 18, 40,   2, TIMESTAMP(@today - INTERVAL 30 DAY, '09:00:00')),
  (17, 18, 41,   2, TIMESTAMP(@today - INTERVAL 25 DAY, '12:30:00')),
  (18, 18, 40,   3, TIMESTAMP(@today - INTERVAL 15 DAY, '17:00:00')),
  (20, 18, 41,   1, TIMESTAMP(@today - INTERVAL  8 DAY, '20:00:00')),
  (21, 18, 40,   1, TIMESTAMP(@today - INTERVAL  2 DAY, '23:30:00')),
  (22, 19, 42,   1, TIMESTAMP(@today - INTERVAL 20 DAY, '08:00:00')),
  (23, 19, 43,   2, TIMESTAMP(@today - INTERVAL  9 DAY, '13:10:00')),
  (24, 20, 44,   2, TIMESTAMP(@today - INTERVAL 19 DAY, '10:00:00')),
  (25, 20, 44,   2, TIMESTAMP(@today - INTERVAL 12 DAY, '11:00:00')),
  (27, 20, 44,   2, TIMESTAMP(@today - INTERVAL  3 DAY, '12:00:00')),
  ( 4, 21, 47,   1, TIMESTAMP(@today - INTERVAL 68 DAY, '09:00:00')),
  (16, 21, 46,   2, TIMESTAMP(@today - INTERVAL 65 DAY, '10:00:00')),
  (17, 21, 47,   1, TIMESTAMP(@today - INTERVAL 60 DAY, '11:00:00')),
  (18, 21, 46,   1, TIMESTAMP(@today - INTERVAL 58 DAY, '12:00:00')),
  (19, 21, 47,   2, TIMESTAMP(@today - INTERVAL 55 DAY, '13:00:00')),
  (20, 21, 46,   1, TIMESTAMP(@today - INTERVAL 50 DAY, '14:00:00')),
  (21, 21, 47,   1, TIMESTAMP(@today - INTERVAL 45 DAY, '15:00:00')),
  (22, 21, 46,   1, TIMESTAMP(@today - INTERVAL 41 DAY, '16:00:00')),
  (23, 22, 48,   4, TIMESTAMP(@today - INTERVAL 44 DAY, '10:00:00')),
  (24, 22, 48,   3, TIMESTAMP(@today - INTERVAL 40 DAY, '10:00:01')),
  (25, 22, 48,   3, TIMESTAMP(@today - INTERVAL 30 DAY, '21:00:00')),
  (27, 22, 49,   1, TIMESTAMP(@today - INTERVAL 16 DAY, '22:00:00')),
  (16, 24, 52,   1, TIMESTAMP(@today - INTERVAL 58 DAY, '09:30:00')),
  (18, 24, 53,   2, TIMESTAMP(@today - INTERVAL 40 DAY, '14:00:00')),
  (19, 24, 52,   2, TIMESTAMP(@today - INTERVAL  6 DAY, '23:50:00'));

-- 리워드별 신청 수량(applied_count)을 실제 신청 수량의 합과 맞춘다
-- (WHERE 를 붙인 이유: Workbench 의 Safe Update 모드에서도 실행되도록)
UPDATE reward r
   SET r.applied_count = (SELECT COALESCE(SUM(f.quantity), 0) FROM funding f WHERE f.reward_id = r.reward_id)
 WHERE r.reward_id > 0;

-- ---------------------------------------------------------------------
-- 6. 좋아요 12건 ('좋아요순 정렬' 시연용)
-- ---------------------------------------------------------------------
INSERT INTO project_like (project_id, user_id) VALUES
  (1,  4), (1,  5), (1,  8),
  (2,  4), (2,  6),
  (4,  4), (4,  7), (4,  9),
  (5,  5), (5, 10),
  (8,  6), (8, 11);

-- [추가 테스트 데이터] 좋아요 (승인된 프로젝트에만. 펀딩예정 · 마감 프로젝트 포함, 동점 포함)
--   10번 8개(최다) · 21번 6개 · 9번 = 15번 5개(동점) · 11번 = 14번 = 16번 3개(동점) · 19번 · 23번 0개
INSERT INTO project_like (project_id, user_id) VALUES
  ( 9, 16), ( 9, 17), ( 9, 18), ( 9, 19), ( 9, 20),
  (10,  4), (10,  5), (10, 16), (10, 21), (10, 22), (10, 23), (10, 24), (10, 25),
  (11, 16), (11, 24), (11, 25),
  (12, 17),
  (13,  6), (13,  7),
  (14, 19), (14, 20), (14, 21),
  (15, 23), (15, 24), (15, 25), (15, 27), (15, 28),
  (16, 16), (16, 17), (16, 18),
  (17, 22),
  (18, 16), (18, 17),
  (20, 24),
  (21,  4), (21, 16), (21, 17), (21, 18), (21, 19), (21, 20),
  (22, 23),
  (24, 18);

-- ---------------------------------------------------------------------
-- 7. 리뷰 5건 (마감 + 성공한 프로젝트에 후원한 서포터만)
--    sup01(4번)은 2번 프로젝트에 후원했지만 아직 리뷰가 없다 → 시연에서 작성
-- ---------------------------------------------------------------------
INSERT INTO review (review_id, user_id, project_id, rating, review_content, review_at) VALUES
  (1,  5, 2, 5, '매일 아침 잘 먹고 있어요. 견과류가 넉넉해서 좋아요.',  TIMESTAMP(@today - INTERVAL  8 DAY, '08:30:00')),
  (2,  6, 2, 4, '맛은 좋은데 배송 상자가 조금 찌그러져 왔어요.',        TIMESTAMP(@today - INTERVAL  6 DAY, '20:15:00')),
  (3,  6, 8, 5, '옆으로 누워 자도 귀가 아프지 않아서 만족합니다.',      TIMESTAMP(@today - INTERVAL 25 DAY, '23:00:00')),
  (4,  7, 8, 4, '노이즈캔슬링 성능이 기대 이상이에요.',                 TIMESTAMP(@today - INTERVAL 22 DAY, '07:40:00')),
  (5, 10, 8, 3, '케이스가 생각보다 커요. 소리는 괜찮습니다.',           TIMESTAMP(@today - INTERVAL 20 DAY, '12:10:00'));

-- [추가 테스트 데이터] 21번(한과 세트) 리뷰 6개: 별점 1~5 모두, 내용 없음(NULL), 아주 짧은 리뷰, 긴 리뷰
--   21번에 후원한 sup01 · sup15 는 아직 리뷰가 없다 → 리뷰 작성 테스트
--   22번(액션캠)은 성공했지만 리뷰 0개 → 빈 리뷰 목록 확인
INSERT INTO review (review_id, user_id, project_id, rating, review_content, review_at) VALUES
  ( 6, 16, 21, 5, '포장이 고급스러워서 명절 선물로 딱이었어요. 부모님이 정말 좋아하셨습니다.',
       TIMESTAMP(@today - INTERVAL 35 DAY, '10:00:00')),
  ( 7, 17, 21, 1, '배송이 일주일 넘게 늦었고 약과 일부가 부서져서 왔어요. 실망입니다.',
       TIMESTAMP(@today - INTERVAL 33 DAY, '19:20:00')),
  ( 8, 18, 21, 3, NULL,
       TIMESTAMP(@today - INTERVAL 30 DAY, '08:45:00')),
  ( 9, 19, 21, 2, '맛은 평범했어요. 가격 대비 양이 적은 편입니다.',
       TIMESTAMP(@today - INTERVAL 28 DAY, '22:10:00')),
  (10, 20, 21, 4, '펀딩 오픈 소식을 듣고 바로 대 사이즈로 신청했습니다. 유과는 바삭하고 너무 달지 않아서 어른들이 특히 좋아하셨고, 약과는 겉은 쫀득하고 속은 촉촉해서 시중 제품보다 확실히 맛있었어요. 정과는 처음 먹어 봤는데 생강 향이 은은하게 나서 차와 잘 어울렸습니다. 다만 보자기 포장이 생각보다 얇아서 선물용으로는 조금 아쉬웠고, 배송 안내 문자가 출발 당일에야 와서 언제 오는지 몰라 답답했어요. 그래도 맛과 구성은 만족스러워서 다음 명절에도 펀딩이 열리면 다시 참여할 생각입니다. 별 하나는 포장과 배송 안내 때문에 뺐어요.',
       TIMESTAMP(@today - INTERVAL 20 DAY, '14:00:00')),
  (11, 21, 21, 5, '굿',
       TIMESTAMP(@today - INTERVAL  2 DAY, '09:05:00'));
