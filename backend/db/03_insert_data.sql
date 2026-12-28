-- 팀플랜 개발용 가상 데이터
-- 1) 팀 1·2와 사람 1~6, 업무 1~9: 지금 백엔드 임시 저장소(ArrayList)의 처음 데이터와 같은 값입니다
-- 2) 팀 3, 사람 7, 업무 10~15, 댓글: 권한표(prd 7.1)와 떠난 팀원·탈퇴 규칙을 확인하려고 더한 데이터입니다
-- 마감일은 실행한 날(KST) 기준, 시각은 UTC로 넣습니다(erd 2장). 빈 테이블에 한 번 실행합니다
-- 활성 계정 비밀번호는 모두 teamplan1234! (BCrypt, 개발용)
USE teamplan_dev;

SET @now   = UTC_TIMESTAMP(6);
SET @today = DATE(UTC_TIMESTAMP() + INTERVAL 9 HOUR);
SET @pw    = '$2a$10$aoV/m3uQ1gK3kMugM88rreHgOPkNJgQdo.c8w6aqJEqktTTmbP.BG';

START TRANSACTION;

-- ---------------------------------------------------------------- users
INSERT INTO users (id, email, password_hash, name, agreed_at, last_seen_at, withdrawn_at, created_at) VALUES
  (1, 'minji@example.com',   @pw, '김민지', @now - INTERVAL 40 DAY, @now - INTERVAL 1 HOUR, NULL, @now - INTERVAL 40 DAY),
  (2, 'junho@example.com',   @pw, '박준호', @now - INTERVAL 39 DAY, @now - INTERVAL 2 DAY,  NULL, @now - INTERVAL 39 DAY),
  (3, 'seoyeon@example.com', @pw, '이서연', @now - INTERVAL 38 DAY, NULL,                   NULL, @now - INTERVAL 38 DAY),
  (4, 'doyun@example.com',   @pw, '최도윤', @now - INTERVAL 37 DAY, NULL,                   NULL, @now - INTERVAL 37 DAY),
  (5, 'jiwoo@example.com',   @pw, '한지우', @now - INTERVAL 36 DAY, NULL,                   NULL, @now - INTERVAL 36 DAY),
  (6, 'haneul@example.com',  @pw, '정하늘', @now - INTERVAL 30 DAY, NULL,                   NULL, @now - INTERVAL 30 DAY),
  -- 7: 탈퇴한 사용자. 개인정보는 비우고 행은 남김(R-A4) → "(탈퇴한 사용자)"로 표시
  (7, NULL, NULL, NULL,                                  @now - INTERVAL 25 DAY, NULL,                   @now - INTERVAL 3 DAY, @now - INTERVAL 25 DAY);

-- ---------------------------------------------------------------- team
INSERT INTO team (id, name, description, color, invite_code, created_at) VALUES
  (1, '캡스톤 3조',       '졸업 작품 팀',          'BLUE',  '7KQ2M9XA', @now - INTERVAL 30 DAY),
  (2, '웹프로그래밍 2팀', '',                      'PINK',  'P4MW2HQD', @now - INTERVAL 20 DAY),
  (3, '알고리즘 스터디',  '권한·탈퇴 규칙 확인용', 'GREEN', 'XR8T3VNE', @now - INTERVAL 15 DAY);

