-- =====================================================================
-- Roommate 시연용 데이터 (기존 데이터를 모두 지우고 새로 넣음)
--
-- 사용법
--   1) 프로그램을 먼저 종료한다. (켜 둔 채로 실행하면 프로그램이 이전 데이터로 다시 덮어씀)
--   2) 아래 @d (시연 날짜)를 확인한 뒤 이 파일을 실행한다.
--      cmd : mysql -u root -p < demo_data.sql
--   3) 프로그램을 실행한다.
--
-- 시연 날짜 설정
--   - 시연 당일(11/30)에 실행할 때 : set @d = '2026-11-30';   (기본값)
--   - 리허설 등 다른 날 실행할 때   : set @d = curdate();
--     → 모든 날짜가 @d 기준으로 계산되므로, 실행한 날짜 기준으로 시연 당일과 같은 화면이 나온다.
--   ※ 소진 예측의 D-day는 컴퓨터의 "오늘" 기준이므로, @d와 실제 날짜가 같아야 아래 결과가 그대로 나온다.
--
-- 시연 당일(@d) 기준으로 나오는 화면
--   [시작 시 소진 임박 알림]  주방세제 D+1 (예상일 지남) → 김준현 / 휴지 D-2 → 정우련
--   [소진 예측]
--     주방세제 : 예상일 지남 (D+1)                        → 빨간색
--     휴지     : D-2 소진 임박                             → 빨간색
--     샴푸     : 단순 평균 D-17 / 가중 이동평균 D-11 (여유)  → 소비가 빨라지는 패턴, 두 예측 차이 6일
--     세제     : D-22 여유 (30일 주기로 일정)
--     치약     : 기록 부족 (1건)                           → AI 입력으로 1건 추가하면 예측 가능해짐
--   [구매 담당자 추천]  주방세제 김준현 / 휴지 정우련 / 샴푸 김준현 / 세제 정우련 / 치약 김준현
--   [정산] 10월 이전 기록은 정산 완료(10/31), 11월 기록 8건(95,700원)이 미정산
--     1인 부담 23,925원 → 김준현 → 한동규 13,575원 / 정우련 → 김재우 10,425원 / 김준현 → 김재우 450원 (3건)
-- =====================================================================

use roommate;

set @d = curdate();         -- 시연 날짜
set @s = date_sub(@d, interval 30 day);   -- 지난 정산일 (10/31)

-- 기존 데이터 삭제 (id도 1부터 다시 시작)
truncate table purchase;
truncate table item;
truncate table member;

-- 룸메이트 (등록 순서 = 구매 담당 순번)
insert into member(name) values ('김재우'), ('김준현'), ('정우련'), ('한동규');

-- 공동 생필품
insert into item(name) values ('휴지'), ('세제'), ('샴푸'), ('주방세제'), ('치약');

-- 구매 기록 ----------------------------------------------------------
-- settled_date 가 있으면 정산 완료, null 이면 미정산

-- 휴지 : 12~13일 주기 → 시연일 기준 D-2 (소진 임박)
insert into purchase(item_name, buyer, cost, purchase_date, settled_date) values
('휴지', '김재우', 12900, date_sub(@d, interval 47 day), @s),
('휴지', '한동규', 12900, date_sub(@d, interval 34 day), @s),
('휴지', '정우련', 13500, date_sub(@d, interval 22 day), null),
('휴지', '김재우', 13500, date_sub(@d, interval 10 day), null);

-- 주방세제 : 18~20일 주기 → 시연일 기준 하루 지남 (D+1)
insert into purchase(item_name, buyer, cost, purchase_date, settled_date) values
('주방세제', '김준현', 4500, date_sub(@d, interval 58 day), @s),
('주방세제', '한동규', 4800, date_sub(@d, interval 38 day), @s),
('주방세제', '김재우', 4800, date_sub(@d, interval 20 day), null);

-- 샴푸 : 간격이 42 → 28 → 14 → 7일로 짧아짐 (소비 증가)
--        단순 평균 23일 vs 가중 이동평균 17일 → 두 예측 결과 차이가 크게 보임
insert into purchase(item_name, buyer, cost, purchase_date, settled_date) values
('샴푸', '정우련', 15800, date_sub(@d, interval 97 day), @s),
('샴푸', '김재우', 15800, date_sub(@d, interval 55 day), @s),
('샴푸', '한동규', 16500, date_sub(@d, interval 27 day), null),
('샴푸', '김재우', 16500, date_sub(@d, interval 13 day), null),
('샴푸', '한동규', 16500, date_sub(@d, interval 6 day), null);

-- 세제 : 30일 주기로 일정 → 여유
insert into purchase(item_name, buyer, cost, purchase_date, settled_date) values
('세제', '김준현', 9900, date_sub(@d, interval 98 day), @s),
('세제', '정우련', 9900, date_sub(@d, interval 68 day), @s),
('세제', '한동규', 9900, date_sub(@d, interval 38 day), @s),
('세제', '김준현', 9900, date_sub(@d, interval 8 day), null);

-- 치약 : 기록 1건 → 예측 불가 (AI 입력 시연용)
insert into purchase(item_name, buyer, cost, purchase_date, settled_date) values
('치약', '한동규', 4500, date_sub(@d, interval 15 day), null);

-- 확인
select name as 룸메이트 from member order by id;
select item_name as 품목, buyer as 구매자, cost as 금액, purchase_date as 구매일,
       ifnull(settled_date, '미정산') as 정산
from purchase order by purchase_date;
