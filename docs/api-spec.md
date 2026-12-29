# 팀플랜 REST API 명세 — 첫 버전

> **기준 문서:** [prd.md](./prd.md) · [features.md](./features.md) · [policies.md](./policies.md) · [ui-spec.md](./ui-spec.md) · [architecture.md](./architecture.md) · [erd.md](./erd.md) · `prototype/`
> **작성 시점:** 2026-12-23
> **상태:** 설계 완료. Controller·DTO 코드는 아직 만들지 않았습니다
> **결정 번호:** API-n은 이 문서에서 내린 결정입니다(0장). 다른 번호는 각 문서의 결정입니다(R-xx prd, D·P·S·O-n features, U-n ui-spec, G-n design-guide, T-n architecture, DB-n erd)
> **개정 (2026-12-23, 보안 검토):** API-5·API-6 추가. 시도 제한(4.2, 4.6, 4.7, 5.8, 5.9), 비밀번호·이름 규칙(4.1, 4.5), 동시 변경 잠금(1.3), 오류 처리(1.5), 담당자 빈 값(6.4), 실패 기록 이름(9장) 수정

---

## 0. 결정

| # | 결정 | 이유 |
|---|---|---|
| API-1 | **상태·담당자를 지금과 같은 값으로 바꾸는 요청은 성공(200)으로 답하고, 아무것도 저장하지 않고 이력도 남기지 않습니다.** 로그인·팀원·권한·잠금 검사는 똑같이 합니다. 값이 같으면 R-M6 자동 미배정도 일어나지 않습니다 (사용자 결정) | 마감일의 "바뀐 경우에만 이력"(C4)과 같은 규칙입니다. 두 탭에서 같은 값을 골라도 오류가 나지 않고, "할 일 → 할 일" 같은 의미 없는 이력이 기여 기록에 쌓이지 않습니다 |
| API-2 | **초대 코드는 8자리**입니다. 헷갈리는 글자(0·O, 1·I·L)를 뺀 대문자와 숫자 31가지로 만들고, 주소와 응답에는 `7KQ2-M9XA`처럼 4자리마다 하이픈을 넣습니다. 서버는 받은 코드에서 하이픈을 빼고 대문자로 바꾼 뒤 비교합니다. DB에는 하이픈 없이 저장합니다(erd 3.3) (사용자 결정) | 짧아서 옮겨 적기 쉽고, 가능한 코드가 약 8,500억 개(31⁸)라 추측으로 맞히기 어렵습니다 |
| API-3 | **오류 응답에 `details`를 더합니다.** 코드에 따라 화면에 필요한 값(수정 중인 사람, 넘겨야 할 팀 목록, 넘은 한도)을 담습니다. 없으면 `null` | architecture 3.4의 "응답에 수정 중인 사람 이름을 담는다", "팀 목록을 담는다"를 한 형식으로 정리했습니다 |
| API-4 | **화면에서 숨긴 조작인데 요청이 온 경우**(팀장 나가기, 다른 팀원이 있는 팀 삭제, 이미 떠난 사람 내보내기·위임, 본인 내보내기)는 `403 FORBIDDEN`으로 답합니다 | 버튼이 보이지 않는 조작은 화면이 오래되어 권한이 바뀐 경우뿐이라 E-03(다시 불러오기)으로 처리하면 됩니다. 새 오류 코드를 늘리지 않습니다 |
| API-5 | **현재 비밀번호 확인과 초대 링크 확인의 시도 제한은 `429 TOO_MANY_ATTEMPTS`로 답합니다.** 5번째 실패까지는 원래 오류(`VALIDATION`, `INVITE_INVALID`)를 보내고, 제한 중인 다음 요청부터 429입니다. 로그인 제한(`LOGIN_RATE_LIMITED`)과 같은 방식입니다 | 정책 S-18(사용자 결정). 화면이 상황마다 다른 문구를 보여 줍니다(U-36) |
| API-7 | ~~가입·로그인 성공 응답은 `{ accessToken, tokenType, expiresIn, user }`~~ → **로그인(4.2) 성공은 JWT를 HttpOnly 쿠키 `teamplan_token`으로 주고, 본문은 Me 객체(4.4)입니다. 가입(4.1) 성공은 쿠키 없이 Me 객체만 줍니다.** 본문에 토큰을 담지 않습니다 | 2026-12-29 쿠키 전환(architecture T-22). 화면 JS가 토큰을 볼 수 없게 합니다. 가입 뒤에는 직접 로그인합니다(ui-spec U-41) |
| API-6 | **업무 등록에서 팀원이 보낸 `assigneeId: null`은 허용합니다.** 값이 있을 때만 403입니다 | "미배정으로 등록"은 팀원도 하는 일이라, 빈 값을 거부하면 화면이 칸을 빼고 보내야 하는 불필요한 차이가 생깁니다 |

---

## 1. 공통 규칙

### 1.1 주소와 형식

| 항목 | 규칙 |
|---|---|
| 기본 주소 | 모든 API는 `/api`로 시작합니다. 브라우저는 Next.js(`:3000`)에 요청하고, Next.js가 Spring Boot(`:8080`)로 넘깁니다(T-6) |
| 본문 | `Content-Type: application/json`, UTF-8 |
| 필드 이름 | camelCase. 테이블 컬럼(snake_case)과의 관계는 9장 |
| 마감일 | `"2026-12-28"` (ISO 날짜, 시간 없음) |
| 시각 | `"2026-12-22T05:03:00Z"` (ISO 8601, UTC). 화면이 KST `2026.12.22 14:03`으로 바꿔 보여 줍니다(architecture 7장, U-32) |
| 빈 값 | 값이 없으면 필드를 빼지 않고 `null`로 보냅니다. 목록은 비어 있으면 `[]` |
| 정해진 값 | 대문자 영어. 상태 `TODO`/`DOING`/`DONE`, 역할 `LEADER`/`MEMBER`, 팀 색 `BLUE`/`TEAL`/`GREEN`/`YELLOW`/`PURPLE`/`PINK`/`BROWN`/`SLATE`(erd DB-4) |
| 페이지 나누기 | 하지 않습니다. 팀당 업무 500개(O-7), 팀원 10명이라 한 번에 보냅니다. 필터·정렬은 화면이 합니다(T-12) |

### 1.2 성공 응답

| HTTP | 언제 |
|---|---|
| 200 OK | 조회, 수정. 본문에 결과 |
| 201 Created | 새로 만듦(가입, 팀, 업무, 댓글). 본문에 만든 대상 |
| 204 No Content | 결과로 보여 줄 값이 없음(로그아웃, 삭제, 나가기 등). 본문 없음 |

### 1.3 인증과 보안 (T-1, T-6, T-7)

| 항목 | 규칙 |
|---|---|
| 로그인 상태 | ~~서버 세션 쿠키~~ → ~~JWT Bearer 헤더~~ → **JWT를 담은 HttpOnly 쿠키 `teamplan_token`**(architecture T-1, T-22, 2026-12-29). 로그인 응답이 쿠키를 주고, 브라우저가 이후 `/api` 요청마다 자동으로 보냅니다. `Authorization` 헤더는 읽지 않습니다. 발급 후 60분이 지나면 `401 UNAUTHENTICATED`(T-3). 탈퇴했거나 없는 계정의 토큰도 401 |
| 로그인이 필요 없는 API | 🔓 표시: 가입, 로그인, 로그아웃(4.3), 초대 확인(`GET /invites/{code}`). 나머지는 모두 로그인 필요. 없으면 `401 UNAUTHENTICATED` |
| CSRF | ~~`XSRF-TOKEN` 쿠키 토큰~~ → **CSRF 토큰 없이 `SameSite=Strict` 쿠키와 Origin 확인으로 막습니다**(T-7). 허용하지 않은 `Origin`에서 온 요청은 `403` |
| 팀 안의 대상 | 현재 팀원이 아닌 사람이 그 팀이나 그 팀의 업무·댓글에 요청하면 **대상이 있어도 `404 NOT_FOUND`**입니다. 존재 여부를 알려 주지 않습니다(P-1, E-01) |
| 권한 | 현재 팀원이지만 권한이 없으면 `403 FORBIDDEN` "권한이 없습니다"(R-P1). 검사 순서: 로그인 → 현재 팀원(404) → 권한(403) → 잠금(409) → 입력값(400) → 한도(409) |
| 동시 변경 | 팀 데이터를 바꾸는 요청은 Service가 먼저 그 팀의 `team` 행을 잠그고, 바꿀 업무도 쓰기 잠금으로 읽은 뒤 권한·잠금·한도를 확인합니다(architecture T-18, 6.7). 그래서 검사와 저장 사이에 다른 요청이 끼어들지 않습니다 |
| 시도 제한 | 로그인(이메일별), 현재 비밀번호 확인(계정별), 초대 링크 확인(접속 IP별): 5번 연속 실패하면 10분 동안 확인하지 않고 429. 실패 기록은 24시간 뒤 지웁니다(S-3, S-18, O-12) |

### 1.4 입력값 공통 규칙

