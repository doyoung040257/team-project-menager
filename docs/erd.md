# 팀플랜 DB 설계 (ERD) — 첫 버전

> **기준 문서:** [prd.md](./prd.md) · [features.md](./features.md) · [policies.md](./policies.md) · [ui-spec.md](./ui-spec.md) · [architecture.md](./architecture.md) · `prototype/` 가상 데이터
> **DB:** MySQL 8.0.16 이상(CHECK 제약 사용), InnoDB, 문자셋 `utf8mb4`
> **작성 시점:** 2026-12-23
> **상태:** 설계 합의 완료. DB와 Java 코드는 아직 만들지 않았습니다. 테이블은 개발 때 Flyway SQL(`V1__init.sql`)로 만듭니다(T-10)
> **결정 번호:** DB-n은 이 문서에서 내린 결정입니다(0장). R-xx는 prd, D·P·S·O-n은 features, U-n은 ui-spec, G-n은 design-guide, T-n은 architecture의 번호입니다
> **개정 (2026-12-23, 보안 검토):** `login_failure` → `attempt_failure`(DB-8), 공백·같은 값 CHECK(DB-9), 이름 괄호 CHECK(S-17), SQL 모드와 동시 변경 잠금(2장), 잠금 획득 조건(3.5)

---

## 0. 설계 결정

| # | 결정 | 이유 |
|---|---|---|
| DB-1 | **PK는 모두 `BIGINT AUTO_INCREMENT`** | JPA에서 가장 단순합니다. 주소의 번호를 바꿔 넣어도 현재 팀원이 아니면 404이므로(P-1) 내용이 드러나지 않습니다 |
| DB-2 | **변경 이력은 항목별 컬럼**으로 저장합니다(`old_status`/`new_status`, `old_assignee_id`/`new_assignee_id`, `old_due_date`/`new_due_date`) | 담당자를 사용자 FK로 연결해 이름을 바꿔도 새 이름으로 보이고(A5), 상태·날짜가 제 자료형으로 저장됩니다. 기여도 요약(다음 버전)에서 집계하기 쉽습니다 |
| DB-3 | **딸린 데이터는 DB의 `ON DELETE CASCADE`로 함께 지웁니다.** 업무 → 댓글·이력, 팀 → 업무. **예외: 팀 → 멤버십은 `RESTRICT`**이고 Service가 팀 삭제 직전에 지웁니다(DB-5와의 충돌 때문). 사용자를 가리키는 FK는 모두 `RESTRICT`입니다(사용자 행은 지우지 않음) | 이력을 지우는 코드를 따로 만들지 않아도 되고(D-3), 빠뜨리는 일이 없습니다 |
| DB-4 | **정해진 값은 `VARCHAR` + `CHECK`**로 저장합니다. Java enum 이름을 그대로 씁니다(`EnumType.STRING`) | 잘못된 값을 DB가 막고, 값을 추가할 때 CHECK만 바꾸면 됩니다 |
| DB-5 | **"현재 팀원인 팀장은 팀당 최대 1명"을 DB에서도 막습니다.** 생성 컬럼 `leader_team_id` + UNIQUE | 팀장이 2명이 되는 일을 DB가 끝까지 막습니다(B7). 0명이 되지 않는 것은 Service가 보장합니다 |
| DB-6 | **생성 컬럼 `leader_team_id`는 ERD와 표에만 두고 JPA Entity에는 매핑하지 않습니다** | 제약 전용이라 Java에서 읽거나 쓸 일이 없고, 매핑하면 JPA가 값을 쓰려다 오류가 납니다. `ddl-auto=validate`(T-10)는 Entity에 없는 컬럼을 문제 삼지 않습니다 |
| DB-7 | **ERD는 1.1의 그림 하나만 둡니다.** 모든 컬럼과 FK를 그리고, FK 하나를 선 하나로 그립니다. FK가 없는 `attempt_failure`는 선 없이 둡니다 | 그림이 둘이면 한쪽만 고쳐 다시 어긋나고, 선이 있으면 FK가 있는 것처럼 보입니다 |
| DB-8 | **로그인·비밀번호 확인·초대 링크 실패 기록을 `attempt_failure` 한 테이블에 둡니다.** `(kind, subject_key)`가 PK입니다(이전 이름 `login_failure`) | 세 제한(S-3, S-18)이 같은 규칙(5번 → 10분, 24시간 보관)이라 같은 코드로 처리합니다 |
| DB-9 | **필수 글자 칸의 CHECK는 공백을 지운 뒤 길이로 검사하고, 이력은 이전 값과 새 값이 같으면 막습니다**(3.7 `ck_history_changed`) | Service 검사를 빠뜨려도 공백만 있는 값과 의미 없는 이력(API-1)이 저장되지 않습니다 |

**DB-3과 DB-5가 충돌한 이유:** MySQL은 저장되는 생성 컬럼(STORED)의 바탕이 되는 컬럼에 걸린 FK에 `CASCADE`를 허용하지 않습니다. `leader_team_id`는 `team_member.team_id`로 만들기 때문에, 이 FK만 `RESTRICT`로 둡니다. 팀 삭제는 팀장 혼자 남았을 때만 일어나므로(B9) Service의 처리는 한 줄입니다.

---

## 1. 테이블 목록과 관계

| 테이블 | 저장 목적 |
|---|---|
| `users` | 계정. 로그인 정보, 이름, 동의 시각, 접속 기록, 탈퇴 여부 |
| `attempt_failure` | 로그인(이메일별)·비밀번호 확인(계정별)·초대 링크 확인(IP별)의 연속 실패 횟수와 제한이 풀리는 시각(S-3, S-18, T-4). 24시간 보관(O-12) |
| `team` | 팀 정보(이름, 설명, 색)와 현재 초대 코드 |
| `team_member` | 누가 어느 팀에 어떤 역할로 있는지, 언제 참여하고 떠났는지(멤버십) |
| `task` | 업무와 현재 담당자·상태, 편집 잠금 |
| `comment` | 업무 댓글 |
| `task_history` | 업무 등록과 상태·담당자·마감일 변경 기록(기여 기록) |

