-- 팀플랜 테이블 7개 (docs/erd.md 3장 그대로)
-- 빈 teamplan_dev에서 한 번 실행합니다. 테이블이 이미 있으면 오류로 멈추며, 기존 테이블을 지우지 않습니다
-- Spring Session 테이블(T-2)은 로그인 단계에서 따로 만듭니다
USE teamplan_dev;

SET SESSION sql_mode = CONCAT_WS(',', @@SESSION.sql_mode, 'STRICT_TRANS_TABLES');

-- 3.1 계정
CREATE TABLE users (
  id                BIGINT        NOT NULL AUTO_INCREMENT,
  email             VARCHAR(255)  NULL,
  password_hash     VARCHAR(100)  NULL,
  name              VARCHAR(20)   NULL,
  agreed_at         DATETIME(6)   NOT NULL,
  last_heartbeat_at DATETIME(6)   NULL,
  last_seen_at      DATETIME(6)   NULL,
  withdrawn_at      DATETIME(6)   NULL,
  created_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_users_email (email),
  CONSTRAINT ck_users_active_or_withdrawn CHECK (
    (withdrawn_at IS NULL AND email IS NOT NULL AND password_hash IS NOT NULL AND name IS NOT NULL)
    OR (withdrawn_at IS NOT NULL AND email IS NULL AND password_hash IS NULL AND name IS NULL
        AND last_seen_at IS NULL AND last_heartbeat_at IS NULL)
  ),
  CONSTRAINT ck_users_name_length CHECK (name IS NULL OR CHAR_LENGTH(TRIM(name)) BETWEEN 2 AND 20),
  CONSTRAINT ck_users_name_no_paren CHECK (name IS NULL OR name NOT REGEXP '[()（）]'),
  -- 기본 정렬 규칙(utf8mb4_0900_ai_ci)은 대소문자를 구분하지 않으므로 utf8mb4_bin으로 비교합니다
  CONSTRAINT ck_users_email_lower CHECK (email IS NULL OR email COLLATE utf8mb4_bin = LOWER(email))
) ENGINE = InnoDB;

-- 3.2 로그인·비밀번호 확인·초대 링크 실패 기록 (FK 없음)
CREATE TABLE attempt_failure (
  kind           VARCHAR(20)  NOT NULL,
  subject_key    VARCHAR(255) NOT NULL,
  fail_count     INT          NOT NULL DEFAULT 0,
  locked_until   DATETIME(6)  NULL,
  last_failed_at DATETIME(6)  NOT NULL,
  PRIMARY KEY (kind, subject_key),
  KEY ix_attempt_failure_last (last_failed_at),
  CONSTRAINT ck_attempt_kind CHECK (kind IN ('LOGIN', 'PASSWORD_CHECK', 'INVITE')),
  CONSTRAINT ck_attempt_fail_count CHECK (fail_count >= 0)
) ENGINE = InnoDB;

-- 3.3 팀
CREATE TABLE team (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  name        VARCHAR(30)  NOT NULL,
  description VARCHAR(200) NOT NULL DEFAULT '',
  color       VARCHAR(10)  NOT NULL,
  invite_code VARCHAR(16)  NOT NULL,
  created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  UNIQUE KEY uk_team_invite_code (invite_code),
  CONSTRAINT ck_team_name CHECK (CHAR_LENGTH(TRIM(name)) >= 1),
  CONSTRAINT ck_team_color CHECK (color IN ('BLUE', 'TEAL', 'GREEN', 'YELLOW', 'PURPLE', 'PINK', 'BROWN', 'SLATE'))
) ENGINE = InnoDB;

-- 3.4 멤버십. leader_team_id는 팀장 1명 제약 전용 생성 컬럼(DB-5, DB-6)
CREATE TABLE team_member (
  id             BIGINT      NOT NULL AUTO_INCREMENT,
  team_id        BIGINT      NOT NULL,
  user_id        BIGINT      NOT NULL,
  role           VARCHAR(10) NOT NULL DEFAULT 'MEMBER',
  joined_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  left_at        DATETIME(6) NULL,
  leader_team_id BIGINT GENERATED ALWAYS AS (CASE WHEN role = 'LEADER' AND left_at IS NULL THEN team_id END) STORED,
  PRIMARY KEY (id),
  UNIQUE KEY uk_team_member (team_id, user_id),
  UNIQUE KEY uk_team_member_leader (leader_team_id),
  KEY ix_team_member_user (user_id, left_at),
  CONSTRAINT fk_team_member_team FOREIGN KEY (team_id) REFERENCES team (id) ON DELETE RESTRICT,
  CONSTRAINT fk_team_member_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT ck_team_member_role CHECK (role IN ('LEADER', 'MEMBER')),
  CONSTRAINT ck_team_member_left_is_member CHECK (left_at IS NULL OR role = 'MEMBER')
) ENGINE = InnoDB;

