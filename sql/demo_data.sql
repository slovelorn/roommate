-- =====================================================================
-- Roommate 시연용 데이터 (최종 버전, 2026.12.05)
-- 기존 데이터를 모두 지우고 새로 넣는다.
--
-- 사용법
--   1) 프로그램을 먼저 종료한다. (켜 둔 채로 실행하면 프로그램이 이전 데이터로 다시 덮어씀)
--   2) MySQL 8.0 Command Line Client를 열고 비밀번호를 입력한 뒤, mysql> 에서 아래 두 줄을 입력한다.
--        charset utf8mb4
--        source C:/경로/ROOMMATE/sql/demo_data.sql
--      (경로의 \ 는 / 로 쓴다. charset을 빼면 한글이 들어간 줄에서 ERROR 1366이 난다)
--   3) 마지막에 확인 표가 출력되면 프로그램을 실행한다.
--
-- 기준 날짜
--   - 모든 날짜는 @d(기본값: 실행한 날)를 기준으로 계산하므로, 언제 실행해도 아래와 같은 화면이 나온다.
--   - 날짜를 고정하고 싶을 때 : set @d = '2026-12-05';
--   ※ 소진 예측의 D-day는 컴퓨터의 "오늘" 기준이므로, @d와 실제 날짜가 같아야 아래 결과가 그대로 나온다.
--
-- 들어가는 데이터 : 룸메이트 4명, 품목 6개(카테고리·즐겨찾기 지정), 구매 기록 21건
--
-- 기준일(@d)에 나오는 화면
--   [시작 시 소진 임박 알림]  주방세제 D+1 (예상일 지남) → 김준현 / 휴지 D-2 → 정우련
--   [룸메이트·품목]  ★휴지 [생필품] · ★주방세제 [주방] · 세제 [세탁] · 샴푸·치약 [욕실] · 라면 [식품·간식]
--   [구매 기록]
--     즐겨찾기 버튼 : 휴지, 주방세제 (누르면 마지막 구매 금액·참여자가 채워짐)
--     기본 화면은 미정산 10건만 표시, "정산 완료 기록도 보기" 체크 시 정산 완료 11건이 회색으로 함께 표시
--   [소진 예측]
--     주방세제 : 예상일 지남 (D+1)                                → 빨간색
--     휴지     : D-2 소진 임박                                     → 빨간색
--     샴푸     : 단순 평균 D-17 / 가중 이동평균 D-11 (여유)          → 소비가 빨라지는 패턴, 두 예측 차이 6일
--     라면     : 단순 평균 D-16 / 가중 이동평균 D-14 (여유)
--     세제     : D-22 여유 (30일 주기로 일정)
--     치약     : 기록 부족 (1건)                                   → AI 입력으로 1건 추가하면 예측 가능해짐
--   [구매 담당자 추천]  주방세제 김준현 / 휴지 정우련 / 샴푸 김재우 / 라면 김준현 / 세제 김준현 / 치약 정우련
--     샴푸는 사용하는 김재우·한동규 중에서, 라면은 김준현·정우련 중에서만 추천
--   [정산] 미정산 10건(113,490원)
--     구매별 참여자 : 샴푸는 김재우·한동규, 라면은 김준현·정우련만 나눠 냄 (나머지는 전원)
--     1/N 나머지   : 주방세제 4,790원 ÷ 4명 → 남는 2원은 구매자 김재우가 부담
--     부담할 금액  : 김재우 36,299원 / 김준현 20,447원 / 정우련 20,447원 / 한동규 36,297원
--     송금 3건     : 김준현 → 정우련 1,647원 / 김재우 → 한동규 1,203원 / 김재우 → 정우련 306원
--   [지난 정산 회차]  2회차 (기준일 30일 전) 8건 78,600원 / 1회차 (기준일 60일 전) 3건 35,600원
-- =====================================================================

use roommate;

set @d  = curdate();                       -- 기준 날짜 (실행한 날, 고정하려면 '2026-12-05' 형식)
set @s1 = date_sub(@d, interval 60 day);   -- 1회차 정산일 (기준일 60일 전)
set @s2 = date_sub(@d, interval 30 day);   -- 2회차 정산일 (기준일 30일 전)

-- 기존 데이터 삭제 (id도 1부터 다시 시작)
truncate table purchase;
truncate table item;
truncate table member;