-- ---------------------------------------------------------------- team_member
INSERT INTO team_member (id, team_id, user_id, role, joined_at, left_at) VALUES
  -- 캡스톤 3조: 김민지(팀장), 박준호, 이서연, 최도윤, 한지우(떠남)
  (1, 1, 1, 'LEADER', @now - INTERVAL 30 DAY, NULL),
  (2, 1, 2, 'MEMBER', @now - INTERVAL 29 DAY, NULL),
  (3, 1, 3, 'MEMBER', @now - INTERVAL 28 DAY, NULL),
  (4, 1, 4, 'MEMBER', @now - INTERVAL 27 DAY, NULL),
  (5, 1, 5, 'MEMBER', @now - INTERVAL 26 DAY, @now - INTERVAL 5 DAY),
  -- 웹프로그래밍 2팀: 정하늘(팀장), 김민지(팀원)
  (6, 2, 6, 'LEADER', @now - INTERVAL 20 DAY, NULL),
  (7, 2, 1, 'MEMBER', @now - INTERVAL 19 DAY, NULL),
  -- 알고리즘 스터디: 김민지는 팀원이 아님(접근하면 404)
  (8,  3, 3, 'LEADER', @now - INTERVAL 15 DAY, NULL),                   -- 이서연 팀장
  (9,  3, 4, 'MEMBER', @now - INTERVAL 14 DAY, NULL),                   -- 최도윤
  (10, 3, 6, 'MEMBER', @now - INTERVAL 13 DAY, NULL),                   -- 정하늘
  (11, 3, 7, 'MEMBER', @now - INTERVAL 12 DAY, @now - INTERVAL 3 DAY),  -- 탈퇴한 사용자(탈퇴하면서 떠남)
  (12, 3, 2, 'MEMBER', @now - INTERVAL 2 DAY,  NULL);                   -- 박준호: 떠났다가 다시 참여(같은 행을 되살림, D-1)

-- ---------------------------------------------------------------- task
INSERT INTO task (id, team_id, title, description, due_date, status, assignee_id, creator_id, created_at,
                  lock_holder_id, lock_token, lock_expires_at) VALUES
  -- 캡스톤 3조 (백엔드 처음 데이터와 같음)
  (1, 1, '요구사항 정리',     '', @today - INTERVAL 2 DAY,  'DOING', 2,    1, @now - INTERVAL 10 DAY, NULL, NULL, NULL),
  (2, 1, '발표 자료 초안',    '', @today,                   'TODO',  1,    1, @now - INTERVAL 9 DAY,  NULL, NULL, NULL),
  (3, 1, 'DB 설계 검토',      '', @today + INTERVAL 2 DAY,  'TODO',  3,    1, @now - INTERVAL 8 DAY,  NULL, NULL, NULL),
  (4, 1, '화면 설계서 보완',  '', @today + INTERVAL 5 DAY,  'DOING', 4,    1, @now - INTERVAL 7 DAY,  NULL, NULL, NULL),
  (5, 1, '회의록 공유',       '', @today + INTERVAL 1 DAY,  'TODO',  NULL, 2, @now - INTERVAL 3 DAY,  NULL, NULL, NULL),
  (6, 1, '자료 조사',         '', @today - INTERVAL 10 DAY, 'DONE',  5,    1, @now - INTERVAL 20 DAY, NULL, NULL, NULL),
  (7, 1, '주제 확정',         '', @today - INTERVAL 14 DAY, 'DONE',  1,    1, @now - INTERVAL 25 DAY, NULL, NULL, NULL),
  -- 웹프로그래밍 2팀
  (8, 2, '로그인 화면 만들기', '', @today + INTERVAL 3 DAY, 'TODO',  1,    6, @now - INTERVAL 4 DAY,  NULL, NULL, NULL),
  (9, 2, 'API 문서 정리',      '', @today - INTERVAL 1 DAY, 'DOING', 6,    6, @now - INTERVAL 6 DAY,  NULL, NULL, NULL),
  -- 알고리즘 스터디 (권한·규칙 확인용)
  -- 10: 최도윤이 수정 중(잠금은 실행 뒤 10분 동안만 유효) → 다른 사람은 TASK_LOCKED, 팀장 이서연은 수정 중단 가능
  (10, 3, '그래프 탐색 정리',      'BFS와 DFS 비교', @today + INTERVAL 3 DAY, 'DOING', 4,    3, @now - INTERVAL 9 DAY,
       4, 'b6c1d7e2-3f4a-4b5c-8d9e-0f1a2b3c4d5e', @now + INTERVAL 10 MINUTE),
  -- 11: 탈퇴한 사용자가 완료한 업무. 완료 기록은 남음(R-M5) → 담당자 "(탈퇴한 사용자)"
  (11, 3, '정렬 알고리즘 발표',    '', @today - INTERVAL 5 DAY, 'DONE',  7,    3, @now - INTERVAL 11 DAY, NULL, NULL, NULL),
  -- 12: 탈퇴로 자동 미배정된 진행 중 업무 → 상태는 팀장만 바꿀 수 있음(P-4)
  (12, 3, '동적 계획법 문제 풀이', '', @today + INTERVAL 1 DAY, 'DOING', NULL, 3, @now - INTERVAL 10 DAY, NULL, NULL, NULL),
  -- 13: 팀원 정하늘이 등록한 미배정 업무 → 정하늘은 삭제 가능, 최도윤은 403
  (13, 3, '스터디 규칙 정리',      '', @today + INTERVAL 6 DAY, 'TODO',  NULL, 6, @now - INTERVAL 8 DAY,  NULL, NULL, NULL),
  -- 14: 박준호가 떠나기 전에 등록 → 다시 참여했으니 등록자 권한이 돌아옴(R-P4)
  (14, 3, '문제집 고르기',         '', @today + INTERVAL 4 DAY, 'TODO',  NULL, 2, @now - INTERVAL 12 DAY, NULL, NULL, NULL),
  -- 15: 정하늘 담당, 지연. 만료된 잠금이 남아 있음 → 잠금 없는 것으로 봄(T-8)
  (15, 3, '모의 코딩 테스트',      '', @today - INTERVAL 1 DAY, 'TODO',  6,    3, @now - INTERVAL 7 DAY,
       4, 'a1b2c3d4-e5f6-4a7b-8c9d-0e1f2a3b4c5d', @now - INTERVAL 5 MINUTE);