- 문자열은 **앞뒤 공백을 지운 뒤** 검사하고 저장합니다. 공백만 있으면 빈 값입니다(R-I1)
- 글자 수는 지운 뒤의 글자 수입니다. 한글도 한 글자로 셉니다
- 화면과 서버가 같은 규칙으로 검사합니다(R-I2). 서버 오류는 `fieldErrors`로 칸마다 보냅니다(S-14)
- 공통 문구: 범위가 있으면 "○~○자로 입력해 주세요", 최대만 있으면 "○자 이하로 입력해 주세요"(ui-spec 7.2)
- 요청에 정의되지 않은 필드는 무시합니다. 예를 들어 업무 내용 수정에 `assigneeId`를 보내도 담당자는 바뀌지 않습니다(P-6)

### 1.5 오류 응답

모든 오류는 같은 형식입니다(architecture 3.4, API-3).

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| `code` | string | ✅ | 아래 표의 코드 |
| `message` | string | ✅ | 화면에 그대로 보여 줄 수 있는 문구 |
| `fieldErrors` | array | ✅ | 칸별 오류. 없으면 `[]` |
| `fieldErrors[].field` | string | ✅ | 요청 필드 이름 |
| `fieldErrors[].message` | string | ✅ | 칸 아래에 보여 줄 문구 |
| `details` | object \| null | ✅ | 코드별 추가 정보. 없으면 `null` |

| code | HTTP | 상황 | `details` |
|---|---|---|---|
| `VALIDATION` | 400 | 입력 규칙 위반 | `null` |
| `UNAUTHENTICATED` | 401 | 로그인하지 않음, 세션 만료 | `null` |
| `LOGIN_FAILED` | 401 | 없는 이메일, 틀린 비밀번호, 탈퇴한 계정(구분하지 않음, S-1) | `null` |
| `FORBIDDEN` | 403 | 권한 없음, CSRF 토큰 없음, 숨긴 조작(API-4) | `null` |
| `NOT_FOUND` | 404 | 없는 대상, 현재 팀원이 아닌 팀의 대상 | `null` |
| `INVITE_INVALID` | 404 | 재발급된 링크, 없는 링크, 삭제된 팀 | `null` |
| `TASK_LOCKED` | 409 | 다른 사람이 수정 중(O-8) | `{ "lockedBy": { "displayName": "박준호" } }` |
| `LOCK_LOST` | 409 | 내 잠금이 풀린 뒤 저장(O-11) | `null` |
| `LIMIT_EXCEEDED` | 409 | 한도 초과(O-7) | `{ "limit": "TEAM_MEMBERS" \| "TEAMS_PER_USER" \| "TASKS_PER_TEAM", "max": 10 }` |
| `LEADER_TRANSFER_REQUIRED` | 409 | 다른 팀원이 있는 팀의 팀장이 탈퇴(R-A6) | `{ "teams": [{ "teamId": 1, "name": "캡스톤 3조" }] }` |
| `LOGIN_RATE_LIMITED` | 429 | 5번 연속 실패 후 10분 제한(T-4) | `null` |
| `TOO_MANY_ATTEMPTS` | 429 | 현재 비밀번호 확인·초대 링크 확인을 5번 연속 실패해 10분 제한(S-18, API-5) | `{ "kind": "PASSWORD_CHECK" \| "INVITE" }` |
| `PROCESS_FAILED` | 500 | 처리 실패, 서버 오류. 모두 취소됨(S-13) | `null` |

```json
{
  "code": "VALIDATION",
  "message": "입력 내용을 확인해 주세요",
  "fieldErrors": [
    { "field": "title", "message": "제목을 입력해 주세요" },
    { "field": "dueDate", "message": "오늘 이후 날짜를 선택해 주세요" }
  ],
  "details": null
}
```

```json
{
  "code": "TASK_LOCKED",
  "message": "박준호 님이 수정 중입니다. 수정이 끝난 뒤 다시 시도해 주세요",
  "fieldErrors": [],
  "details": { "lockedBy": { "displayName": "박준호" } }
}
```

`PROCESS_FAILED`의 message는 "처리하지 못했습니다. 아무것도 바뀌지 않았으니 다시 시도해 주세요"(E-04)입니다. 아래 API별 실패 표에는 모든 API에서 날 수 있는 `401`, `500`, CSRF `403`을 다시 적지 않았습니다.

---

## 2. 여러 응답에 쓰는 객체

### 2.1 Person — 화면에 보여 줄 사람

업무의 담당자·등록자, 댓글 작성자, 이력의 사람, 대시보드 팀원에 씁니다. 표시 이름은 서버가 만듭니다(architecture 3.3 `MemberDisplayResolver`).

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| `userId` | number | ✅ | `users.id` |
| `displayName` | string | ✅ | ui-spec 5.2 규칙으로 만든 이름. 아래 표 |
| `state` | string | ✅ | `MEMBER`(현재 팀원) / `LEFT`(떠난 팀원) / `WITHDRAWN`(탈퇴) |

| 상태 | `displayName` 예 |
|---|---|
| 현재 팀원 | `김민지`. 팀에 속했던 사람(떠난 팀원 포함) 중 같은 이름이 있으면 `김민지 (min***@gmail.com)`(U-4, U-37) |
| 떠난 팀원 | `한지우 (나간 팀원)`(O-1). 같은 이름이 있으면 `한지우 (han***@gmail.com) (나간 팀원)`(U-37) |
| 다시 참여한 팀원 | `한지우` |
| 탈퇴한 사용자 | `(탈퇴한 사용자)`(R-A4) |

- 담당자가 없으면 Person 대신 `null`입니다. 화면은 `미배정`으로 보여 줍니다
- 이력의 "(자동)"은 `displayName`에 붙이지 않고 이력의 `auto` 필드로 보냅니다(2.4). 화면이 `김민지 (자동)`으로 붙입니다

### 2.2 MemberOption — 가린 이메일을 항상 보여 주는 곳

팀원 목록(SCR-08)과 담당자 선택 목록(M-02, SCR-06, SCR-09)에 씁니다(U-4).

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| `userId` | number | ✅ | `users.id` |
| `name` | string | ✅ | `users.name` |
| `maskedEmail` | string | ✅ | `users.email`을 가린 값. 앞 3글자 + `***` + `@도메인`, 앞부분이 3글자 이하면 첫 글자만(P-8). 예: `min***@gmail.com`, `s***@gmail.com` |

전체 이메일은 `GET /auth/me`에서 본인에게만 보냅니다(R-P7).

### 2.3 DeadlineBadge — 지연·임박 (C8, S-9, U-29)

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| `type` | string | ✅ | `OVERDUE`(지연) / `IMMINENT`(임박) |
| `days` | number | ✅ | 지연: 마감 다음 날부터 1, 2, 3… → "지연 D+1". 임박: 2, 1, 0 → "임박 D-2", "임박 D-1", "임박 오늘" |

- 완료된 업무와 마감이 3일 이상 남은 업무는 `badge: null`입니다
- 서버가 KST 오늘로 판정합니다(D-2). 화면이 다시 계산하지 않습니다

| 오늘 (마감 2026-12-28) | `badge` |
|---|---|
| 2026-12-25 | `null` |
| 2026-12-26 | `{ "type": "IMMINENT", "days": 2 }` |
| 2026-12-28 | `{ "type": "IMMINENT", "days": 0 }` |
| 2026-12-29 | `{ "type": "OVERDUE", "days": 1 }` |

### 2.4 TaskRow — 목록 한 줄

| 필드 | 자료형 | 필수 | 설명 |
|---|---|:-:|---|
| `id` | number | ✅ | `task.id` |
| `title` | string | ✅ | |
| `status` | string | ✅ | `TODO`/`DOING`/`DONE` |
| `dueDate` | string(date) | ✅ | |
| `badge` | DeadlineBadge \| null | ✅ | 2.3 |
| `assignee` | Person \| null | ✅ | `task.assignee_id`의 사람. `null`이면 미배정 |
| `createdAt` | string(datetime) | ✅ | "등록순" 정렬용(U-17) |
| `canChangeStatus` | boolean | ✅ | 상태 드롭다운을 보여 줄지. 담당자이거나 팀장, 미배정이면 팀장만(P-4). 잠금은 반영하지 않습니다(목록은 잠금을 미리 보여 주지 않음, ui-spec 5.7) |

---

## 3. API 목록