**이 문서에서 설계하지 않는 테이블:** Spring Session JDBC의 `SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES`(라이브러리가 제공하는 스키마 그대로, T-2), Flyway의 `flyway_schema_history`

### 1.1 ERD

3장의 표와 같은 컬럼을 모두 그렸습니다. 선 하나가 FK 하나입니다. `PK`·`FK`·`UK`는 키, 따옴표 안은 필수 여부와 설명입니다.

```mermaid
erDiagram
    users {
        bigint id PK
        varchar(255) email UK "NULL 가능 (탈퇴하면 NULL), 소문자"
        varchar(100) password_hash "NULL 가능, BCrypt"
        varchar(20) name "NULL 가능, 2~20자"
        datetime agreed_at "필수, 동의 시각"
        datetime last_heartbeat_at "NULL 가능"
        datetime last_seen_at "NULL 가능"
        datetime withdrawn_at "NULL이면 사용 중"
        datetime created_at "필수"
    }
    attempt_failure {
        varchar(20) kind PK "필수, LOGIN PASSWORD_CHECK INVITE"
        varchar(255) subject_key PK "필수, 이메일 또는 사용자 id 또는 IP, FK 없음"
        int fail_count "필수, 기본 0"
        datetime locked_until "NULL이면 제한 없음"
        datetime last_failed_at "필수, 24시간 지나면 삭제"
    }
    team {
        bigint id PK
        varchar(30) name "필수, 1~30자"
        varchar(200) description "필수, 기본 빈 문자열"
        varchar(10) color "필수, 8가지"
        varchar(16) invite_code UK "필수"
        datetime created_at "필수"
    }
    team_member {
        bigint id PK
        bigint team_id FK "필수, UK(team_id, user_id)"
        bigint user_id FK "필수, UK(team_id, user_id)"
        varchar(10) role "필수, LEADER 또는 MEMBER"
        datetime joined_at "필수"
        datetime left_at "NULL이면 현재 팀원"
        bigint leader_team_id UK "생성 컬럼, DB 전용"
    }
    task {
        bigint id PK
        bigint team_id FK "필수"
        varchar(50) title "필수, 1~50자"
        varchar(1000) description "필수, 기본 빈 문자열"
        date due_date "필수"
        varchar(10) status "필수, 기본 TODO"
        bigint assignee_id FK "NULL이면 미배정"
        bigint creator_id FK "필수"
        datetime created_at "필수"
        bigint lock_holder_id FK "잠금 3개는 함께 NULL"
        char(36) lock_token "잠금"
        datetime lock_expires_at "잠금, 잠근 시각 + 10분"
    }
    comment {
        bigint id PK
        bigint task_id FK "필수"
        bigint author_id FK "필수"
        varchar(500) body "필수, 1~500자"
        datetime created_at "필수"
        datetime edited_at "NULL이면 수정 안 함"
    }
    task_history {
        bigint id PK
        bigint task_id FK "필수"
        bigint actor_id FK "필수"
        boolean is_auto "필수, 기본 FALSE"
        varchar(10) type "필수, CREATED STATUS ASSIGNEE DUE_DATE"
        varchar(10) old_status "STATUS일 때"
        varchar(10) new_status "STATUS일 때"
        bigint old_assignee_id FK "ASSIGNEE일 때"
        bigint new_assignee_id FK "ASSIGNEE, CREATED일 때"
        date old_due_date "DUE_DATE일 때"
        date new_due_date "DUE_DATE, CREATED일 때"
        datetime created_at "필수"
    }

    team  ||--o{ team_member  : "team_id (RESTRICT)"
    users ||--o{ team_member  : "user_id"
    team  ||--o{ task         : "team_id (CASCADE)"
    users ||--o{ task         : "creator_id"
    users |o--o{ task         : "assignee_id"
    users |o--o{ task         : "lock_holder_id"
    task  ||--o{ comment      : "task_id (CASCADE)"
    users ||--o{ comment      : "author_id"
    task  ||--o{ task_history : "task_id (CASCADE)"
    users ||--o{ task_history : "actor_id"
    users |o--o{ task_history : "old_assignee_id"
    users |o--o{ task_history : "new_assignee_id"
```

**그림 읽는 법**
- `||--o{`: 왼쪽 한 행에 오른쪽 0개 이상. FK가 필수(NOT NULL)입니다
- `|o--o{`: FK가 비어 있을 수 있습니다(미배정, 잠금 없음)
- 괄호 안의 CASCADE·RESTRICT는 왼쪽 행을 지울 때의 동작입니다. 따로 적지 않은 선은 모두 `RESTRICT`입니다(사용자 행은 지우지 않음, DB-3)
- **`attempt_failure`는 선이 없습니다.** 가입하지 않은 이메일과 접속 IP의 실패도 기록해야 해서(S-1, S-18) FK를 두지 않고, 이메일·사용자 id 값으로만 논리적으로 연결됩니다. 탈퇴할 때 Service가 그 사람의 행을 지웁니다(3.2)
- **`leader_team_id`는 DB가 계산하는 생성 컬럼**입니다(DB-5). 팀장 1명 제약에만 쓰고 JPA Entity에는 매핑하지 않습니다(DB-6)
- CHECK 제약과 인덱스는 그림에 넣지 않았습니다. 3장의 표를 봅니다

### 1.2 관계의 종류