-- ---------------------------------------------------------------- task_history
INSERT INTO task_history (id, task_id, actor_id, is_auto, type, old_status, new_status,
                          old_assignee_id, new_assignee_id, old_due_date, new_due_date, created_at) VALUES
  -- 등록 이력(CREATED): 업무마다 한 줄(S-11). 업무 1~9는 백엔드 처음 데이터처럼 등록 줄만 있음
  (1,  1,  1, FALSE, 'CREATED', NULL, NULL, NULL, 2,    NULL, @today - INTERVAL 2 DAY,  @now - INTERVAL 10 DAY),
  (2,  2,  1, FALSE, 'CREATED', NULL, NULL, NULL, 1,    NULL, @today,                   @now - INTERVAL 9 DAY),
  (3,  3,  1, FALSE, 'CREATED', NULL, NULL, NULL, 3,    NULL, @today + INTERVAL 2 DAY,  @now - INTERVAL 8 DAY),
  (4,  4,  1, FALSE, 'CREATED', NULL, NULL, NULL, 4,    NULL, @today + INTERVAL 5 DAY,  @now - INTERVAL 7 DAY),
  (5,  5,  2, FALSE, 'CREATED', NULL, NULL, NULL, NULL, NULL, @today + INTERVAL 1 DAY,  @now - INTERVAL 3 DAY),
  (6,  6,  1, FALSE, 'CREATED', NULL, NULL, NULL, 5,    NULL, @today - INTERVAL 10 DAY, @now - INTERVAL 20 DAY),
  (7,  7,  1, FALSE, 'CREATED', NULL, NULL, NULL, 1,    NULL, @today - INTERVAL 14 DAY, @now - INTERVAL 25 DAY),
  (8,  8,  6, FALSE, 'CREATED', NULL, NULL, NULL, 1,    NULL, @today + INTERVAL 3 DAY,  @now - INTERVAL 4 DAY),
  (9,  9,  6, FALSE, 'CREATED', NULL, NULL, NULL, 6,    NULL, @today - INTERVAL 1 DAY,  @now - INTERVAL 6 DAY),
  (10, 10, 3, FALSE, 'CREATED', NULL, NULL, NULL, 4,    NULL, @today + INTERVAL 3 DAY,  @now - INTERVAL 9 DAY),
  (11, 11, 3, FALSE, 'CREATED', NULL, NULL, NULL, 7,    NULL, @today - INTERVAL 5 DAY,  @now - INTERVAL 11 DAY),
  (12, 12, 3, FALSE, 'CREATED', NULL, NULL, NULL, 7,    NULL, @today + INTERVAL 1 DAY,  @now - INTERVAL 10 DAY),
  (13, 13, 6, FALSE, 'CREATED', NULL, NULL, NULL, NULL, NULL, @today + INTERVAL 6 DAY,  @now - INTERVAL 8 DAY),
  (14, 14, 2, FALSE, 'CREATED', NULL, NULL, NULL, NULL, NULL, @today + INTERVAL 4 DAY,  @now - INTERVAL 12 DAY),
  (15, 15, 3, FALSE, 'CREATED', NULL, NULL, NULL, 6,    NULL, @today + INTERVAL 2 DAY,  @now - INTERVAL 7 DAY),  -- 처음 마감일(20번에서 앞당김)
  -- 업무 10: 최도윤이 진행 중으로
  (16, 10, 4, FALSE, 'STATUS',   'TODO', 'DOING', NULL, NULL, NULL, NULL, @now - INTERVAL 8 DAY),
  -- 업무 11: 탈퇴한 사용자가 완료 → 바꾼 사람 "(탈퇴한 사용자)"
  (17, 11, 7, FALSE, 'STATUS',   'TODO', 'DONE',  NULL, NULL, NULL, NULL, @now - INTERVAL 6 DAY),
  -- 업무 12: 진행 중이던 담당자가 탈퇴 → 자동 미배정(B10), 일으킨 사람은 탈퇴한 본인(S-10)
  (18, 12, 7, FALSE, 'STATUS',   'TODO', 'DOING', NULL, NULL, NULL, NULL, @now - INTERVAL 9 DAY),
  (19, 12, 7, TRUE,  'ASSIGNEE', NULL,   NULL,    7,    NULL, NULL, NULL, @now - INTERVAL 3 DAY),
  -- 업무 15: 팀장이 마감일을 앞당김
  (20, 15, 3, FALSE, 'DUE_DATE', NULL,   NULL,    NULL, NULL, @today + INTERVAL 2 DAY, @today - INTERVAL 1 DAY, @now - INTERVAL 5 DAY);