| # | 메서드 · 경로 | 기능 | 화면 | 로그인 |
|---|---|---|---|:-:|
| 4.1 | POST `/api/auth/signup` | A1 회원가입 | SCR-02 | 🔓 |
| 4.2 | POST `/api/auth/login` | A2 로그인 | SCR-01 | 🔓 |
| 4.3 | POST `/api/auth/logout` | A3 로그아웃 | 계정 메뉴 | ✅ |
| 4.4 | GET `/api/auth/me` | 내 정보 | 공통 틀, SCR-10 | ✅ |
| 4.5 | PATCH `/api/me/name` | A5 이름 변경 | SCR-10 | ✅ |
| 4.6 | PATCH `/api/me/password` | A6 비밀번호 변경 | SCR-10 | ✅ |
| 4.7 | DELETE `/api/me` | A4 회원 탈퇴 | M-04 | ✅ |
| 4.8 | POST `/api/me/heartbeat` | 접속 신호 (R-A14) | 공통 틀 | ✅ |
| 5.1 | GET `/api/teams` | B2 내 팀 목록 | 왼쪽 메뉴 | ✅ |
| 5.2 | POST `/api/teams` | B1 팀 생성 | M-01 | ✅ |
| 5.3 | GET `/api/teams/{teamId}` | 팀 머리 | SCR-06·07·08 위쪽 | ✅ |
| 5.4 | PATCH `/api/teams/{teamId}` | B11 팀 정보 수정 | SCR-08 ① | ✅ |
| 5.5 | DELETE `/api/teams/{teamId}` | B9 팀 삭제 | SCR-08 ④ | ✅ |
| 5.6 | GET `/api/teams/{teamId}/invite` | B3 초대 링크 | SCR-08 ② | ✅ |
| 5.7 | POST `/api/teams/{teamId}/invite/reissue` | B5 링크 재발급 | SCR-08 ② | ✅ |
| 5.8 | GET `/api/invites/{code}` | B4 초대 확인 | `/invite/[code]`, SCR-01·02 | 🔓 |
| 5.9 | POST `/api/invites/{code}/join` | B4 참여 | 참여 처리(ui-spec 3.3) | ✅ |
| 5.10 | GET `/api/teams/{teamId}/members` | 팀원 목록 (B2, O-10) | SCR-08 ③⑤, M-02, SCR-06 | ✅ |
| 5.11 | POST `/api/teams/{teamId}/leader` | B7 팀장 위임 | SCR-08 ③ | ✅ |
| 5.12 | DELETE `/api/teams/{teamId}/members/{userId}` | B6 내보내기 | SCR-08 ③ | ✅ |
| 5.13 | POST `/api/teams/{teamId}/leave` | B8 나가기 | SCR-08 ④ | ✅ |
| 6.1 | GET `/api/me/tasks` | E1 내 업무 | SCR-05 | ✅ |
| 6.2 | GET `/api/teams/{teamId}/dashboard` | E2 대시보드 | SCR-06 | ✅ |
| 6.3 | GET `/api/teams/{teamId}/tasks` | C2 팀 업무 목록 | SCR-07 | ✅ |
| 6.4 | POST `/api/teams/{teamId}/tasks` | C1 업무 등록 | M-02 | ✅ |
| 6.5 | GET `/api/tasks/{taskId}` | C3·F2 업무 상세 | SCR-09 | ✅ |
| 6.6 | POST `/api/tasks/{taskId}/lock` | C4 편집 시작 | SCR-09 "수정" | ✅ |
| 6.7 | DELETE `/api/tasks/{taskId}/lock` | C4 취소, 수정 중단시키기 | SCR-09 | ✅ |
| 6.8 | PATCH `/api/tasks/{taskId}` | C4 내용 수정 | SCR-09 편집 | ✅ |
| 6.9 | PATCH `/api/tasks/{taskId}/status` | C6 상태 변경 | SCR-05·07·09 | ✅ |
| 6.10 | PATCH `/api/tasks/{taskId}/assignee` | C5 담당자 | SCR-06·09 | ✅ |
| 6.11 | DELETE `/api/tasks/{taskId}` | C7 업무 삭제 | SCR-09 | ✅ |
| 7.1 | POST `/api/tasks/{taskId}/comments` | D1 댓글 작성 | SCR-09 | ✅ |
| 7.2 | PATCH `/api/comments/{commentId}` | D2 댓글 수정 | SCR-09 | ✅ |
| 7.3 | DELETE `/api/comments/{commentId}` | D3 댓글 삭제 | SCR-09 | ✅ |

- **API가 없는 기능:** C8 지연·임박 판정, B10 떠난 팀원 처리, F1 이력 기록은 위 API 안에서 Service가 처리합니다(architecture 4장)
- **운영자 업무**(R-O2, R-O4)는 API 없이 명령줄로 실행합니다(T-15)

---

## 4. 계정

### 4.1 POST `/api/auth/signup` — 회원가입 🔓

- **화면 · 기능:** SCR-02 "가입하기" / A1
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `email` | string | ✅ | 앞뒤 공백 제거, 소문자로 바꿈, `아이디@도메인.주소` 형식, 최대 255자(S-6) | "이메일을 입력해 주세요" / "이메일 형식이 올바르지 않습니다" / "이미 가입된 이메일입니다" |
  | `password` | string | ✅ | 8~64자, UTF-8 72바이트 이하, 영문·숫자 각 1개 이상(R-A2, S-19). 공백을 지우지 않음 | "8~64자, 영문과 숫자를 각각 하나 이상 넣어 주세요" |
  | `passwordConfirm` | string | ✅ | `password`와 같음 | "비밀번호가 일치하지 않습니다" |
  | `name` | string | ✅ | 2~20자, 괄호 `( )`·`（ ）` 금지(S-17) | "이름은 2~20자로 입력해 주세요" / "이름에는 괄호를 쓸 수 없습니다" |
  | `agreePrivacy` | boolean | ✅ | `true`여야 함(O-5) | `agreements`: "필수 항목에 모두 동의해 주세요" |
  | `agreeTerms` | boolean | ✅ | `true`여야 함 | ↑ (세 동의의 오류는 `agreements` 한 칸으로 보냄, ui-spec 6.2) |
  | `agreeAge` | boolean | ✅ | `true`여야 함(만 14세 이상) | ↑ |

- **처리:** 탈퇴하지 않은 계정 중 같은 이메일이 있으면 거부합니다(탈퇴한 이메일은 새 계정으로 가입, S-5). 비밀번호는 BCrypt로, 동의 시각은 지금으로 저장합니다(T-14). ~~가입하면 바로 로그인 상태가 되고~~ 가입은 로그인 쿠키를 주지 않습니다(API-7, ui-spec U-41). `last_heartbeat_at`을 지금으로 기록합니다. 같은 이메일로 동시에 가입해 UNIQUE에 걸리면 `VALIDATION`(email "이미 가입된 이메일입니다")으로 답합니다(architecture 3.4)
- **초대:** 이 API는 초대 코드를 받지 않습니다. 화면이 가입 성공 뒤 `POST /invites/{code}/join`을 부릅니다. 참여가 실패해도 가입은 그대로입니다(ui-spec 3.3)
- **성공 `201`:** Me 객체(4.4)만, 쿠키 없음 (API-7). 가입한 사람에게 팀·관리자 권한을 주지 않습니다

  ```json
  { "id": 3, "email": "kim@mail.com", "name": "김민지" }
  ```

- **실패**

  | HTTP | code | 언제 |
  |---|---|---|
  | 400 | `VALIDATION` | 위 표의 검증 실패, 이미 가입된 이메일(`email` 칸) |

  ```json
  {
    "code": "VALIDATION",
    "message": "입력 내용을 확인해 주세요",
    "fieldErrors": [
      { "field": "email", "message": "이미 가입된 이메일입니다" },
      { "field": "agreements", "message": "필수 항목에 모두 동의해 주세요" }
    ],
    "details": null
  }
  ```

### 4.2 POST `/api/auth/login` — 로그인 🔓

- **화면 · 기능:** SCR-01 "로그인" / A2
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `email` | string | ✅ | 앞뒤 공백 제거, 소문자로 바꿈. 형식은 검사하지 않음(형식이 틀려도 `LOGIN_FAILED`) | "이메일을 입력해 주세요" |
  | `password` | string | ✅ | 비어 있지 않음 | "비밀번호를 입력해 주세요" |

- **처리 (T-4)**
  1. `attempt_failure`(LOGIN, 그 이메일)의 `locked_until`이 지나지 않았으면 비밀번호를 확인하지 않고 `429`
  2. 탈퇴하지 않은 계정을 찾고 비밀번호를 확인합니다. 계정이 없어도 가짜 해시로 한 번 비교해 응답 시간을 같게 합니다(S-1). 실패하면 문장 하나로 `fail_count` + 1, 5가 되면 10분 제한(erd 3.2). 없는 이메일도 똑같이 셉니다
  3. 성공하면 `attempt_failure`(LOGIN) 행을 지우고, 토큰을 새로 발급하고(T-1), `last_heartbeat_at`을 지금으로 기록합니다
- **성공 `200`:** 본문은 Me 객체(4.4), 헤더 `Set-Cookie: teamplan_token=…; Max-Age=3600; Path=/api; HttpOnly; SameSite=Strict`(배포는 `Secure` 추가, architecture T-22)
- **실패**

  | HTTP | code | message |
  |---|---|---|
  | 400 | `VALIDATION` | 빈 칸 |
  | 401 | `LOGIN_FAILED` | "이메일 또는 비밀번호가 올바르지 않습니다" (원인 구분 없음) |
  | 429 | `LOGIN_RATE_LIMITED` | "로그인 시도가 너무 많습니다. 잠시 뒤 다시 시도해 주세요" (남은 시간은 알려 주지 않음) |

### 4.3 POST `/api/auth/logout` — 로그아웃

- **화면 · 기능:** 계정 메뉴 "로그아웃" / A3
- **Request Body:** 없음
- **처리:** ~~세션을 지우고~~ 쿠키의 토큰이 유효하면 그 회원의 `users.last_seen_at`을 지금으로 기록합니다. 이 뒤로는 "접속 중"이 아닙니다(5.10). 로그인 쿠키를 지웁니다(`Max-Age=0`). JWT 자체는 서버가 끊을 수 없어 값을 따로 가지고 있으면 만료까지 유효합니다(T-1)
- **성공 `204`:** 헤더 `Set-Cookie: teamplan_token=; Max-Age=0; …`
- **실패:** 로그인하지 않았어도 `204`로 답합니다(이미 로그아웃된 상태이므로)