| 관계 | 종류 | FK | 필수 | 삭제 시 |
|---|---|---|:-:|---|
| team — team_member | 일대다 | `team_member.team_id` | ✅ | `RESTRICT` (Service가 먼저 지움, DB-3) |
| users — team_member | 일대다 | `team_member.user_id` | ✅ | `RESTRICT` |
| **users — team** | **다대다** (team_member로 풀어 냄) | — | — | — |
| team — task | 일대다 (팀당 최대 500, O-7) | `task.team_id` | ✅ | `CASCADE` |
| users — task (등록자) | 일대다 | `task.creator_id` | ✅ | `RESTRICT` |
| users — task (담당자) | 일대다 (업무 하나에 담당자 0~1명, R-T1) | `task.assignee_id` | | `RESTRICT` |
| users — task (잠근 사람) | 일대다 (업무 하나에 0~1명) | `task.lock_holder_id` | | `RESTRICT` |
| task — comment | 일대다 | `comment.task_id` | ✅ | `CASCADE` |
| users — comment | 일대다 | `comment.author_id` | ✅ | `RESTRICT` |
| task — task_history | 일대다 (등록 줄 1개는 항상 있음, S-11) | `task_history.task_id` | ✅ | `CASCADE` |
| users — task_history (바꾼 사람) | 일대다 | `task_history.actor_id` | ✅ | `RESTRICT` |
| users — task_history (이전 담당자) | 일대다 | `task_history.old_assignee_id` | | `RESTRICT` |
| users — task_history (새 담당자) | 일대다 | `task_history.new_assignee_id` | | `RESTRICT` |
| users — attempt_failure | 관계 없음 (FK 없음, 이메일·사용자 id 값으로만 연결) | — | — | Service가 지움(3.2) |

- **일대일 관계는 없습니다.** 업무의 담당자는 한 명이지만 한 사람이 여러 업무를 맡으므로 일대다입니다
- **같은 두 테이블 사이에 선이 여러 개인 이유:** users와 task는 등록자·담당자·잠근 사람이라는 서로 다른 역할로 3번 이어집니다. task_history도 바꾼 사람·이전 담당자·새 담당자로 3번 이어집니다. 역할마다 FK가 따로 있으므로 선도 따로 그렸습니다

### 1.3 중간 테이블(team_member)이 필요한 이유

사용자는 여러 팀에 속하고(최대 10개), 팀에는 여러 사용자가 있습니다(최대 10명). 이런 **다대다 관계는 두 테이블의 컬럼만으로는 저장할 수 없습니다.**
- `users`에 `team_id`를 두면 한 사람이 팀 하나에만 속할 수 있습니다
- `team`에 사용자 id 목록을 넣으면 FK를 걸 수 없고, 한 칸에 값 여러 개가 들어가 조회·수정이 어렵습니다

그래서 "누가 어느 팀에" 한 쌍을 한 행으로 저장하는 `team_member`를 둡니다. 다대다 하나가 일대다 둘(team → team_member ← users)로 바뀝니다.

`team_member`는 두 id를 잇기만 하는 테이블이 아닙니다. **그 쌍에만 해당하는 정보**를 함께 저장합니다.

| 컬럼 | 왜 이 테이블에 있어야 하는가 |
|---|---|
| `role` | 같은 사람이 A팀에서는 팀장, B팀에서는 팀원일 수 있습니다(T-13) |
| `joined_at` | 팀마다 참여 시각이 다릅니다. 복귀하면 갱신합니다(S-7) |
| `left_at` | 떠난 팀원을 행을 지우지 않고 남겨야 "이름 (나간 팀원)" 표시와 완료 업무의 기여 기록이 유지됩니다(R-M5, O-1). 복귀하면 같은 행을 되살립니다(D-1) |
| `leader_team_id` | 팀마다 현재 팀장이 1명뿐인지 DB가 확인합니다(DB-5) |

`uk_team_member (team_id, user_id)`는 같은 쌍의 행이 두 개 생기는 것을 막습니다. 그래서 복귀는 새 행이 아니라 기존 행을 되살리는 방식이 됩니다.

다른 다대다 관계는 없습니다. users와 task는 담당자·등록자 모두 업무 하나에 사람 한 명이라 일대다입니다. 담당자는 업무당 1명입니다(R-T1).

- **사용자 행은 지우지 않습니다.** 탈퇴는 개인정보만 비웁니다(R-A4). 그래서 업무·댓글·이력의 사용자 FK가 끊기지 않고 "(탈퇴한 사용자)"로 표시됩니다
- **사람 이름은 다른 테이블에 복사하지 않습니다.** 표시할 때 `users.name`과 `team_member.left_at`을 보고 만듭니다(architecture 3.3)

---

## 2. 공통 규칙

| 항목 | 규칙 |
|---|---|
| 시각 컬럼 | `DATETIME(6)`, UTC로 저장(architecture 7장). 화면에서 KST로 표시 |
| 마감일 | `DATE`. "오늘"은 KST 기준으로 판단(D-2) |
| 글자 수 | `VARCHAR(n)`의 n은 글자 수입니다(utf8mb4). 한글도 한 글자로 셉니다. 정책의 최대 글자 수를 그대로 씁니다(R-I 입력 규칙) |
| 앞뒤 공백 | 저장 전에 Service가 앞뒤 공백을 지웁니다(R-I1). 공백만 있는 값이 들어가지 않도록 필수 글자 칸의 CHECK는 `CHAR_LENGTH(TRIM(x)) >= 1`로 한 번 더 막습니다 |
| SQL 모드 | `sql_mode`에 `STRICT_TRANS_TABLES`를 켭니다(MySQL 8 기본값이지만 Flyway·접속 설정에서 명시). 꺼져 있으면 `VARCHAR(n)`보다 긴 값이 오류 없이 잘려 저장됩니다 |
| 동시 변경 | 한 팀의 데이터를 바꾸는 처리는 먼저 `team` 행을 `SELECT … FOR UPDATE`로 잠그고, 바꿀 `task` 행도 쓰기 잠금으로 읽습니다. 잠그는 순서는 항상 **team → task**입니다(architecture 6.7) |
| 이메일 | 소문자로 바꿔 저장합니다(S-6) |
| 생성 시각 | `DEFAULT CURRENT_TIMESTAMP(6)`. JPA가 값을 넣지 않아도 DB가 채웁니다 |
| 이름 규칙 | 테이블·컬럼은 소문자 `snake_case`. `user`는 예약어라 `users` |