-- 3.5 업무. 잠금 컬럼 3개는 함께 NULL이거나 함께 값이 있음
CREATE TABLE task (
  id              BIGINT        NOT NULL AUTO_INCREMENT,
  team_id         BIGINT        NOT NULL,
  title           VARCHAR(50)   NOT NULL,
  description     VARCHAR(1000) NOT NULL DEFAULT '',
  due_date        DATE          NOT NULL,
  status          VARCHAR(10)   NOT NULL DEFAULT 'TODO',
  assignee_id     BIGINT        NULL,
  creator_id      BIGINT        NOT NULL,
  created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  lock_holder_id  BIGINT        NULL,
  lock_token      CHAR(36)      NULL,
  lock_expires_at DATETIME(6)   NULL,
  PRIMARY KEY (id),
  KEY ix_task_team_due (team_id, due_date),
  KEY ix_task_assignee_due (assignee_id, due_date),
  CONSTRAINT fk_task_team FOREIGN KEY (team_id) REFERENCES team (id) ON DELETE CASCADE,
  CONSTRAINT fk_task_assignee FOREIGN KEY (assignee_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT fk_task_creator FOREIGN KEY (creator_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT fk_task_lock_holder FOREIGN KEY (lock_holder_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT ck_task_status CHECK (status IN ('TODO', 'DOING', 'DONE')),
  CONSTRAINT ck_task_title CHECK (CHAR_LENGTH(TRIM(title)) >= 1),
  CONSTRAINT ck_task_lock CHECK (
    (lock_holder_id IS NULL AND lock_token IS NULL AND lock_expires_at IS NULL)
    OR (lock_holder_id IS NOT NULL AND lock_token IS NOT NULL AND lock_expires_at IS NOT NULL)
  )
) ENGINE = InnoDB;

-- 3.6 댓글
CREATE TABLE comment (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  task_id    BIGINT       NOT NULL,
  author_id  BIGINT       NOT NULL,
  body       VARCHAR(500) NOT NULL,
  created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  edited_at  DATETIME(6)  NULL,
  PRIMARY KEY (id),
  KEY ix_comment_task (task_id, created_at),
  CONSTRAINT fk_comment_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
  CONSTRAINT fk_comment_author FOREIGN KEY (author_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT ck_comment_body CHECK (CHAR_LENGTH(TRIM(body)) >= 1)
) ENGINE = InnoDB;

-- 3.7 변경 이력. 종류마다 채우는 컬럼이 정해져 있고(ck_history_shape), 같은 값 변경은 막음(DB-9)
CREATE TABLE task_history (
  id              BIGINT      NOT NULL AUTO_INCREMENT,
  task_id         BIGINT      NOT NULL,
  actor_id        BIGINT      NOT NULL,
  is_auto         BOOLEAN     NOT NULL DEFAULT FALSE,
  type            VARCHAR(10) NOT NULL,
  old_status      VARCHAR(10) NULL,
  new_status      VARCHAR(10) NULL,
  old_assignee_id BIGINT      NULL,
  new_assignee_id BIGINT      NULL,
  old_due_date    DATE        NULL,
  new_due_date    DATE        NULL,
  created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (id),
  KEY ix_task_history_task (task_id, created_at, id),
  CONSTRAINT fk_history_task FOREIGN KEY (task_id) REFERENCES task (id) ON DELETE CASCADE,
  CONSTRAINT fk_history_actor FOREIGN KEY (actor_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT fk_history_old_assignee FOREIGN KEY (old_assignee_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT fk_history_new_assignee FOREIGN KEY (new_assignee_id) REFERENCES users (id) ON DELETE RESTRICT,
  CONSTRAINT ck_history_type CHECK (type IN ('CREATED', 'STATUS', 'ASSIGNEE', 'DUE_DATE')),
  CONSTRAINT ck_history_status_values CHECK (
    (old_status IS NULL OR old_status IN ('TODO', 'DOING', 'DONE'))
    AND (new_status IS NULL OR new_status IN ('TODO', 'DOING', 'DONE'))
  ),
  CONSTRAINT ck_history_shape CHECK (
    (type = 'CREATED' AND new_due_date IS NOT NULL
      AND old_status IS NULL AND new_status IS NULL AND old_assignee_id IS NULL AND old_due_date IS NULL)
    OR (type = 'STATUS' AND old_status IS NOT NULL AND new_status IS NOT NULL
      AND old_assignee_id IS NULL AND new_assignee_id IS NULL AND old_due_date IS NULL AND new_due_date IS NULL)
    OR (type = 'ASSIGNEE'
      AND old_status IS NULL AND new_status IS NULL AND old_due_date IS NULL AND new_due_date IS NULL)
    OR (type = 'DUE_DATE' AND old_due_date IS NOT NULL AND new_due_date IS NOT NULL
      AND old_status IS NULL AND new_status IS NULL AND old_assignee_id IS NULL AND new_assignee_id IS NULL)
  ),
  CONSTRAINT ck_history_auto CHECK (is_auto = FALSE OR type = 'ASSIGNEE'),
  CONSTRAINT ck_history_changed CHECK (
    (type = 'STATUS' AND old_status <> new_status)
    OR (type = 'ASSIGNEE' AND NOT (old_assignee_id <=> new_assignee_id))
    OR (type = 'DUE_DATE' AND old_due_date <> new_due_date)
    OR type = 'CREATED'
  )
) ENGINE = InnoDB;