### 4.4 GET `/api/auth/me` — 내 정보

- **화면:** 공통 틀(이름, 로그인 확인), SCR-10(이메일·이름), 초대 링크 분기(로그인 여부)
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 컬럼 |
  |---|---|:-:|---|
  | `id` | number | ✅ | `users.id` |
  | `email` | string | ✅ | `users.email` (전체, 본인만, P-8) |
  | `name` | string | ✅ | `users.name` |

  ```json
  { "id": 3, "email": "kim@mail.com", "name": "김민지" }
  ```

- **실패:** `401 UNAUTHENTICATED` → 화면은 `/login?next=원래주소`(E-02)

### 4.5 PATCH `/api/me/name` — 이름 변경

- **화면 · 기능:** SCR-10 이름 "수정" → 저장 / A5
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `name` | string | ✅ | 2~20자, 괄호 금지(S-17) | "이름은 2~20자로 입력해 주세요" / "이름에는 괄호를 쓸 수 없습니다" |

- **처리:** `users.name`만 바꿉니다. 다른 테이블에 이름을 복사하지 않으므로 과거 이력·댓글에도 새 이름이 보입니다(O-4, erd 1장)
- **성공 `200`:** Me 객체
- **실패:** `400 VALIDATION`

### 4.6 PATCH `/api/me/password` — 비밀번호 변경

- **화면 · 기능:** SCR-10 비밀번호 "변경" / A6
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `currentPassword` | string | ✅ | 저장된 해시와 일치 | "현재 비밀번호가 올바르지 않습니다" |
  | `newPassword` | string | ✅ | R-A2(8~64자, 72바이트 이하) | "8~64자, 영문과 숫자를 각각 하나 이상 넣어 주세요" |
  | `newPasswordConfirm` | string | ✅ | `newPassword`와 같음 | "비밀번호가 일치하지 않습니다" |

- **처리:** `attempt_failure`(PASSWORD_CHECK, 내 id)가 제한 중이면 확인하지 않고 429. 현재 비밀번호가 틀리면 실패 횟수 + 1(5번이면 10분 제한, S-18), 맞으면 그 행을 지웁니다. 새 해시를 저장하고, 지금 요청한 세션만 남기고 그 사용자의 다른 세션을 모두 지웁니다(T-5). 로그인 실패 횟수(LOGIN)와는 따로 셉니다
- **성공 `204`**
- **실패:** `400 VALIDATION` (현재 비밀번호 틀림도 `currentPassword` 칸 오류) / `429 TOO_MANY_ATTEMPTS` "비밀번호를 여러 번 틀렸습니다. 잠시 뒤 다시 시도해 주세요"(U-36)

### 4.7 DELETE `/api/me` — 회원 탈퇴

- **화면 · 기능:** M-04 "탈퇴" / A4
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `password` | string | ✅ | 저장된 해시와 일치(S-4). 4.6과 같은 횟수(PASSWORD_CHECK)를 셈(S-18) | "비밀번호가 올바르지 않습니다" |

- **처리** (트랜잭션 하나, S-13)
  1. 비밀번호 확인
  2. 다른 현재 팀원이 있는 팀의 팀장이면 거부(R-A6)
  3. 현재 팀원이 나 혼자인 팀은 삭제(5.5와 같은 처리)
  4. 나머지 팀은 떠난 팀원 처리(B10, 일으킨 사람 = 본인)
  5. `users`의 `email`, `password_hash`, `name`, `last_seen_at`, `last_heartbeat_at`을 비우고 `withdrawn_at` 기록. 이메일을 비우기 전에 `attempt_failure`의 내 LOGIN·PASSWORD_CHECK 행과 내 세션을 모두 지움(erd 3.1)
- **성공 `204`** → 화면은 SCR-01로 이동, "탈퇴했습니다"
- **실패**

  | HTTP | code | 언제 |
  |---|---|---|
  | 400 | `VALIDATION` | 비밀번호 틀림 (`password` 칸) |
  | 429 | `TOO_MANY_ATTEMPTS` | 비밀번호를 5번 연속 틀려 10분 제한 중. "비밀번호를 여러 번 틀렸습니다. 잠시 뒤 다시 시도해 주세요" |
  | 409 | `LEADER_TRANSFER_REQUIRED` | 팀장을 넘겨야 하는 팀이 있음. M-04에 팀 목록을 보여 줌 |

  ```json
  {
    "code": "LEADER_TRANSFER_REQUIRED",
    "message": "먼저 팀장을 넘겨야 하는 팀이 있습니다",
    "fieldErrors": [],
    "details": { "teams": [{ "teamId": 1, "name": "캡스톤 3조" }] }
  }
  ```

### 4.8 POST `/api/me/heartbeat` — 접속 신호

- **화면:** 로그인 후 공통 틀이 화면이 열려 있는 동안 **1분마다** 보냅니다(T-9)
- **Request Body:** 없음
- **처리:** `users.last_heartbeat_at`을 지금으로 기록합니다
- **성공 `204`**
- **실패:** `401` → 화면은 heartbeat를 멈춥니다
- 이 요청이 로그인 유지 기간(T-3)을 늘릴지는 아직 정하지 않았습니다(architecture 10장). API 모양은 같습니다

---

## 5. 팀·초대·팀원

### 5.1 GET `/api/teams` — 내 팀 목록

- **화면 · 기능:** 왼쪽 메뉴 / B2
- **성공 `200`:** 현재 속한 팀만(떠난 팀 제외). 참여한 순서(`joined_at`)

  | 필드 | 자료형 | 필수 | 컬럼 |
  |---|---|:-:|---|
  | `teams[].id` | number | ✅ | `team.id` |
  | `teams[].name` | string | ✅ | `team.name` |
  | `teams[].color` | string | ✅ | `team.color` |
  | `teams[].isLeader` | boolean | ✅ | 내 `team_member.role` = `LEADER` |

  ```json
  { "teams": [
    { "id": 1, "name": "캡스톤 3조", "color": "BLUE", "isLeader": true },
    { "id": 2, "name": "웹프로그래밍 2팀", "color": "PINK", "isLeader": false }
  ] }
  ```

### 5.2 POST `/api/teams` — 팀 생성

- **화면 · 기능:** M-01 "만들기" / B1
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `name` | string | ✅ | 1~30자 | "팀 이름을 입력해 주세요" / "30자 이하로 입력해 주세요" |
  | `description` | string \| null | | 최대 200자. 없거나 `null`이면 `""`로 저장 | "200자 이하로 입력해 주세요" |
  | `color` | string | ✅ | 8가지 중 하나(G-3). 처음 값은 화면이 무작위로 골라 보냄(G-5) | "팀 색을 선택해 주세요" |

- **처리:** 내 `users` 행을 잠그고(`SELECT … FOR UPDATE`) 소속 팀이 10개면 거부(O-7). 팀, 나의 `team_member`(LEADER), 초대 코드를 한 트랜잭션에서 만듭니다
- **성공 `201`:** TeamHeader(5.3)
- **실패:** `400 VALIDATION` / `409 LIMIT_EXCEEDED` `details.limit = "TEAMS_PER_USER"` → M-01 안에 "속할 수 있는 팀은 최대 10개입니다"

### 5.3 GET `/api/teams/{teamId}` — 팀 머리

- **화면:** SCR-06·07·08 위쪽(팀 색 점, 이름, 설명), SCR-08 ① 팀 정보
- **Path Variable:** `teamId` number
- **권한:** 현재 팀원
- **성공 `200` — TeamHeader**

  | 필드 | 자료형 | 필수 | 컬럼 |
  |---|---|:-:|---|
  | `id` | number | ✅ | `team.id` |
  | `name` | string | ✅ | `team.name` |
  | `description` | string | ✅ | `team.description` (없으면 `""`) |
  | `color` | string | ✅ | `team.color` |
  | `myRole` | string | ✅ | 내 `team_member.role` |
  | `isLeader` | boolean | ✅ | `myRole` = `LEADER`. 팀장만 보이는 버튼에 씀 |

  ```json
  { "id": 1, "name": "캡스톤 3조", "description": "졸업 작품 팀",
    "color": "BLUE", "myRole": "LEADER", "isLeader": true }
  ```

- **실패:** `404 NOT_FOUND` (E-01)

### 5.4 PATCH `/api/teams/{teamId}` — 팀 정보 수정

- **화면 · 기능:** SCR-08 ① "수정" → 저장 / B11
- **Path Variable:** `teamId`
- **권한:** 팀장(P-7)
- **Request Body:** 세 칸을 모두 보냅니다(화면의 편집 칸이 셋 다 있음). 검증은 5.2와 같습니다. `name` ✅, `description` ✅(빈 문자열 가능), `color` ✅
- **처리:** 이력과 확인 창 없이 바로 저장합니다(G-6)
- **성공 `200`:** TeamHeader
- **실패:** `400` / `403` / `404`

### 5.5 DELETE `/api/teams/{teamId}` — 팀 삭제

- **화면 · 기능:** SCR-08 ④ "팀 삭제" → M-03 확인 / B9
- **권한:** 팀장이고 현재 팀원이 나 혼자(S-8). 떠난 팀원은 세지 않음
- **처리:** 그 팀의 `team_member`를 모두 지운 뒤 `team`을 지웁니다. 업무·댓글·이력은 CASCADE로 함께 지워집니다(erd DB-3)
- **성공 `204`** → SCR-05, "'○○' 팀을 삭제했습니다"
- **실패:** `403` (팀장이 아님, 다른 현재 팀원이 있음 — API-4) / `404`