-- ---------------------------------------------------------------- comment
INSERT INTO comment (id, task_id, author_id, body, created_at, edited_at) VALUES
  -- 캡스톤 3조 업무 1: 작성자 본인만 수정, 팀장은 모든 댓글 삭제(prd 7.1)
  (1, 1,  2, '요구사항 초안 올렸습니다. 확인 부탁드려요', @now - INTERVAL 2 DAY,  NULL),
  (2, 1,  3, '화면 목록도 같이 정리할게요',              @now - INTERVAL 1 DAY,  @now - INTERVAL 20 HOUR),
  (3, 1,  1, '좋아요. 금요일까지 마무리해요',            @now - INTERVAL 12 HOUR, NULL),
  -- 알고리즘 스터디 업무 10: 잠금이 있어도 댓글은 허용(O-8), 탈퇴한 사용자의 댓글은 남음
  (4, 10, 7, 'DFS 예제 코드 첨부합니다',                @now - INTERVAL 5 DAY,  NULL),
  (5, 10, 4, '수정 중인데 내일 공유할게요',              @now - INTERVAL 1 HOUR, NULL);

COMMIT;

-- 다음 등록 번호가 이어지도록(명시한 id 다음부터)
ALTER TABLE users        AUTO_INCREMENT = 8;
ALTER TABLE team         AUTO_INCREMENT = 4;
ALTER TABLE team_member  AUTO_INCREMENT = 13;
ALTER TABLE task         AUTO_INCREMENT = 16;
ALTER TABLE task_history AUTO_INCREMENT = 21;
ALTER TABLE comment      AUTO_INCREMENT = 6;