---

## 3. 테이블 상세

표의 "필수"는 NOT NULL입니다. "—"는 기본값 없음입니다.

### 3.1 users — 계정

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `id` | BIGINT | ✅ | AUTO_INCREMENT | PK |
| `email` | VARCHAR(255) | | — | 소문자. 탈퇴하면 NULL |
| `password_hash` | VARCHAR(100) | | — | BCrypt 해시(architecture 3.5). 탈퇴하면 NULL |
| `name` | VARCHAR(20) | | — | 2~20자. 탈퇴하면 NULL |
| `agreed_at` | DATETIME(6) | ✅ | — | 필수 동의 3개를 받은 시각(T-14). 수집 항목 안내에는 넣지 않음 |
| `last_heartbeat_at` | DATETIME(6) | | — | 마지막 접속 신호(T-9). 2분 안이면 "접속 중" |
| `last_seen_at` | DATETIME(6) | | — | 마지막 접속 시각(R-A14). 로그아웃 때 기록 |
| `withdrawn_at` | DATETIME(6) | | — | 탈퇴 시각. NULL이면 사용 중인 계정 |
| `created_at` | DATETIME(6) | ✅ | CURRENT_TIMESTAMP(6) | 가입 시각 |

- **PK:** `id`
- **UNIQUE:** `uk_users_email (email)` — MySQL의 UNIQUE는 NULL을 여러 개 허용합니다. 탈퇴한 계정의 email이 NULL이 되므로, **같은 이메일로 다시 가입하면 새 계정**이 됩니다(S-5)
- **CHECK**
  - `ck_users_active_or_withdrawn`: (`withdrawn_at` IS NULL AND `email`·`password_hash`·`name` 모두 NOT NULL) OR (`withdrawn_at` IS NOT NULL AND `email`·`password_hash`·`name`·`last_seen_at`·`last_heartbeat_at` 모두 NULL)
  - `ck_users_name_length`: `name` IS NULL OR CHAR_LENGTH(TRIM(`name`)) BETWEEN 2 AND 20
  - `ck_users_name_no_paren`: `name` IS NULL OR `name` NOT REGEXP '[()（）]' — 이름에 괄호 금지(S-17)
  - `ck_users_email_lower`: `email` IS NULL OR `email` COLLATE utf8mb4_bin = LOWER(`email`) — 기본 정렬 규칙(`utf8mb4_0900_ai_ci`)은 대소문자를 구분하지 않아, 그냥 비교하면 대문자가 통과합니다(2026-12-28 DB 생성 때 확인)

| 작업 | 규칙 |
|---|---|
| 등록(A1) | 이메일 중복은 UNIQUE가 막습니다(탈퇴하지 않은 계정끼리만). 동의 3개를 모두 받았을 때만 `agreed_at`을 넣고 등록합니다 |
| 수정 | 이름(A5), 비밀번호 해시(A6), 접속 시각(heartbeat, 로그아웃). **이메일은 바꾸지 않습니다**(O-4) |
| 탈퇴(A4) | 행을 지우지 않고 `email`, `password_hash`, `name`, `last_seen_at`, `last_heartbeat_at`을 NULL로, `withdrawn_at`을 지금으로 바꿉니다. 이메일을 비우기 **전에** 그 이메일의 `attempt_failure`(LOGIN) 행과 이 사용자의 `attempt_failure`(PASSWORD_CHECK) 행, 세션을 지웁니다. `agreed_at`은 사람을 알아볼 수 없는 값이라 남깁니다 |
| 삭제 | **하지 않습니다.** 업무·댓글·이력이 이 행을 가리키므로 FK가 `RESTRICT`입니다 |

### 3.2 attempt_failure — 실패 기록 (로그인·비밀번호 확인·초대 링크)

세 가지 시도 제한(S-3, S-18)이 같은 규칙(5번 연속 실패 → 10분 제한)을 쓰므로 한 테이블에 둡니다(DB-8).

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `kind` | VARCHAR(20) | ✅ | — | `LOGIN` / `PASSWORD_CHECK` / `INVITE` |
| `subject_key` | VARCHAR(255) | ✅ | — | 누구의 실패인지. `LOGIN`: 입력한 이메일(소문자, 없는 이메일도 셈, S-1) / `PASSWORD_CHECK`: 사용자 id / `INVITE`: 접속 IP(IPv4·IPv6 문자열) |
| `fail_count` | INT | ✅ | 0 | 연속 실패 횟수 |
| `locked_until` | DATETIME(6) | | — | 이 시각까지 제한. NULL이면 제한 없음 |
| `last_failed_at` | DATETIME(6) | ✅ | — | 마지막 실패 시각. 24시간이 지나면 지움(O-12) |

- **PK:** `(kind, subject_key)`. 사용자와 FK로 잇지 않습니다(가입하지 않은 이메일, IP도 기록해야 함)
- **INDEX:** `ix_attempt_failure_last (last_failed_at)` — 24시간이 지난 행 지우기
- **CHECK:** `ck_attempt_kind`: `kind` IN ('LOGIN','PASSWORD_CHECK','INVITE') / `fail_count >= 0`