### 5.6 GET `/api/teams/{teamId}/invite` — 초대 링크

- **화면 · 기능:** SCR-08 ② 현재 링크 칸, "링크 복사" / B3
- **권한:** 현재 팀원 누구나(P-1)
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 컬럼 |
  |---|---|:-:|---|
  | `inviteCode` | string | ✅ | `team.invite_code`에 하이픈을 넣은 값(API-2) |

  ```json
  { "inviteCode": "7KQ2-M9XA" }
  ```

  화면이 `{서비스 주소}/invite/7KQ2-M9XA`로 링크를 만듭니다. 서비스 주소는 배포 환경마다 다르므로 서버가 보내지 않습니다
- **실패:** `404`

### 5.7 POST `/api/teams/{teamId}/invite/reissue` — 링크 재발급

- **화면 · 기능:** SCR-08 ② "재발급" → M-03 / B5
- **권한:** 팀장
- **처리:** 새 코드로 덮어씁니다. 이전 코드는 바로 `INVITE_INVALID`가 됩니다(R-M3). 드물게 이미 있는 코드가 만들어지면 다시 만듭니다
- **성공 `200`:** `{ "inviteCode": "P4MW-2HQD" }`
- **실패:** `403` / `404`

### 5.8 GET `/api/invites/{code}` — 초대 확인 🔓

- **화면 · 기능:** `/invite/[code]`를 열 때, SCR-01·02의 "'○○' 팀에 초대받았습니다"(U-2) / B4
- **Path Variable:** `code` string. 하이픈·대소문자와 관계없이 받습니다(API-2)
- **성공 `200`:** 팀 이름만 보냅니다. 팀 설명, 팀원 수, 팀원 이름은 보내지 않습니다(U-2)

  ```json
  { "teamName": "캡스톤 3조" }
  ```

- **실패:** `404 INVITE_INVALID` "사용할 수 없는 초대 링크입니다. 팀원에게 새 링크를 받아 주세요" → SCR-04. 형식이 틀린 코드도 같습니다
- **시도 제한(S-18):** `INVITE_INVALID`가 나갈 때마다 `attempt_failure`(INVITE, 접속 IP, architecture T-16) 실패 횟수 + 1. 5번이면 10분 동안 그 IP의 초대 링크 확인(5.8, 5.9)은 코드를 보지 않고 `429 TOO_MANY_ATTEMPTS` "초대 링크 확인을 너무 많이 시도했습니다. 잠시 뒤 다시 시도해 주세요" → SCR-04(U-36). 맞는 코드를 확인하면 그 IP의 행을 지웁니다

### 5.9 POST `/api/invites/{code}/join` — 초대로 참여

- **화면 · 기능:** 초대 링크 분기의 참여 처리(로그인됨, 로그인·가입 직후) / B4
- **Path Variable:** `code`
- **Request Body:** 없음
- **처리** (트랜잭션 하나)
  1. 접속 IP가 초대 링크 확인 제한 중이면 `429 TOO_MANY_ATTEMPTS`(5.8과 같은 기록). 코드로 팀을 찾습니다. 없으면 `INVITE_INVALID`(실패 횟수 + 1)
  2. 이미 현재 팀원이면 아무것도 바꾸지 않고 `ALREADY_MEMBER`
  3. 팀 행을 잠그고(`SELECT … FOR UPDATE`) 한도 확인: 팀의 현재 팀원 10명, 내 소속 팀 10개(O-7)
  4. 이 팀을 떠났던 같은 계정이면 같은 행을 되살립니다: `left_at` = NULL, `joined_at` = 지금, `role` = MEMBER(D-1, S-7) → `REJOINED`
  5. 처음이면 `team_member`를 만듭니다 → `JOINED`
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 설명 |
  |---|---|:-:|---|
  | `teamId` | number | ✅ | 이동할 팀 |
  | `teamName` | string | ✅ | 안내 메시지용 |
  | `result` | string | ✅ | `JOINED` / `REJOINED` / `ALREADY_MEMBER`. `ALREADY_MEMBER`면 안내 메시지 없이 SCR-06, 나머지는 "'○○' 팀에 참여했습니다" |

  ```json
  { "teamId": 1, "teamName": "캡스톤 3조", "result": "REJOINED" }
  ```

- **실패**

  | HTTP | code | SCR-04 문구 |
  |---|---|---|
  | 404 | `INVITE_INVALID` | "사용할 수 없는 초대 링크입니다. 팀원에게 새 링크를 받아 주세요" |
  | 429 | `TOO_MANY_ATTEMPTS` | "초대 링크 확인을 너무 많이 시도했습니다. 잠시 뒤 다시 시도해 주세요" |
  | 409 | `LIMIT_EXCEEDED` `limit: TEAM_MEMBERS` | "이 팀은 팀원이 10명이라 더 참여할 수 없습니다" |
  | 409 | `LIMIT_EXCEEDED` `limit: TEAMS_PER_USER` | "속할 수 있는 팀은 최대 10개입니다. 다른 팀에서 나간 뒤 다시 시도해 주세요" |

### 5.10 GET `/api/teams/{teamId}/members` — 팀원 목록

- **화면:** SCR-08 ③ 팀원·⑤ 팀장 부재 안내, M-02와 SCR-06의 담당자 선택 목록
- **권한:** 현재 팀원
- **성공 `200`:** 현재 팀원만. 순서는 팀장 → 나머지는 참여한 순서

  | 필드 | 자료형 | 필수 | 컬럼 · 계산 |
  |---|---|:-:|---|
  | `memberCount` | number | ✅ | 현재 팀원 수 ("7/10명") |
  | `memberLimit` | number | ✅ | `10` (O-7) |
  | `leaderAbsent` | boolean | ✅ | 팀장이 "접속 중"이 아니고 마지막 접속이 14일 이상 지남(O-3). 화면은 팀원에게만 ⑤ 안내를 보여 줌 |
  | `members[]` | array | ✅ | MemberOption(2.2) + 아래 필드 |
  | `members[].role` | string | ✅ | `team_member.role` |
  | `members[].isMe` | boolean | ✅ | 본인 행 "나" |
  | `members[].online` | boolean | ✅ | `last_heartbeat_at`이 2분 안이고, 로그아웃(`last_seen_at`)보다 뒤(T-9) |
  | `members[].lastSeenAt` | string(datetime) \| null | ✅ | `last_seen_at`과 `last_heartbeat_at` 중 늦은 값. `online`이면 `null`. 화면이 "방금 전", "N분 전" 등으로 바꿈(U-26) |

  ```json
  {
    "memberCount": 3, "memberLimit": 10, "leaderAbsent": true,
    "members": [
      { "userId": 5, "name": "박준호", "maskedEmail": "jun***@naver.com", "role": "LEADER",
        "isMe": false, "online": false, "lastSeenAt": "2026-12-07T09:12:00Z" },
      { "userId": 3, "name": "김민지", "maskedEmail": "min***@gmail.com", "role": "MEMBER",
        "isMe": true, "online": true, "lastSeenAt": null },
      { "userId": 7, "name": "이서연", "maskedEmail": "s***@gmail.com", "role": "MEMBER",
        "isMe": false, "online": false, "lastSeenAt": "2026-12-22T03:01:00Z" }
    ]
  }
  ```

- **실패:** `404`

### 5.11 POST `/api/teams/{teamId}/leader` — 팀장 위임

- **화면 · 기능:** SCR-08 ③ "팀장 넘기기" → M-03 / B7
- **권한:** 팀장
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 |
  |---|---|:-:|---|
  | `userId` | number | ✅ | 본인이 아닌 현재 팀원 |

- **처리:** 한 트랜잭션에서 ① 나를 `MEMBER`로 ② 대상을 `LEADER`로 바꿉니다. 순서를 바꾸면 팀장 1명 제약에 걸립니다(erd DB-5). 수락 없이 바로 적용(P-9)
- **성공 `204`** → 화면은 "○○ 님이 팀장이 되었습니다"를 보여 주고 팀원 권한으로 다시 불러옴
- **실패:** `400 VALIDATION`(`userId` 없음) / `403`(팀장이 아님, 대상이 본인이거나 현재 팀원이 아님 — API-4) / `404`

### 5.12 DELETE `/api/teams/{teamId}/members/{userId}` — 팀원 내보내기

- **화면 · 기능:** SCR-08 ③ "내보내기" → M-03 / B6
- **Path Variable:** `teamId`, `userId`(내보낼 사람)
- **권한:** 팀장. 대상은 본인이 아닌 현재 팀원
- **처리** (트랜잭션 하나, architecture 6.4): 떠난 팀원 처리(B10, 일으킨 사람 = 팀장) → 초대 코드 자동 재발급(R-M3). 대상이 잡은 잠금도 풉니다
- **성공 `200`:** 새 초대 코드. 화면은 "○○ 님을 내보냈습니다. 초대 링크를 새로 만들었습니다"

  ```json
  { "inviteCode": "Q8RT-5WNE" }
  ```

- **실패:** `403`(팀장이 아님, 대상이 본인이거나 이미 떠남 — API-4) / `404`