-- 룸메이트 (등록 순서 = 구매 담당 순번)
insert into member(name) values ('김재우'), ('김준현'), ('정우련'), ('한동규');

-- 공동 생필품 (카테고리, 즐겨찾기)
insert into item(name, category, favorite) values
('휴지',     '생필품',    true),
('주방세제', '주방',      true),
('세제',     '세탁',      false),
('샴푸',     '욕실',      false),
('치약',     '욕실',      false),
('라면',     '식품·간식', false);

-- 구매 기록 ----------------------------------------------------------
-- participants : 금액을 나눠 낼 사람 (null = 전원)
-- settled_date : 정산 완료일 (null = 미정산)

-- 휴지 : 12~13일 주기 → 기준일 D-2 (소진 임박), 전원 사용
insert into purchase(item_name, buyer, cost, purchase_date, participants, settled_date) values
('휴지', '김재우', 12900, date_sub(@d, interval 47 day), null, @s2),
('휴지', '한동규', 12900, date_sub(@d, interval 34 day), null, @s2),
('휴지', '정우련', 13500, date_sub(@d, interval 22 day), null, null),
('휴지', '김재우', 13500, date_sub(@d, interval 10 day), null, null);

-- 주방세제 : 18~20일 주기 → 기준일 하루 지남 (D+1), 전원 사용
--            마지막 4,790원은 4명이 나누면 2원이 남음 → 구매자(김재우)가 부담
insert into purchase(item_name, buyer, cost, purchase_date, participants, settled_date) values
('주방세제', '김준현', 4500, date_sub(@d, interval 58 day), null, @s2),
('주방세제', '한동규', 4800, date_sub(@d, interval 38 day), null, @s2),
('주방세제', '김재우', 4790, date_sub(@d, interval 20 day), null, null);

-- 샴푸 : 김재우·한동규 둘만 사용, 구매 간격이 42 → 28 → 14 → 7일로 짧아짐 (소비 증가)
--        단순 평균 vs 가중 이동평균 예측 차이가 크게 보임
insert into purchase(item_name, buyer, cost, purchase_date, participants, settled_date) values
('샴푸', '한동규', 15800, date_sub(@d, interval 97 day), '김재우,한동규', @s1),
('샴푸', '김재우', 15800, date_sub(@d, interval 55 day), '김재우,한동규', @s2),
('샴푸', '한동규', 16500, date_sub(@d, interval 27 day), '김재우,한동규', null),
('샴푸', '김재우', 16500, date_sub(@d, interval 13 day), '김재우,한동규', null),
('샴푸', '한동규', 16500, date_sub(@d, interval 6 day),  '김재우,한동규', null);

-- 세제 : 30일 주기로 일정 → 여유, 전원 사용
insert into purchase(item_name, buyer, cost, purchase_date, participants, settled_date) values
('세제', '김준현', 9900, date_sub(@d, interval 98 day), null, @s1),
('세제', '정우련', 9900, date_sub(@d, interval 68 day), null, @s1),
('세제', '한동규', 9900, date_sub(@d, interval 38 day), null, @s2),
('세제', '김준현', 9900, date_sub(@d, interval 8 day),  null, null);

-- 라면 : 김준현·정우련 둘만 먹음, 최근 자주 삼 → 여유
insert into purchase(item_name, buyer, cost, purchase_date, participants, settled_date) values
('라면', '김준현', 8900, date_sub(@d, interval 51 day), '김준현,정우련', @s2),
('라면', '정우련', 8900, date_sub(@d, interval 31 day), '김준현,정우련', @s2),
('라면', '김준현', 8900, date_sub(@d, interval 11 day), '김준현,정우련', null),
('라면', '정우련', 8900, date_sub(@d, interval 1 day),  '김준현,정우련', null);

-- 치약 : 기록 1건 → 예측 불가 (AI 입력 체험용), 전원 사용
insert into purchase(item_name, buyer, cost, purchase_date, participants, settled_date) values
('치약', '한동규', 4500, date_sub(@d, interval 15 day), null, null);

-- 확인
select name as 룸메이트 from member order by id;
select name as 품목, category as 카테고리, if(favorite, '★', '') as 즐겨찾기 from item order by id;
select item_name as 품목, buyer as 구매자, cost as 금액, purchase_date as 구매일,
       ifnull(participants, '전원') as 참여자, ifnull(settled_date, '미정산') as 정산
from purchase order by purchase_date;