| 작업 | 규칙 |
|---|---|
| 확인 | `locked_until`이 지나지 않았으면 비밀번호·코드를 확인하지 않고 거부합니다(429). `last_failed_at`이 24시간보다 오래된 행은 없는 것으로 봅니다 |
| 실패 | **문장 하나로** 올립니다: `INSERT … ON DUPLICATE KEY UPDATE`로 행이 없으면 1로 만들고, 있으면 1을 더합니다. 제한이 끝났거나(`locked_until` < 지금) 24시간이 지난 행은 1부터 다시 셉니다. 올린 값이 5면 `locked_until` = 지금 + 10분(T-4, S-18). 읽고 나서 저장하면 동시 요청이 같은 값을 읽어 제한을 넘을 수 있기 때문입니다 |
| 성공 | 그 행을 지웁니다(로그인 성공, 비밀번호 확인 성공, 초대 코드 확인 성공) |
| 탈퇴 | 그 이메일의 `LOGIN` 행과 그 사용자의 `PASSWORD_CHECK` 행을 지웁니다(3.1) |
| 정리 | 하루 한 번 `last_failed_at`이 24시간 지난 행을 지웁니다(O-12, architecture T-17) |

### 3.3 team — 팀

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `id` | BIGINT | ✅ | AUTO_INCREMENT | PK |
| `name` | VARCHAR(30) | ✅ | — | 1~30자 |
| `description` | VARCHAR(200) | ✅ | `''` | 최대 200자. 비우면 빈 문자열 |
| `color` | VARCHAR(10) | ✅ | — | 팀 색(G-3). 처음 값은 화면이 무작위로 골라 보냄(G-5) |
| `invite_code` | VARCHAR(16) | ✅ | — | 현재 초대 코드. 재발급하면 덮어씀 |
| `created_at` | DATETIME(6) | ✅ | CURRENT_TIMESTAMP(6) | 만든 시각 |

- **PK:** `id`
- **UNIQUE:** `uk_team_invite_code (invite_code)` — 링크로 팀을 찾는 조회에도 씁니다
- **CHECK**
  - `ck_team_name`: CHAR_LENGTH(TRIM(`name`)) >= 1
  - `ck_team_color`: `color` IN ('BLUE','TEAL','GREEN','YELLOW','PURPLE','PINK','BROWN','SLATE') (design-guide 2.6의 파랑·청록·초록·노랑·보라·분홍·갈색·회청)

| 작업 | 규칙 |
|---|---|
| 등록(B1) | 만든 사람의 `team_member`(LEADER)와 **같은 트랜잭션**에서 만듭니다. 만든 사람의 소속 팀이 이미 10개면 거부(O-7) |
| 수정(B11) | 팀장만. `name`, `description`, `color`. 이력 없음(P-7, G-6) |
| 초대 코드 재발급(B5, B6) | 새 코드로 덮어씁니다. 이전 코드는 어디에도 남지 않아 바로 쓸 수 없습니다(R-M3) |
| 삭제(B9, A4) | 현재 팀원이 팀장 1명뿐일 때만. 같은 트랜잭션에서 ① 그 팀의 `team_member`를 모두 지우고(떠난 팀원 포함) ② `team`을 지웁니다. 업무·댓글·이력은 CASCADE로 지워집니다(DB-3) |

**초대 코드 형식(확정, api-spec API-2):** 헷갈리는 글자(0·O, 1·I·L)를 뺀 대문자와 숫자 31가지로 8자리를 무작위로 만듭니다. 주소와 화면에는 `7KQ2-M9XA`처럼 4자리마다 하이픈을 넣고, DB에는 하이픈 없이 저장합니다. 서버는 받은 코드에서 하이픈을 빼고 대문자로 바꿔 비교합니다. 가능한 코드가 약 8,500억 개(31⁸)라 추측으로 맞히기 어렵습니다.

### 3.4 team_member — 멤버십

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `id` | BIGINT | ✅ | AUTO_INCREMENT | PK |
| `team_id` | BIGINT | ✅ | — | FK → `team.id` |
| `user_id` | BIGINT | ✅ | — | FK → `users.id` |
| `role` | VARCHAR(10) | ✅ | `'MEMBER'` | `LEADER` / `MEMBER` (T-13) |
| `joined_at` | DATETIME(6) | ✅ | CURRENT_TIMESTAMP(6) | 마지막으로 참여한 시각(S-7) |
| `left_at` | DATETIME(6) | | — | 떠난 시각. NULL이면 현재 팀원 |
| `leader_team_id` | BIGINT | | 생성 컬럼(STORED) | `CASE WHEN role = 'LEADER' AND left_at IS NULL THEN team_id END`. Entity에는 매핑하지 않음(DB-6) |

- **PK:** `id`
- **FK:** `team_id` → `team(id)` **ON DELETE RESTRICT** (DB-3 예외) / `user_id` → `users(id)` ON DELETE RESTRICT
- **UNIQUE**
  - `uk_team_member (team_id, user_id)` — 한 사람은 한 팀에 한 행만. 복귀하면 같은 행을 되살립니다(S-7, D-1)
  - `uk_team_member_leader (leader_team_id)` — 현재 팀원인 팀장은 팀당 최대 1명(DB-5). NULL은 여러 개 허용되므로 팀원 행은 제약을 받지 않습니다
- **INDEX:** `ix_team_member_user (user_id, left_at)` — 내 팀 목록, 내 업무, 소속 팀 수 세기
- **CHECK**
  - `ck_team_member_role`: `role` IN ('LEADER','MEMBER')
  - `ck_team_member_left_is_member`: `left_at` IS NULL OR `role` = 'MEMBER' — 떠난 사람은 팀장일 수 없습니다(R-M4: 팀장은 위임한 뒤에만 떠날 수 있음)