### 5.13 POST `/api/teams/{teamId}/leave` — 팀 나가기

- **화면 · 기능:** SCR-08 ④ "팀 나가기" → M-03 / B8
- **권한:** 팀장이 아닌 현재 팀원
- **처리:** 떠난 팀원 처리(B10, 일으킨 사람 = 본인)
- **성공 `204`** → SCR-05, "'○○' 팀에서 나갔습니다"
- **실패:** `403`(팀장 — 화면은 버튼 대신 안내를 보여 주므로 API-4) / `404`

---

## 6. 업무

### 6.1 GET `/api/me/tasks` — 내 업무

- **화면 · 기능:** SCR-05 / E1
- **Query Parameter**

  | 이름 | 자료형 | 필수 | 기본값 | 설명 |
  |---|---|:-:|---|---|
  | `includeDone` | boolean | | `false` | "완료한 업무 보기" 토글(U-16) |

- **처리:** 현재 속한 팀의 업무 중 담당자가 나인 것. 떠난 팀의 업무는 넣지 않습니다. 마감일순, 같으면 등록순(R-V1)
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 설명 |
  |---|---|:-:|---|
  | `summary.remaining` | number | ✅ | 완료하지 않은 내 업무 수(U-30). `includeDone`과 관계없음 |
  | `summary.overdue` | number | ✅ | 그중 지연 |
  | `summary.imminent` | number | ✅ | 그중 임박 |
  | `hasTeams` | boolean | ✅ | 속한 팀이 있는지. 빈 화면 문구를 고름(ui-spec 6.5) |
  | `hasAssignedTasks` | boolean | ✅ | 완료 포함해 배정된 업무가 하나라도 있는지 |
  | `tasks[]` | array | ✅ | TaskRow(2.4)에서 `assignee`를 뺀 것 + 아래 |
  | `tasks[].section` | string | ✅ | `OVERDUE` / `IMMINENT` / `LATER` / `DONE` (U-30 구역) |
  | `tasks[].team` | object | ✅ | `{ id, name, color }` 팀 이름·색 점 |

  ```json
  {
    "summary": { "remaining": 3, "overdue": 1, "imminent": 1 },
    "hasTeams": true, "hasAssignedTasks": true,
    "tasks": [
      { "id": 31, "title": "발표 자료 초안", "status": "DOING", "dueDate": "2026-12-21",
        "badge": { "type": "OVERDUE", "days": 1 }, "section": "OVERDUE",
        "createdAt": "2026-12-15T01:00:00Z", "canChangeStatus": true,
        "team": { "id": 1, "name": "캡스톤 3조", "color": "BLUE" } }
    ]
  }
  ```

### 6.2 GET `/api/teams/{teamId}/dashboard` — 팀 대시보드

- **화면 · 기능:** SCR-06 / E2
- **권한:** 현재 팀원
- **처리:** 팀 업무를 한 번 조회해 모든 숫자를 같은 목록으로 계산합니다(architecture 6.6)
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 설명 |
  |---|---|:-:|---|
  | `counts.total` | number | ✅ | 전체 업무(G-2). 떠난 팀원의 완료 포함 |
  | `counts.done` | number | ✅ | 완료 업무 |
  | `counts.overdue` | number | ✅ | 완료되지 않은 업무 중 지연 |
  | `counts.imminent` | number | ✅ | 완료되지 않은 업무 중 임박 |
  | `attention.unassigned[]` | TaskRow[] | ✅ | 완료되지 않은 미배정 업무(U-1) |
  | `attention.overdue[]` | TaskRow[] | ✅ | 지연 업무 |
  | `attention.imminent[]` | TaskRow[] | ✅ | 임박 업무. 한 업무가 두 묶음에 들어갈 수 있음 |
  | `memberStats[]` | array | ✅ | 현재 팀원만(S-16). 순서는 5.10과 같음 |
  | `memberStats[].member` | Person | ✅ | |
  | `memberStats[].assigned` | number | ✅ | 담당한 모든 업무(완료 포함, U-5). 다시 참여한 사람은 예전 완료 포함(D-1) |
  | `memberStats[].done` | number | ✅ | |
  | `memberStats[].inProgress` | number | ✅ | `DOING` 수 |
  | `memberStats[].overdue` | number | ✅ | |
  | `canAssign` | boolean | ✅ | 팀장이면 미배정 행에 "담당자 지정"(선택 목록은 5.10) |

- **완료율:** 서버는 `counts.done`과 `counts.total`만 보냅니다. `total`이 0이면 화면은 "아직 등록된 업무가 없습니다"(S-15)
- 묶음 안의 순서는 마감일순, 같으면 등록순
- **실패:** `404`

### 6.3 GET `/api/teams/{teamId}/tasks` — 팀 업무 목록

- **화면 · 기능:** SCR-07 / C2
- **권한:** 현재 팀원
- **Query Parameter:** 없음. 필터(상태, 담당자)와 정렬(마감일순·등록순)은 화면이 합니다(T-12, U-17)
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 설명 |
  |---|---|:-:|---|
  | `tasks[]` | TaskRow[] | ✅ | 팀의 모든 업무(완료 포함). 마감일순, 같으면 등록순 |
  | `filterMembers[]` | array | ✅ | 담당자 필터의 "현재 팀원별" 선택지. `{ userId, displayName }` |

- **실패:** `404`

### 6.4 POST `/api/teams/{teamId}/tasks` — 업무 등록

- **화면 · 기능:** M-02 "등록" / C1
- **권한:** 현재 팀원 누구나. `assigneeId`는 팀장만(P-6)
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `title` | string | ✅ | 1~50자 | "제목을 입력해 주세요" / "50자 이하로 입력해 주세요" |
  | `description` | string \| null | | 최대 1,000자. 없으면 `""` | "1,000자 이하로 입력해 주세요" |
  | `dueDate` | string(date) | ✅ | KST 오늘 이후(오늘 포함, D-2) | "마감일을 선택해 주세요" / "오늘 이후 날짜를 선택해 주세요" |
  | `assigneeId` | number \| null | | 팀장만. 현재 팀원(본인 포함) | "현재 팀원이 아닙니다. 다시 선택해 주세요" |

- **처리** (트랜잭션 하나): 팀 행을 잠그고 업무 500개 한도 확인(O-7) → `status` = TODO, `creator_id` = 나로 저장 → 등록 이력(`CREATED`, 처음 마감일과 처음 담당자, S-11)
- **팀원이 `assigneeId`에 값을 보내면:** `403 FORBIDDEN`(P-6). `null`이거나 칸이 없으면 미배정으로 등록합니다(API-6). 화면은 팀원에게 담당자 칸을 보여 주지 않습니다(R-T2)
- **성공 `201`:** TaskRow
- **실패:** `400` / `403` / `404` / `409 LIMIT_EXCEEDED` `limit: TASKS_PER_TEAM` → M-02 안에 "팀의 업무는 최대 500개까지 등록할 수 있습니다"

### 6.5 GET `/api/tasks/{taskId}` — 업무 상세

- **화면 · 기능:** SCR-09 / C3, F2
- **Path Variable:** `taskId`
- **권한:** 그 업무 팀의 현재 팀원
- **성공 `200` — TaskDetail**

  | 필드 | 자료형 | 필수 | 컬럼 · 설명 |
  |---|---|:-:|---|
  | `id`, `title`, `status`, `dueDate`, `badge`, `assignee`, `createdAt` | | ✅ | TaskRow와 같음 |
  | `description` | string | ✅ | `task.description` |
  | `team` | object | ✅ | `{ id, name }` "← 팀 업무 목록", 팀 이름 |
  | `creator` | Person | ✅ | `task.creator_id` |
  | `lock` | object \| null | ✅ | 유효한 잠금이 없으면 `null` |
  | `lock.lockedBy` | Person | ✅ | `task.lock_holder_id` |
  | `lock.lockedByMe` | boolean | ✅ | 내가 잡은 잠금인지 |
  | `lock.expiresAt` | string(datetime) | ✅ | `task.lock_expires_at`. 화면은 남은 시간을 표시하지 않음(ui-spec U-39) |
  | `permissions.canEditContent` | boolean | ✅ | 팀장, 담당자, 현재 팀원인 등록자(P-2) |
  | `permissions.canChangeStatus` | boolean | ✅ | 담당자, 팀장. 미배정이면 팀장만(P-4) |
  | `permissions.canAssign` | boolean | ✅ | 팀장 |
  | `permissions.canDelete` | boolean | ✅ | 팀장, 또는 현재 팀원인 등록자이고 미배정 |
  | `permissions.canForceUnlock` | boolean | ✅ | 팀장이고 다른 사람이 잠금 중 |
  | `assigneeOptions[]` | MemberOption[] | ✅ | `canAssign`일 때 현재 팀원 목록, 아니면 `[]`. "담당자 없음"은 화면이 더함 |
  | `comments[]` | array | ✅ | 오래된 순 |
  | `comments[]` 각 항목 | Comment | ✅ | 7.1 |
  | `histories[]` | array | ✅ | 시간순(같은 시각이면 id순). 등록 줄이 항상 있음(S-11) |
  | `histories[].id` | number | ✅ | `task_history.id` |
  | `histories[].createdAt` | string(datetime) | ✅ | |
  | `histories[].actor` | Person | ✅ | `actor_id` |
  | `histories[].auto` | boolean | ✅ | `is_auto`. `true`면 화면이 "(자동)"을 붙임 |
  | `histories[].type` | string | ✅ | `CREATED` / `STATUS` / `ASSIGNEE` / `DUE_DATE` |
  | `histories[].oldStatus`, `newStatus` | string \| null | ✅ | `STATUS`일 때 |
  | `histories[].oldAssignee`, `newAssignee` | Person \| null | ✅ | `ASSIGNEE`(old·new), `CREATED`(new). `null`이면 미배정 |
  | `histories[].oldDueDate`, `newDueDate` | string(date) \| null | ✅ | `DUE_DATE`(old·new), `CREATED`(new) |