| 작업 | 규칙 |
|---|---|
| 참여(B4) | 이미 행이 있고 `left_at`이 있으면 **같은 행을 되살립니다**: `left_at` = NULL, `joined_at` = 지금, `role` = MEMBER(D-1). 행이 없으면 새로 만듭니다. 팀의 현재 팀원 10명, 내 소속 팀 10개 한도를 먼저 확인합니다(O-7) |
| 탈퇴 후 재가입한 사람 | 새 계정이라 `user_id`가 다르므로 새 행이 됩니다(S-5) |
| 팀장 위임(B7) | 한 트랜잭션에서 **① 기존 팀장을 MEMBER로 바꾼 뒤 ② 새 팀장을 LEADER로** 바꿉니다. 순서를 바꾸면 DB-5의 UNIQUE에 걸립니다 |
| 떠남(B6, B8, A4) | 행을 지우지 않고 `left_at` = 지금. 팀장은 떠날 수 없으므로 CHECK가 한 번 더 막습니다 |
| 삭제 | 팀 삭제(B9) 때만, Service가 그 팀의 행을 모두 지웁니다 |

### 3.5 task — 업무

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `id` | BIGINT | ✅ | AUTO_INCREMENT | PK. 업무 상세 주소에 씀(`/tasks/{id}`) |
| `team_id` | BIGINT | ✅ | — | FK → `team.id` |
| `title` | VARCHAR(50) | ✅ | — | 1~50자 |
| `description` | VARCHAR(1000) | ✅ | `''` | 최대 1,000자 |
| `due_date` | DATE | ✅ | — | 마감일, 항상 필수(R-T1) |
| `status` | VARCHAR(10) | ✅ | `'TODO'` | `TODO` / `DOING` / `DONE` |
| `assignee_id` | BIGINT | | — | FK → `users.id`. NULL이면 미배정 |
| `creator_id` | BIGINT | ✅ | — | FK → `users.id`. 등록자(R-H3) |
| `created_at` | DATETIME(6) | ✅ | CURRENT_TIMESTAMP(6) | 등록 시각. "등록순" 정렬(U-17) |
| `lock_holder_id` | BIGINT | | — | FK → `users.id`. 편집 잠금을 잡은 사람 |
| `lock_token` | CHAR(36) | | — | 잠금을 잡을 때 만드는 무작위 값(UUID 문자열) |
| `lock_expires_at` | DATETIME(6) | | — | 잠근 시각 + 10분(T-8) |

- **PK:** `id`
- **FK:** `team_id` → `team(id)` ON DELETE CASCADE / `assignee_id`, `creator_id`, `lock_holder_id` → `users(id)` ON DELETE RESTRICT
- **INDEX**
  - `ix_task_team_due (team_id, due_date)` — 팀 업무 목록, 대시보드
  - `ix_task_assignee_due (assignee_id, due_date)` — 내 업무(R-V1, 마감일순)
- **CHECK**
  - `ck_task_status`: `status` IN ('TODO','DOING','DONE')
  - `ck_task_title`: CHAR_LENGTH(TRIM(`title`)) >= 1
  - `ck_task_lock`: 잠금 컬럼 3개는 모두 NULL이거나 모두 NOT NULL

| 작업 | 규칙 |
|---|---|
| 등록(C1) | `status` = TODO, `creator_id` = 요청한 사람. 담당자는 팀장만 넣을 수 있고 현재 팀원이어야 합니다(P-6). 마감일은 KST 오늘 이후(D-2). 팀 업무 500개 한도(O-7). **등록 이력(CREATED)을 같은 트랜잭션에서** 남깁니다(S-11) |
| 내용 수정(C4) | `title`, `description`, `due_date`만. 유효한 내 잠금(`lock_token` 일치, 만료 전)이 있어야 합니다. 마감일은 바뀐 경우에만 날짜를 검사하고 이력(DUE_DATE)을 남깁니다. 저장하면 잠금 컬럼을 NULL로 |
| 담당자 변경(C5) | 팀장만. 대상은 현재 팀원이거나 NULL(해제, P-3). 이력(ASSIGNEE) |
| 상태 변경(C6) | 담당자·팀장, 미배정이면 팀장만(P-4). 이력(STATUS). 담당자가 떠난 팀원이고 새 상태가 DONE이 아니면 `assignee_id` = NULL + 이력(ASSIGNEE, 자동)(R-M6) |
| 떠난 팀원 처리(B10) | 그 사람이 담당한 `status <> 'DONE'` 업무의 `assignee_id`를 NULL로 + 업무마다 이력(ASSIGNEE, 자동). **잠금과 관계없이** 적용하고, 그 사람이 `lock_holder_id`인 잠금을 풉니다(U-25). 완료 업무의 담당자는 그대로(R-M5) |
| 잠금 획득 | 조건부 UPDATE 한 번: `lock_holder_id`가 NULL이거나, `lock_expires_at`이 지났거나, **내 잠금일 때** 내 값과 새 토큰으로 바꿉니다(내가 다른 탭에서 잡은 잠금도 새 토큰으로 바뀜, api-spec 6.6). 바뀐 행이 0개면 다른 사람이 잡고 있는 것입니다(architecture 6.2) |
| 잠금 해제 | 저장·취소·팀장의 수정 중단(U-24)·떠남 → 잠금 컬럼 3개를 NULL로 |
| 다른 사람의 잠금이 있을 때 | 내용 수정, 상태 변경, 담당자 변경, 삭제를 거부합니다(O-8). 댓글은 허용 |
| 삭제(C7) | 팀장, 또는 현재 팀원인 등록자이면서 미배정인 업무. 댓글·이력은 CASCADE로 함께 지워집니다(D-3) |

- **담당자가 떠난 팀원일 수 있는 경우는 `DONE`뿐**입니다(R-M5). 여러 테이블을 봐야 하는 규칙이라 CHECK로는 막지 못하고, B10과 R-M6 처리가 보장합니다. 테스트로 확인합니다(architecture 9장)