- **권한 플래그와 잠금:** 플래그는 역할만 보고 정합니다. 다른 사람이 잠갔으면 화면은 플래그가 `true`인 버튼을 "누를 수 없음"으로 보여 주고, `false`인 것은 숨깁니다(ui-spec 6.10)

  ```json
  {
    "id": 21, "title": "참고 문헌 정리", "description": "", "status": "DOING",
    "dueDate": "2026-12-26", "badge": { "type": "IMMINENT", "days": 2 },
    "createdAt": "2026-12-11T01:02:00Z",
    "team": { "id": 1, "name": "캡스톤 3조" },
    "assignee": null,
    "creator": { "userId": 7, "displayName": "이서연", "state": "MEMBER" },
    "lock": null,
    "permissions": { "canEditContent": true, "canChangeStatus": true, "canAssign": true,
                     "canDelete": true, "canForceUnlock": false },
    "assigneeOptions": [
      { "userId": 3, "name": "김민지", "maskedEmail": "min***@gmail.com" }
    ],
    "comments": [],
    "histories": [
      { "id": 101, "createdAt": "2026-12-11T01:02:00Z", "auto": false, "type": "CREATED",
        "actor": { "userId": 7, "displayName": "이서연", "state": "MEMBER" },
        "oldStatus": null, "newStatus": null, "oldAssignee": null, "newAssignee": null,
        "oldDueDate": null, "newDueDate": "2026-12-26" },
      { "id": 104, "createdAt": "2026-12-17T12:15:00Z", "auto": true, "type": "ASSIGNEE",
        "actor": { "userId": 9, "displayName": "한지우 (나간 팀원)", "state": "LEFT" },
        "oldStatus": null, "newStatus": null,
        "oldAssignee": { "userId": 9, "displayName": "한지우 (나간 팀원)", "state": "LEFT" },
        "newAssignee": null, "oldDueDate": null, "newDueDate": null }
    ]
  }
  ```

- **실패:** `404` (현재 팀원이 아님, 삭제된 업무, 없는 업무 — E-01)

### 6.6 POST `/api/tasks/{taskId}/lock` — 편집 시작 (잠금)

- **화면 · 기능:** SCR-09 "수정" / C4, O-8
- **권한:** `canEditContent`
- **처리:** 조건부 UPDATE 한 번으로, 잠금이 없거나 만료됐거나 **내 잠금일 때** 내 것으로 바꿉니다(architecture 6.2). 새 `lock_token`을 만들고 `lock_expires_at` = 지금 + 10분(T-8). 내가 다른 탭에서 잡은 잠금이면 새 토큰으로 바뀌므로, 이전 탭의 저장은 `LOCK_LOST`가 됩니다
- **성공 `200`**

  | 필드 | 자료형 | 필수 | 컬럼 |
  |---|---|:-:|---|
  | `lockToken` | string | ✅ | `task.lock_token`. 저장(6.8)할 때 돌려보냄 |
  | `expiresAt` | string(datetime) | ✅ | `task.lock_expires_at` |

  ```json
  { "lockToken": "4f9c2a1e-8b7d-4c3a-9e21-6d5f0b7a1c33", "expiresAt": "2026-12-22T05:13:00Z" }
  ```

- **실패:** `403` / `404` / `409 TASK_LOCKED` (편집 모드로 바꾸지 않음)

### 6.7 DELETE `/api/tasks/{taskId}/lock` — 편집 취소, 수정 중단시키기

- **화면 · 기능:** SCR-09 편집 "취소", 팀장의 "수정 중단시키기" → M-03 / C4, U-24
- **권한:** 잠금이 내 것이면 본인, 다른 사람의 것이면 팀장
- **처리:** 잠금 컬럼 3개를 비웁니다. 잠금이 없거나 이미 만료됐으면 아무것도 하지 않고 성공
- **성공 `204`** (중단시킨 경우 화면은 "수정을 중단시켰습니다")
- **실패:** `403` (팀장이 아닌데 다른 사람의 잠금) / `404`

### 6.8 PATCH `/api/tasks/{taskId}` — 업무 내용 수정

- **화면 · 기능:** SCR-09 편집 "저장" / C4
- **권한:** `canEditContent` + 유효한 내 잠금
- **Request Body:** 세 칸을 모두 보냅니다

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `title` | string | ✅ | 1~50자 | "제목을 입력해 주세요" / "50자 이하로 입력해 주세요" |
  | `description` | string | ✅ | 최대 1,000자(빈 문자열 가능) | "1,000자 이하로 입력해 주세요" |
  | `dueDate` | string(date) | ✅ | **바뀐 경우에만** KST 오늘 이후(R-T3). 그대로면 지난 날짜도 허용 | "마감일을 선택해 주세요" / "오늘 이후 날짜를 선택해 주세요" |
  | `lockToken` | string | ✅ | 저장된 `lock_token`과 같고 만료 전 | (불일치·만료는 `LOCK_LOST`) |

- **처리:** 저장 → 마감일이 바뀌었으면 이력(`DUE_DATE`) → 잠금 해제. 담당자는 다루지 않습니다(P-6)
- **성공 `200`:** TaskDetail(6.5) → "업무를 수정했습니다"
- **실패**

  | HTTP | code | 언제 |
  |---|---|---|
  | 400 | `VALIDATION` | 입력 규칙 위반. 잠금은 그대로 둡니다(다시 고쳐 저장할 수 있게) |
  | 403 | `FORBIDDEN` | 권한 없음(예: 그 사이 팀을 떠난 등록자) |
  | 404 | `NOT_FOUND` | |
  | 409 | `TASK_LOCKED` | 다른 사람이 잠금을 잡고 있음(내 잠금이 만료된 뒤 다른 사람이 잡은 경우) |
  | 409 | `LOCK_LOST` | 토큰이 다르거나 만료됨. "수정이 중단되었습니다. 새로 고친 뒤 다시 시도해 주세요". 화면은 입력 내용을 지우지 않음 |

### 6.9 PATCH `/api/tasks/{taskId}/status` — 상태 변경

- **화면 · 기능:** SCR-05·07·09 상태 드롭다운 / C6
- **권한:** `canChangeStatus`. 다른 사람이 잠갔으면 거부(O-8). 잠근 본인은 됨(U-23)
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 |
  |---|---|:-:|---|
  | `status` | string | ✅ | `TODO`/`DOING`/`DONE`. 어느 방향이든(R-T4) |

- **처리** (트랜잭션 하나)
  1. 지금과 같은 값이면 아무것도 저장하지 않고 성공(API-1)
  2. 상태 저장 + 이력(`STATUS`)
  3. 담당자가 떠난 팀원이고 새 상태가 `DONE`이 아니면 미배정 + 이력(`ASSIGNEE`, `auto` = true, 일으킨 사람 = 나)(R-M6). 화면은 요청 전에 확인 창을 띄웁니다(ui-spec 6.13)
- **성공 `200`:** TaskRow (R-M6로 바뀐 `assignee` 포함). SCR-09는 이력을 보여 주기 위해 6.5를 다시 부릅니다
- **실패:** `400` / `403` / `404` / `409 TASK_LOCKED` → 화면은 드롭다운을 원래 값으로

### 6.10 PATCH `/api/tasks/{taskId}/assignee` — 담당자 배정·변경·해제

- **화면 · 기능:** SCR-09 담당자 드롭다운, SCR-06 미배정 행 "담당자 지정" / C5
- **권한:** 팀장(P-6). 다른 사람이 잠갔으면 거부(O-8). 완료된 업무도 됨(R-T11)
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `assigneeId` | number \| null | ✅ (키는 있어야 함) | 현재 팀원(본인 포함). `null`이면 해제(P-3) | "현재 팀원이 아닙니다. 다시 선택해 주세요" |

- **처리:** 같은 값이면 저장하지 않고 성공(API-1). 아니면 저장 + 이력(`ASSIGNEE`)
- **성공 `200`:** TaskRow → "담당자를 바꿨습니다" / "담당자를 지정했습니다"
- **실패:** `400` / `403` / `404` / `409 TASK_LOCKED`

### 6.11 DELETE `/api/tasks/{taskId}` — 업무 삭제

- **화면 · 기능:** SCR-09 "삭제" → M-03(완료된 업무는 다른 확인 창, U-22) / C7
- **권한:** `canDelete`. 다른 사람이 잠갔으면 거부(O-8)
- **처리:** `task` 행을 지웁니다. 댓글과 이력은 CASCADE로 함께 지워집니다(D-3, erd DB-3)
- **성공 `204`** → SCR-07, "업무를 삭제했습니다"
- **실패:** `403` / `404` / `409 TASK_LOCKED`

---

## 7. 댓글

### 7.1 POST `/api/tasks/{taskId}/comments` — 댓글 작성

- **화면 · 기능:** SCR-09 댓글 입력칸 "등록" / D1
- **권한:** 그 업무 팀의 현재 팀원 누구나. 잠금과 관계없음(O-8)
- **Request Body**

  | 필드 | 자료형 | 필수 | 검증 | 오류 문구 |
  |---|---|:-:|---|---|
  | `body` | string | ✅ | 1~500자 | "내용을 입력해 주세요" / "500자 이하로 입력해 주세요" |

- **성공 `201` — Comment**

  | 필드 | 자료형 | 필수 | 컬럼 |
  |---|---|:-:|---|
  | `id` | number | ✅ | `comment.id` |
  | `author` | Person | ✅ | `comment.author_id` |
  | `body` | string | ✅ | `comment.body` |
  | `createdAt` | string(datetime) | ✅ | `comment.created_at` |
  | `editedAt` | string(datetime) \| null | ✅ | `comment.edited_at`. 있으면 "(수정됨)"(U-20) |
  | `canEdit` | boolean | ✅ | 내가 작성자(현재 팀원) |
  | `canDelete` | boolean | ✅ | 내가 작성자이거나 팀장 |

  ```json
  { "id": 55, "author": { "userId": 3, "displayName": "김민지", "state": "MEMBER" },
    "body": "자료 링크 공유합니다", "createdAt": "2026-12-22T05:20:00Z",
    "editedAt": null, "canEdit": true, "canDelete": true }
  ```

- **실패:** `400` / `404`

### 7.2 PATCH `/api/comments/{commentId}` — 댓글 수정

- **화면 · 기능:** SCR-09 댓글 "수정" → 저장 / D2
- **Path Variable:** `commentId`
- **권한:** 현재 팀원인 작성자 본인만. 팀장도 다른 사람의 댓글은 고칠 수 없음
- **Request Body:** `body` (7.1과 같은 검증)
- **처리:** 내용을 바꾸고 `edited_at` = 지금. 내용이 같아도 같은 처리를 합니다(화면은 저장을 누를 때만 요청)
- **성공 `200`:** Comment
- **실패:** `400` / `403` / `404`

### 7.3 DELETE `/api/comments/{commentId}` — 댓글 삭제

- **화면 · 기능:** SCR-09 댓글 "삭제" → M-03 / D3
- **권한:** 현재 팀원인 작성자 본인, 또는 팀장. 떠난 팀원의 댓글은 팀장만
- **처리:** 행을 지웁니다(흔적 없음, S-12)
- **성공 `204`**
- **실패:** `403` / `404`

---

## 8. 권한 요약 (prd 7.1과 대조)

| API | 비회원 | 팀원이 아님 | 그 외 팀원 | 등록자 | 담당자 | 팀장 |
|---|:-:|:-:|:-:|:-:|:-:|:-:|
| 6.4 업무 등록 | 401 | 404 | ✅ (담당자 없이) | — | — | ✅ |
| 6.10 담당자 | 401 | 404 | 403 | 403 | 403 | ✅ |
| 6.9 상태 변경 | 401 | 404 | 403 | 403 | ✅ | ✅ |
| 6.9 미배정 업무 상태 | 401 | 404 | 403 | 403 | — | ✅ |
| 6.6·6.8 내용 수정 | 401 | 404 | 403 | ✅ | ✅ | ✅ |
| 6.11 업무 삭제 | 401 | 404 | 403 | 미배정일 때만 ✅ | 403 | ✅ |
| 6.7 다른 사람 잠금 풀기 | 401 | 404 | 403 | 403 | 403 | ✅ |
| 7.1 댓글 작성 | 401 | 404 | ✅ | ✅ | ✅ | ✅ |
| 7.2 댓글 수정 | 401 | 404 | 본인 것만 | 본인 것만 | 본인 것만 | 본인 것만 |
| 7.3 댓글 삭제 | 401 | 404 | 본인 것만 | 본인 것만 | 본인 것만 | 모든 댓글 |
| 6.2 대시보드, 6.3 목록, 6.5 상세 | 401 | 404 | ✅ | ✅ | ✅ | ✅ |
| 5.6 초대 링크 | 401 | 404 | ✅ | ✅ | ✅ | ✅ |
| 5.7 재발급, 5.11 위임, 5.12 내보내기, 5.4 팀 정보 | 401 | 404 | 403 | 403 | 403 | ✅ |
| 5.5 팀 삭제 | 401 | 404 | 403 | 403 | 403 | 혼자일 때만 ✅ |
| 5.13 나가기 | 401 | 404 | ✅ | ✅ | ✅ | 403 |

- "등록자"·"담당자"는 현재 팀원일 때만입니다. 떠나면 "팀원이 아님"(404)이 됩니다(R-P4)
- 잠금(409 TASK_LOCKED)은 이 표와 따로 적용합니다: 다른 사람이 잠갔으면 6.8·6.9·6.10·6.11이 거부됩니다
- 이 표의 모든 칸을 서버 테스트로 확인합니다(prd 8장)

---

## 9. 테이블 컬럼과 API 필드

이름이 그대로 대응하는 것(예: `task.title` ↔ `title`, `due_date` ↔ `dueDate`처럼 snake_case → camelCase만 바뀌는 것)은 빼고, **이름이나 모양이 다른 것**만 적었습니다.

| 테이블.컬럼 | API 필드 | 관계 |
|---|---|---|
| `users.id` | `id`(Me), `userId`(Person·MemberOption·요청) | 같은 값 |
| `users.email` | `email`(Me, 본인만) / `maskedEmail` | 다른 사람에게는 가린 값만 보냄(P-8) |
| `users.password_hash` | — | 보내지 않음. 요청의 `password`·`currentPassword`·`newPassword`를 해시해 비교·저장 |
| `users.name` | `name` / `displayName` | `displayName`은 이름 + 상태 표시를 서버가 만든 값(2.1) |
| `users.agreed_at` | 요청의 `agreePrivacy`·`agreeTerms`·`agreeAge` | 셋 다 `true`일 때 지금 시각을 저장. 응답에는 보내지 않음(T-14) |
| `users.withdrawn_at` | `state: "WITHDRAWN"` | 탈퇴했으면 Person의 상태 |
| `users.last_heartbeat_at` | `online` | 2분 안이고 로그아웃보다 뒤면 `true`(T-9) |
| `users.last_seen_at`, `last_heartbeat_at` | `lastSeenAt` | 둘 중 늦은 값. 접속 중이면 `null` |
| `users.last_seen_at`(팀장) | `leaderAbsent` | 14일 이상이면 `true`(O-3) |
| `attempt_failure.*` | — | 보내지 않음. 결과만 `LOGIN_FAILED`·`LOGIN_RATE_LIMITED`·`TOO_MANY_ATTEMPTS`로 |
| `team.invite_code` | `inviteCode`, Path의 `{code}` | DB는 `7KQ2M9XA`, API는 `7KQ2-M9XA`. 받을 때는 하이픈을 빼고 대문자로(API-2) |
| `team_member.role` | `myRole`, `isLeader`, `members[].role` | `isLeader` = `role == LEADER` |
| `team_member.left_at` | `state: "LEFT"` | 값이 있으면 떠난 팀원. 현재 팀원 목록에서는 뺌 |
| `team_member.joined_at` | — | 보내지 않음. 목록 순서에만 씀 |
| `team_member.leader_team_id` | — | DB 전용(erd DB-6) |
| `task.assignee_id` | `assignee`(Person), 요청의 `assigneeId` | 응답은 사람 객체, 요청은 id. `null` = 미배정 |
| `task.creator_id` | `creator`(Person) | |
| `task.team_id` | Path의 `{teamId}`, `team`(object) | |
| `task.lock_holder_id` | `lock.lockedBy`, `lock.lockedByMe` | 만료된 잠금은 `lock: null` |
| `task.lock_token` | `lockToken` | 잠금을 잡은 사람에게만 6.6 응답으로 보냄. 6.5에는 넣지 않음 |
| `task.lock_expires_at` | `lock.expiresAt`, `expiresAt` | |
| `task.due_date`, `task.status` | `badge`, `section` | 서버가 KST 오늘과 비교해 계산(C8). 저장하지 않음 |
| `comment.author_id` | `author`(Person) | |
| `comment.edited_at` | `editedAt` | 값이 있으면 "(수정됨)" |
| `task_history.actor_id` | `actor`(Person) | |
| `task_history.is_auto` | `auto` | |
| `task_history.old_assignee_id`, `new_assignee_id` | `oldAssignee`, `newAssignee`(Person) | |
| (계산) | `counts`, `memberStats`, `summary`, `permissions`, `can*` | 저장하지 않음. 요청할 때 계산 |

---

## 10. 남은 것

- **heartbeat가 로그인 유지 기간을 늘릴지:** architecture 10장. API 모양은 바뀌지 않습니다
- ~~편집 중 잠금 남은 시간 표시~~ → 정함: 표시하지 않음(ui-spec U-39). API는 그대로입니다
- ~~완료율 % 반올림 방식~~ → 정함: 화면이 버림으로 계산(ui-spec U-38). 서버는 `done`과 `total`만 보냅니다(6.2)