### 3.6 comment — 댓글

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `id` | BIGINT | ✅ | AUTO_INCREMENT | PK |
| `task_id` | BIGINT | ✅ | — | FK → `task.id` |
| `author_id` | BIGINT | ✅ | — | FK → `users.id` |
| `body` | VARCHAR(500) | ✅ | — | 1~500자 |
| `created_at` | DATETIME(6) | ✅ | CURRENT_TIMESTAMP(6) | 작성 시각 |
| `edited_at` | DATETIME(6) | | — | 마지막 수정 시각. 있으면 "(수정됨)"(U-20) |

- **PK:** `id`
- **FK:** `task_id` → `task(id)` ON DELETE CASCADE / `author_id` → `users(id)` ON DELETE RESTRICT
- **INDEX:** `ix_comment_task (task_id, created_at)` — 업무 상세에서 오래된 순으로
- **CHECK:** `ck_comment_body`: CHAR_LENGTH(TRIM(`body`)) >= 1

| 작업 | 규칙 |
|---|---|
| 등록(D1) | 현재 팀원 누구나. 편집 잠금과 관계없음 |
| 수정(D2) | 현재 팀원인 작성자 본인만(팀장도 안 됨). `edited_at` = 지금 |
| 삭제(D3) | 작성자 본인 또는 팀장. 행을 지웁니다(흔적 없음, S-12) |

### 3.7 task_history — 변경 이력

| 컬럼 | 자료형 | 필수 | 기본값 | 설명 |
|---|---|:-:|---|---|
| `id` | BIGINT | ✅ | AUTO_INCREMENT | PK. 같은 시각이면 id 순서로 보여 줌 |
| `task_id` | BIGINT | ✅ | — | FK → `task.id` |
| `actor_id` | BIGINT | ✅ | — | FK → `users.id`. 바꾼 사람, 자동이면 그 일을 일으킨 사람(S-10) |
| `is_auto` | BOOLEAN | ✅ | FALSE | 자동 변경이면 TRUE → "(자동)" |
| `type` | VARCHAR(10) | ✅ | — | `CREATED` / `STATUS` / `ASSIGNEE` / `DUE_DATE` |
| `old_status` | VARCHAR(10) | | — | STATUS일 때 |
| `new_status` | VARCHAR(10) | | — | STATUS일 때 |
| `old_assignee_id` | BIGINT | | — | ASSIGNEE일 때. NULL이면 미배정 |
| `new_assignee_id` | BIGINT | | — | ASSIGNEE, CREATED일 때. NULL이면 미배정 |
| `old_due_date` | DATE | | — | DUE_DATE일 때 |
| `new_due_date` | DATE | | — | DUE_DATE, CREATED일 때 |
| `created_at` | DATETIME(6) | ✅ | CURRENT_TIMESTAMP(6) | 바뀐 시각 |

- **PK:** `id`
- **FK:** `task_id` → `task(id)` ON DELETE CASCADE / `actor_id`, `old_assignee_id`, `new_assignee_id` → `users(id)` ON DELETE RESTRICT
- **INDEX:** `ix_task_history_task (task_id, created_at, id)` — 업무 상세에서 시간순으로
- **CHECK**
  - `ck_history_type`: `type` IN ('CREATED','STATUS','ASSIGNEE','DUE_DATE')
  - `ck_history_status_values`: `old_status`, `new_status`는 NULL이거나 ('TODO','DOING','DONE') 중 하나
  - `ck_history_shape`: 종류마다 채우는 컬럼이 정해져 있습니다

    | type | 반드시 채움 | NULL이어야 함 | 비어 있을 수 있음 |
    |---|---|---|---|
    | CREATED | `new_due_date` | `old_*` 전부, `new_status` | `new_assignee_id`(미배정으로 등록) |
    | STATUS | `old_status`, `new_status` | 담당자·마감일 컬럼 | — |
    | ASSIGNEE | — | 상태·마감일 컬럼 | `old_assignee_id`, `new_assignee_id`(미배정) |
    | DUE_DATE | `old_due_date`, `new_due_date` | 상태·담당자 컬럼 | — |

  - `ck_history_auto`: `is_auto` = FALSE OR `type` = 'ASSIGNEE' — 자동 변경은 담당자 변경뿐입니다(B10, R-M6)
  - `ck_history_changed`: 이전 값과 새 값이 같으면 막습니다(DB-9, API-1). `type` = 'STATUS'이면 `old_status` <> `new_status`, 'ASSIGNEE'이면 NOT (`old_assignee_id` <=> `new_assignee_id`), 'DUE_DATE'이면 `old_due_date` <> `new_due_date`

| 작업 | 규칙 |
|---|---|
| 등록 | C1, C4(마감일이 바뀐 경우), C5, C6, B10에서만. **원래 변경과 같은 트랜잭션**에서 넣고, 실패하면 원래 변경도 취소합니다(S-13) |
| 수정 | **하지 않습니다.** 수정하는 코드를 만들지 않습니다(D-3) |
| 삭제 | 직접 지우지 않습니다. 업무가 지워질 때 CASCADE로만 사라집니다(업무 삭제, 팀 삭제 → 업무 삭제) |

**표시할 때:** 사람은 `actor_id`, `old_assignee_id`, `new_assignee_id`로 `users`와 그 업무 팀의 `team_member`를 찾아 표시 이름을 만듭니다. 탈퇴했으면 "(탈퇴한 사용자)", 떠났으면 "이름 (나간 팀원)", 다시 참여했으면 이름만 보입니다(O-1).

---

## 4. 정책별로 본 저장 규칙

| 정책 | 어디서 어떻게 지키는가 |
|---|---|
| **팀 참여: 초대 링크로 승인 없이 바로**(R-M2) | `team.invite_code`로 팀을 찾고 `team_member`를 만들거나 되살림. 승인 대기 상태 컬럼은 없습니다 |
| **복귀**(D-1, S-7) | `uk_team_member`로 한 쌍에 한 행. `left_at`을 비우고 `joined_at` 갱신. 예전 완료 업무는 `assignee_id`가 그대로라 다시 그 사람의 기록이 됩니다 |
| **재발급하면 이전 링크 무효**(R-M3) | 코드를 덮어쓰므로 이전 코드로는 팀을 찾을 수 없습니다 |
| **팀장 1명**(R-M4) | 2명: `uk_team_member_leader`(DB-5). 0명: 위임을 한 트랜잭션에서 처리하고, 팀장은 떠날 수 없게 Service와 `ck_team_member_left_is_member`가 막음 |
| **담당자는 팀장만 지정**(P-6) | 담당자를 바꾸는 경로는 등록(C1)과 배정(C5) 두 가지 Service 메서드뿐. 내용 수정 요청에는 담당자 칸이 없습니다 |
| **팀원이 등록하면 미배정**(R-T2) | 팀원의 등록 요청에서는 담당자를 받지 않아 `assignee_id` = NULL |
| **진행 상태 3단계, 어느 방향이든**(R-T4) | `ck_task_status`. 바꿀 수 있는 방향은 막지 않습니다 |
| **마감일 필수, 오늘 이후**(R-T1, R-T3) | `due_date` NOT NULL. 날짜 비교는 KST 오늘이 필요해서 Service가 검사합니다 |
| **떠난 팀원 처리**(R-M5) | 멤버십은 `left_at`만 기록. 미완료 업무는 `assignee_id` NULL + 이력(자동). 완료 업무와 이력은 그대로 |
| **이력은 지우지 않음**(D-3, R-H5) | 수정·삭제 코드 없음. 업무·팀 삭제 때 CASCADE로만 |
| **한도**(O-7) | 팀원 10명·소속 팀 10개·업무 500개는 개수를 세어 Service가 확인합니다. 두 사람이 동시에 참여해 11명이 되지 않도록, 확인 전에 `team` 행을 `SELECT … FOR UPDATE`로 잠급니다(업무 등록도 같음). 소속 팀 수는 `users` 행도 잠그고 셉니다(팀 만들기, 참여). 잠그는 순서는 **team → users**입니다. 팀 만들기는 아직 팀 행이 없으므로 `users` 행만 잠급니다 |
| **탈퇴**(R-A4~A8) | `users`의 개인정보 컬럼만 NULL. 혼자 남은 팀은 삭제(3.3), 나머지는 B10. 같은 이메일 재가입은 새 행(S-5) |

**DB에 저장하지 않는 것:** 지연·임박·D-day, 대시보드 숫자, 완료율, 표시 이름, 가린 이메일, "접속 중" 여부, 팀장 부재 여부. 모두 읽을 때 계산합니다(architecture 3.3, 6.6).

---

## 5. 프로토타입 가상 데이터로 확인

프로토타입(오늘 2026.12.22, 로그인한 사람 김민지)의 일부를 이 테이블에 넣으면 다음과 같습니다. 설계가 화면을 모두 그릴 수 있는지 확인한 예이며, 시드 데이터로도 쓸 수 있습니다.

**team**

| id | name | color | invite_code |
|---|---|---|---|
| 1 | 캡스톤 3조 | BLUE | 7KQ2M9XA |
| 2 | 웹프로그래밍 2팀 | PINK | P4MW2HQD |

**team_member** (캡스톤 3조)

| team_id | user | role | left_at |
|---|---|---|---|
| 1 | 김민지 | LEADER | NULL |
| 1 | 박준호 | MEMBER | NULL |
| 1 | 이서연 | MEMBER | NULL |
| 1 | 최도윤 | MEMBER | NULL |
| 1 | 한지우 | MEMBER | 2026-12-17 21:15 |

**task** (일부)

| id | title | due_date | status | assignee | creator |
|---|---|---|---|---|---|
| 21 | 참고 문헌 정리 | 2026-12-26 | DOING | NULL(미배정) | 이서연 |
| 22 | 자료 조사 | 2026-12-12 | DONE | 한지우 (떠남 → "한지우 (나간 팀원)") | (프로토타입에 없음, 필수 값) |
| 23 | 설문 문항 작성 | 2026-12-20 | TODO | 박준호 (잠금: 박준호) | 박준호 |

**task_history** (업무 21 "참고 문헌 정리", SCR-09 화면과 같은 순서)

| created_at (KST) | actor | is_auto | type | 값 |
|---|---|---|---|---|
| 2026-12-11 10:02 | 이서연 | FALSE | CREATED | new_due_date 2026-12-26, new_assignee NULL |
| 2026-12-11 10:30 | 김민지 | FALSE | ASSIGNEE | NULL → 한지우 |
| 2026-12-12 09:00 | 한지우 | FALSE | STATUS | TODO → DOING |
| 2026-12-17 21:15 | 한지우 | TRUE | ASSIGNEE | 한지우 → NULL (한지우가 팀을 나가 자동 미배정) |

- 화면의 "한지우 (나간 팀원)"은 저장된 값이 아니라, `team_member.left_at`을 보고 표시할 때 붙입니다
- 업무 21은 미배정이면서 DOING입니다. 떠난 팀원 처리는 상태를 바꾸지 않으므로(R-M5) 이 조합은 정상입니다
- 대시보드 숫자(전체 11, 완료 4, 지연 2, 임박 3)는 `task`만으로 계산됩니다

---

## 6. 남은 것

- ~~**초대 코드 형식**(3.3)~~: 확정했습니다(api-spec API-2)
- **Spring Session 테이블:** 라이브러리 스키마를 Flyway SQL에 그대로 넣습니다(T-2)
- **heartbeat가 로그인 유지 기간을 늘릴지:** architecture 10장(세션 설정 문제로, 테이블 구조에는 영향 없음)
