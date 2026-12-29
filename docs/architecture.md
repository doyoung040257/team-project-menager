# 팀플랜 시스템 설계 — 첫 버전

> **기준 문서:** [prd.md](./prd.md) · [features.md](./features.md) · [policies.md](./policies.md) · [ui-spec.md](./ui-spec.md) · [design-guide.md](./design-guide.md) · `prototype/`
> **기술 스택:** Next.js(프론트엔드) · Spring Boot(백엔드) · Spring Data JPA · MySQL
> **작성 시점:** 2026-12-23
> **상태:** 설계 확정(개발 시 결정할 내용 T-1~T-20 결정, 2026-12-23). 개발 프로젝트는 아직 만들지 않았습니다. 남은 결정은 10장에 있습니다
> **결정 번호:** T-n은 이 문서에서 내린 기술 결정입니다(0장)
> **개정 (2026-12-28, 개발 시작):** T-19(접속 신호와 로그인 유지), T-20(프로젝트 생성 값), 8.1 비밀번호 설정 방식. 10장에서 heartbeat 결정 삭제
> **개정 (2026-12-23, 보안 검토):** T-16~T-18 추가, 실패 기록(2.1 AttemptFailure), 오류 처리(3.4), 보안(3.5), 화면 규칙(5.2), 잠금 획득 조건(6.2), 동시 변경(6.7)
> **범위 원칙:** 추가 서버(Redis, 메시지 큐, WebSocket 서버, 별도 인증 서버)는 두지 않습니다. 접속 상태, 편집 잠금, 로그인 제한, 세션은 MySQL과 주기적인 HTTP 요청으로 처리합니다. 추가하는 것은 Spring 라이브러리(Spring Security, Spring Session JDBC, Flyway)뿐입니다
> **기획 문서 반영:** 팀 색(G-3·G-5·G-6), 대시보드 숫자 카드(G-2), 이 문서의 T-3·T-4·T-5·T-8·T-9·T-14를 2026-12-23에 prd·features·policies·ui-spec에 반영했습니다(10.1, ui-spec 8.4)

---

## 0. 기술 결정

| # | 결정 | 이유 | 관련 |
|---|---|---|---|
| T-1 | ~~서버 세션 + 쿠키~~ → **인증은 JWT Bearer 토큰, Stateless**(Spring Security OAuth2 Resource Server, `JwtEncoder`·`JwtDecoder`, HS256). ~~토큰은 `Authorization: Bearer …` 헤더로만 받고 쿠키는 쓰지 않습니다~~ → **토큰은 HttpOnly 쿠키 `teamplan_token`으로만 주고받습니다**(T-22). 화면 JS는 토큰을 읽지 않습니다. `sub`는 회원 id, `iss`·`exp`·`iat`·서명을 검증합니다. 서명 키는 32바이트 이상 Base64(`teamplan.jwt.secret`) | 사용자가 정한 실습 방식 (2026-12-29 사용자 지시로 JWT 전환). 별도 인증 서버·외부 OAuth는 두지 않습니다. 이미 발급한 토큰은 서버가 끊을 수 없으므로 만료를 짧게 둡니다(T-3) | A2, A3, A4, A6 |
| T-2 | ~~세션은 Spring Session JDBC로 MySQL에 저장~~ → **서버 세션을 두지 않습니다**(T-1). 서명 키가 같으면 서버를 다시 시작해도 토큰이 유효합니다 | (2026-12-29 사용자 지시로 JWT 전환) | S-2 |
| T-3 | ~~마지막 사용 후 14일, 쓸 때마다 연장~~ → **토큰 만료는 발급 후 60분 고정**이고 연장하지 않습니다. 만료되면 다시 로그인합니다(리프레시 토큰 없음) | 토큰을 서버에서 끊을 수 없어 노출 시간을 짧게 둡니다 (2026-12-29, 사용자가 추천안 선택) | S-2, R-A11 |
| T-4 | **로그인에 5번 연속 실패하면 10분 동안 제한**합니다. 성공하면 실패 횟수를 0으로 돌립니다 | 오타에는 여유를 두고, 비밀번호를 계속 넣어 보는 시도는 늦춥니다. 영구 잠금은 하지 않습니다 | S-3, R-A11 |
| T-5 | ~~비밀번호를 바꾸면 다른 세션을 모두 끝냄~~ → **JWT 전환으로 보류.** 이미 발급한 토큰은 만료(60분)까지 유효합니다. 비밀번호 변경(A6)을 만들 때 다시 정합니다 | (2026-12-29 사용자 지시로 JWT 전환) | A6 |
| T-6 | **Next.js rewrites 프록시로 연결**합니다. 브라우저는 Next.js 주소에만 요청합니다(같은 출처라 쿠키가 그대로 오감). 백엔드 CORS는 Next.js 주소(`teamplan.cors.allowed-origins`, 기본 `http://localhost:3000`)와 ~~`Authorization`·~~`Content-Type` 헤더, GET·POST·PATCH·DELETE만 허용합니다(다른 출처의 credentials 허용 안 함). 허용 목록에 없는 `Origin`의 요청은 403입니다(T-7) | 같은 출처라 프록시로는 CORS가 필요 없지만, 직접 호출에 대비해 최소로 엽니다 (2026-12-29 사용자 지시로 JWT 전환) | 8장 |
| T-7 | ~~CSRF 쿠키 토큰~~ → ~~CSRF 보호는 끕니다(헤더 인증)~~ → **CSRF 토큰은 쓰지 않고 `SameSite=Strict` 쿠키 + Origin 확인으로 막습니다.** 다른 사이트에서 보낸 요청에는 브라우저가 로그인 쿠키를 싣지 않고, 다른 출처의 `Origin`은 CORS 설정(T-6)이 403으로 거절합니다. 요청 본문은 JSON만 받습니다 | 2026-12-29 쿠키 전환(T-22). 이 서비스는 화면과 API가 같은 사이트라 Strict로 충분합니다 | 3.5 |
| T-8 | **편집 잠금은 10분 뒤 자동으로 풉니다**(잠근 시각부터) | 제목·설명·마감일만 고치므로 충분하고, 창을 닫고 떠난 사람 때문에 오래 기다리지 않습니다 | O-11, R-T10 |
| T-9 | **접속 신호는 1분마다 보내고, 2분 동안 오지 않으면 "접속 중"에서 뺍니다** | 접속 상태는 분 단위로만 보여 줍니다. 신호를 한 번 놓쳐도 바로 빠지지 않습니다 | R-A14, U-26 |
| T-10 | **테이블은 처음부터 Flyway로 만들고 바꿉니다.** JPA는 `ddl-auto=validate`로 Entity와 테이블이 맞는지만 확인합니다 | 배포된 DB의 데이터를 지키면서 테이블을 바꿀 수 있고, 변경 기록이 SQL 파일로 남습니다 | 8장 |
| T-11 | **자동 테스트는 로컬 MySQL의 테스트용 DB(`teamplan_test`)**로 돌립니다 | 잠금 획득의 조건부 update와 Flyway SQL이 실제와 같게 동작하는지 확인합니다 | 9장 |
| T-12 | **업무 탭의 필터와 정렬은 화면에서 처리**합니다. 서버는 팀 업무 전체를 한 번에 줍니다 | 팀당 업무가 최대 500개라 충분하고, 필터를 바꿀 때마다 요청하지 않아 반응이 빠릅니다 | C2, U-17 |
| T-13 | **팀장은 TeamMember.role로 저장**합니다. 팀장이 1명이라는 것은 Service가 보장합니다 | 위임·나가기·복귀가 모두 멤버십과 함께 움직입니다 | B7, R-M4 |
| T-14 | **가입 동의는 동의 시각(`agreedAt`) 하나만 User에 저장**합니다. 세 동의는 함께 받으므로 시각은 하나입니다. 약관 버전 관리는 약관을 처음 바꿀 때 추가합니다 | 누가 언제 동의했는지 남기면서 수집 항목을 늘리지 않습니다 | O-5, R-A12 |
| T-15 | **운영자 작업은 명령줄로 실행**합니다. 백엔드를 `admin` 프로필로 실행하면 명령 하나를 처리하고 끝납니다(`ApplicationRunner`). 서비스와 같은 Service 메서드(B7 팀장 위임, A4 탈퇴)를 부릅니다 | 인터넷에 열리는 관리용 주소가 없어 안전하고, DB를 직접 고치지 않아 이력·떠난 팀원 처리 규칙이 지켜집니다 | R-O1, R-O2, R-O4 |
| T-16 | **접속 IP는 Next.js가 붙여 보내는 `X-Forwarded-For`에서 읽습니다.** Spring은 바로 앞의 Next.js(로컬은 `localhost`, 배포 때는 그 서버 주소)만 믿고(`server.forward-headers-strategy` + 신뢰 프록시 목록), 그 밖에서 온 헤더는 무시합니다 | 프록시(T-6) 뒤에서는 모든 요청이 Next.js 주소로 보여, 그대로 세면 한 사람의 실패로 모두가 막힙니다. 아무나 헤더를 꾸며 제한을 피하지도 못하게 합니다 | S-18 |
| T-17 | **24시간 지난 실패 기록은 하루 한 번 백엔드 안의 예약 작업(`@Scheduled`)이 지웁니다.** 지우기 전이라도 24시간 지난 행은 없는 것으로 봅니다 | 추가 서버 없이 보관 기간(O-12)을 지킵니다 | O-12 |
| T-18 | **팀 데이터를 바꾸는 처리는 `team` 행을 먼저 잠그고(`SELECT … FOR UPDATE`), 바꿀 `task`도 쓰기 잠금(`PESSIMISTIC_WRITE`)으로 읽습니다.** 잠그는 순서는 team → users → task입니다 | 같은 업무를 동시에 바꿀 때 한쪽 변경이 사라지거나, 떠난 팀원이 미완료 업무의 담당자로 남는 일을 막습니다(6.7). 팀원이 최대 10명이라 기다림이 거의 없습니다 | S-13, R-M5, O-8 |
| T-19 | ~~접속 신호(heartbeat)도 사용으로 셉니다~~ → **JWT 전환(T-3)으로 해당 없음.** 접속 신호는 토큰 만료를 늘리지 않습니다 | 며칠에 한 번 들어오는 서비스에서 탭을 열어 둔 채 로그아웃되는 불편이 없고, 따로 만들 것이 없습니다 (2026-12-28, 추천안 선택) | T-3, T-9 |
| T-20 | **프로젝트 생성 값:** 백엔드는 Java 21, Spring Boot 4.1.4(Gradle Groovy, 기본 패키지 `com.teamplan`), Lombok. 패키지는 controller·service·repository·dto·entity로 나눕니다. 프론트엔드는 CLAUDE.md 개발 규칙에 따라 Next.js 16.5 App Router + JavaScript(npm)로 만들었습니다 | 사용자가 정한 CLAUDE.md 개발 규칙. 4.1.x 중 Spring Initializr가 제공하는 정식 버전이 4.1.4입니다 (2026-12-28 개정) | 8장, development-plan 0장 |
| T-22 | **로그인 쿠키:** 이름 `teamplan_token`, 값은 JWT, `HttpOnly`, `SameSite=Strict`, `Path=/api`, `Max-Age` = 토큰 유효 시간(60분, T-3), `Secure`는 `teamplan.auth-cookie.secure`(로컬 http는 false, 배포는 true). 로그인(4.2)이 쿠키를 주고 로그아웃(4.3)이 지웁니다. 가입(4.1)은 쿠키를 주지 않습니다(ui-spec U-41). 서버는 쿠키에서만 토큰을 읽고 `Authorization` 헤더는 보지 않습니다. 가입·로그인·로그아웃 요청은 쿠키가 만료됐어도 막히지 않게 토큰을 읽지 않습니다 | 2026-12-29 사용자 지시: 새로 고쳐도 로그인 유지. 화면 메모리 보관(ui-spec U-40 이전)은 새로 고치면 풀리고, 화면이 쓰는 저장소(localStorage·일반 쿠키)는 XSS에 토큰이 드러나 HttpOnly 쿠키를 고름 | A2, A3 |
| T-21 | **JPA Entity는 FK를 `Long` id 필드로 매핑하고 `@ManyToOne` 등 연관관계는 두지 않습니다.** Entity는 users·team·team_member·task·task_history 5개이며 컬럼 이름을 `@Column(name)`으로 적고, 정해진 값은 `@Enumerated(EnumType.STRING)`입니다. `team_member.leader_team_id`는 매핑하지 않습니다(erd DB-6). comment·attempt_failure Entity는 그 기능(W-16, 로그인)을 만들 때 더합니다 | 기존 데이터 모델과 Service 코드를 그대로 쓰고, 지연 로딩·N+1 같은 연관관계 문제를 만들지 않습니다. 화면에 필요한 사람 정보는 지금처럼 Service가 id로 찾아 붙입니다 (2026-12-28, 사용자 지시: 불필요한 연관관계 금지) | erd 1.2, CLAUDE.md 개발 규칙 |

---

## 1. 전체 구조

```
 브라우저
   │  http://localhost:3000
   ▼
┌──────────────────────┐   /api/* 요청은 그대로 넘김 (rewrites)
│ Next.js  :3000       │ ───────────────────────────────┐
│ 화면 · 라우팅 · 화면 상태 │                                │
└──────────────────────┘                                ▼
                                          ┌──────────────────────────┐
                                          │ Spring Boot  :8080        │
                                          │ Controller → Service      │
                                          │      → Repository (JPA)   │
                                          └────────────┬─────────────┘
                                                       │ JDBC
                                                       ▼
                                          ┌──────────────────────────┐
                                          │ MySQL  :3306  (teamplan)  │
                                          └──────────────────────────┘
```

| 기술 | 맡는 일 | 맡지 않는 일 |
|---|---|---|
| **Next.js** | 화면(SCR·M·E), 주소와 화면 이동, 화면 상태(필터, 토글, 폼, 모달, 편집 초안), 1차 입력 검증과 글자 수 표시(S-14), 디자인 변수와 공통 요소(design-guide), API 호출과 오류 표시 | 권한 판단, 지연·임박 계산, 집계 같은 비즈니스 규칙. 화면은 서버가 준 결과를 보여 줍니다 |
| **Spring Boot** | 인증, 권한 검사(P-1~P-6), 서버 입력 검증(R-I2), 모든 비즈니스 규칙(떠난 팀원 처리, 편집 잠금, 이력 기록 등), 계산(지연·임박, 대시보드, 표시 이름, 가린 이메일), 트랜잭션(S-13) | 화면 그리기 |
| **Spring Data JPA** | Entity와 테이블 연결, Repository 조회, 조건부 갱신(잠금 획득) | 규칙 판단(Service가 함) |
| **MySQL** | 2장의 저장 데이터, 로그인 세션(Spring Session JDBC, T-2), 테이블 변경 기록(Flyway, T-10) | 계산 결과 저장(지연·임박, 집계는 저장하지 않음) |

**원칙**
- 규칙은 서버 한 곳에만 둡니다. 화면은 서버가 응답에 담아 준 권한 플래그와 계산 결과로 버튼을 숨기거나 보여 줍니다(P-5)
- 화면에서 하는 입력 검증은 사용자 편의를 위한 것이고, 서버가 같은 검증을 다시 합니다(R-I2)

---

## 2. 저장 데이터 (Entity)

### 2.1 Entity 목록

| Entity | 주요 필드 | 근거와 주의점 |
|---|---|---|
| **User** | id, email, passwordHash, name, agreedAt, withdrawnAt, lastSeenAt, lastHeartbeatAt, createdAt | email은 소문자로 저장합니다(S-6). 탈퇴하면 email과 name을 비우고 withdrawnAt을 기록합니다(R-A4). 이메일 중복은 **탈퇴하지 않은 계정끼리만** 검사합니다(S-5). agreedAt은 필수 동의 3개를 받은 시각입니다(T-14) |
| **AttemptFailure** | kind, subjectKey, failCount, lockedUntil, lastFailedAt | 실패 기록(S-3, S-18, U-28). kind는 LOGIN(이메일별, 없는 이메일도 셈)·PASSWORD_CHECK(계정별)·INVITE(접속 IP별, T-16). 5번째 실패에 lockedUntil = 지금 + 10분, 성공하면 행을 지웁니다(T-4). 실패 횟수는 문장 하나로 올립니다(erd 3.2). 24시간 지나면 지웁니다(O-12, T-17) |
| **Team** | id, name, description, color, inviteCode, createdAt | color는 8가지 중 하나(G-3). 재발급하면 inviteCode를 덮어씁니다. 만료된 링크와 없는 링크는 같은 문구로 안내하므로(ui-spec 6.4) 예전 코드는 보관하지 않습니다 |
| **TeamMember** | id, team, user, role, joinedAt, leftAt | (team, user) 한 쌍에 한 행만 둡니다. 떠나면 leftAt을 기록하고, 복귀하면 같은 행의 leftAt을 비우고 joinedAt을 갱신합니다(S-7, D-1). 팀장은 role=LEADER인 현재 팀원 1명입니다(B7, T-13). 복귀하면 role은 MEMBER입니다. 테이블의 생성 컬럼 `leader_team_id`(팀장 1명 제약, erd DB-5)는 Entity에 매핑하지 않습니다(DB-6) |
| **Task** | id, team, title, description, dueDate, status, assignee, creator, createdAt, lockHolder, lockToken, lockExpiresAt | dueDate는 날짜만 저장합니다(`LocalDate`). assignee는 비어 있을 수 있습니다(미배정). createdAt은 "등록순" 정렬에 씁니다(U-17). 잠금 필드 3개는 편집 잠금(O-8, O-11)용이고, lockExpiresAt = 잠근 시각 + 10분입니다(T-8) |
| **Comment** | id, task, author, body, createdAt, editedAt | editedAt이 있으면 "(수정됨)"을 표시합니다(U-20). 삭제하면 행을 지웁니다(S-12) |
| **TaskHistory** | id, task, actor, auto, type, oldStatus·newStatus, oldAssignee·newAssignee, oldDueDate·newDueDate, createdAt | type은 등록·상태·담당자·마감일이고, 종류에 맞는 항목별 컬럼만 채웁니다(erd DB-2). 등록 줄에는 처음 마감일과 처음 담당자를 넣습니다(S-11). 수정·삭제하는 기능은 만들지 않습니다(D-3) |

**Enum:** `TeamRole`(LEADER, MEMBER) · `TaskStatus`(TODO, DOING, DONE) · `HistoryType`(CREATED, STATUS, ASSIGNEE, DUE_DATE) · `TeamColor`(8가지, design-guide 2.6)

**Entity가 아닌 테이블**
- Spring Session JDBC의 세션 테이블(`SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES`, T-2). 세션에 사용자 id를 이름(principal name)으로 남겨, 한 사용자의 세션을 찾아 끝낼 수 있게 합니다(T-5, 탈퇴)
- Flyway의 변경 기록 테이블(`flyway_schema_history`, T-10)
- 모든 테이블은 `backend/src/main/resources/db/migration`의 SQL 파일(`V1__init.sql`부터)로 만듭니다

### 2.2 저장 규칙

- **사람은 id로만 저장합니다.** 이름의 복사본을 업무·댓글·이력에 따로 저장하지 않습니다. 그래야 이름을 바꾸면 과거 기록에도 새 이름이 보이고(A5), 복귀하면 "(나간 팀원)"이 사라집니다(O-1). 표시 이름은 읽을 때 Service가 만듭니다(3.3)
- **이력의 이전 값과 새 값**은 항목별 컬럼에 제 자료형으로 저장합니다. 담당자는 사용자 FK, 상태는 enum 이름, 마감일은 DATE입니다(erd DB-2). 표시할 때 이름과 날짜 형식으로 바꿉니다
- **컬럼, 자료형, 제약조건은 [erd.md](./erd.md)를 따릅니다**
- **저장하지 않는 것:** 지연·임박, 대시보드 숫자(날짜와 데이터에 따라 바뀌기 때문), 팀 정보 변경 이력(P-7, G-6)
- **함께 삭제하는 범위**
  - 업무를 삭제하면 그 업무의 댓글과 이력도 삭제합니다(C7, D-3). DB의 ON DELETE CASCADE(erd DB-3)
  - 팀을 삭제하면 업무, 댓글, 이력, 멤버십을 모두 삭제합니다(B9). 업무·댓글·이력은 CASCADE, 멤버십은 Service가 팀 삭제 직전에 지웁니다(erd DB-3, DB-5)
  - 탈퇴는 행을 지우지 않습니다. 개인정보만 비웁니다(R-A4)
- **한도 검사**(O-7)는 저장 전에 개수를 세어 확인합니다. 현재 팀원 10명, 소속 팀 10개, 팀당 업무 500개

---

## 3. 백엔드 코드 구조

### 3.1 패키지

도메인마다 패키지를 나누고, 그 안에 계층별 클래스를 둡니다.

```
backend/src/main/java/.../teamplan
├── auth        로그인·가입·로그아웃, 실패 기록(로그인·비밀번호 확인·초대 링크)
├── account     내 정보(이름·비밀번호 변경, 탈퇴, 접속 신호)
├── team        팀 생성·조회·수정·삭제, 내 팀 목록
├── member      팀원 목록, 팀장 위임, 내보내기, 나가기, 떠난 팀원 처리(B10)
├── invite      초대 코드 조회·참여·재발급
├── task        업무 등록·조회·수정·삭제, 상태, 담당자, 편집 잠금
├── comment     댓글
├── history     이력 기록·조회
├── dashboard   팀 대시보드 집계
├── mytask      내 업무
├── admin       운영자 명령 (admin 프로필에서만 켜짐, T-15)
└── common      security, exception, time(Clock·KST), validation, 표시 이름·가린 이메일
```

### 3.2 계층별 역할

| 계층 | 하는 일 | 하지 않는 일 |
|---|---|---|
| **Controller** | URL과 HTTP 메서드 연결, 요청 DTO 검증(`@Valid`), 로그인한 사용자 꺼내기, Service 호출, 응답 DTO 반환 | 권한 판단, 규칙 판단, Entity 직접 반환 |
| **Service** | 기능 하나를 트랜잭션 하나로 처리(`@Transactional`, S-13). 권한 검사, 규칙 적용, 이력 기록, 계산, Entity를 응답 DTO로 바꾸기 | HTTP 다루기(요청·응답 객체를 받지 않음) |
| **Repository** | `JpaRepository`를 상속하고 필요한 조회만 추가 | 규칙 판단 |
| **DTO** | 요청 DTO(입력 칸과 검증 어노테이션), 응답 DTO(화면이 그릴 값). Java `record`로 만듭니다 | 비즈니스 메서드 |
| **Entity** | 테이블과 연결, 자기 상태를 바꾸는 메서드(`Task.changeStatus`, `Task.assign`, `TeamMember.leave`, `TeamMember.rejoin`, `Comment.edit`) | 공개 setter. 값은 메서드를 거쳐서만 바꿉니다 |

### 3.3 여러 Service가 같이 쓰는 부품

| 부품 | 역할 | 쓰는 곳 |
|---|---|---|
| `TeamAccessChecker` | 현재 팀원인지 확인. 아니면 404로 처리(E-01, P-1). 팀장인지 확인 | 팀 화면의 모든 API |
| `TaskPermission` | 권한표(prd 7.1)와 P-2·P-4를 한 곳에서 판단. 응답 DTO의 권한 플래그도 여기서 만듭니다 | task, comment |
| `TaskLockService` | 잠금 획득·해제·확인, 만료 판단(4.3, 6.2) | C4~C7, B10 |
| `HistoryRecorder` | 이력 한 줄 저장. 자동 변경이면 auto=true(S-10) | C1, C4, C5, C6, B10 |
| `MemberDepartureService` | 떠난 팀원 처리(B10): leftAt 기록, 미완료 담당 업무를 미배정으로, "(자동)" 이력, 그 사람이 잡은 잠금 해제 | B6, B8, A4 |
| `DeadlineCalculator` | KST 기준 오늘로 지연·임박·D-day 판정(C8, S-9, U-29). `Clock`을 주입받아 테스트에서 날짜를 고정합니다 | mytask, task, dashboard |
| `MemberDisplayResolver` | 표시 이름 만들기: `이름` / `이름 (나간 팀원)` / `(탈퇴한 사용자)` / `미배정` / `이름 (자동)`(ui-spec 5.2). 팀 안에 같은 이름이 있으면 가린 이메일을 붙입니다(U-4) | 목록, 상세, 댓글, 이력, 대시보드 |
| `EmailMasker` | 앞 3글자 + `***` + `@도메인`, 앞부분이 3글자 이하면 첫 글자만(P-8) | member, 담당자 선택 목록 |

### 3.4 오류 응답

모든 오류는 같은 형식으로 보냅니다. 화면은 `fieldErrors`를 해당 칸 아래에, 나머지는 안내 메시지나 해당 위치에 보여 줍니다(S-14, ui-spec 5.5).

```json
{
  "code": "VALIDATION",
  "message": "입력 내용을 확인해 주세요",
  "fieldErrors": [{ "field": "title", "message": "제목을 입력해 주세요" }],
  "details": null
}
```

| code | HTTP | 상황 | 화면 처리 |
|---|---|---|---|
| VALIDATION | 400 | 입력 규칙 위반 | 칸 아래 표시 |
| UNAUTHENTICATED | 401 | 로그인하지 않음 | `/login?next=원래주소`로 이동(E-02) |
| LOGIN_FAILED | 401 | 로그인 실패 | "이메일 또는 비밀번호가 올바르지 않습니다"(S-1) |
| LOGIN_RATE_LIMITED | 429 | 연속 실패로 일시 제한 | "로그인 시도가 너무 많습니다…"(S-3) |
| FORBIDDEN | 403 | 권한 없음 | "권한이 없습니다" + 화면 다시 불러오기(E-03) |
| NOT_FOUND | 404 | 없는 대상, **현재 팀원이 아닌 팀의 대상** | E-01. 존재 여부를 구분하지 않습니다(P-1) |
| TASK_LOCKED | 409 | 다른 사람이 수정 중 | "○○ 님이 수정 중입니다…". 응답에 수정 중인 사람 이름을 담습니다(U-23) |
| LOCK_LOST | 409 | 잠금이 풀린 뒤 저장 | 편집 영역 위 안내, 입력 내용 유지(U-24) |
| LIMIT_EXCEEDED | 409 | 한도 초과(O-7) | 모달 안 또는 SCR-04 |
| INVITE_INVALID | 404 | 재발급·없는 링크·삭제된 팀 | SCR-04 |
| LEADER_TRANSFER_REQUIRED | 409 | 다른 팀원이 있는 팀의 팀장이 탈퇴 시도(팀장의 나가기는 화면에서 숨기므로 FORBIDDEN, api-spec API-4) | M-04에 팀 목록(응답에 담음) |
| TOO_MANY_ATTEMPTS | 429 | 현재 비밀번호 확인·초대 링크 확인을 5번 연속 실패해 10분 제한(S-18) | "비밀번호를 여러 번 틀렸습니다…" / SCR-04 "초대 링크 확인을 너무 많이 시도했습니다…"(U-36) |
| PROCESS_FAILED | 500 | 처리 실패·서버 오류 | "처리하지 못했습니다. 아무것도 바뀌지 않았으니…"(E-04) |

- 처리는 `@RestControllerAdvice` 하나에서 예외를 위 형식으로 바꿉니다
- `details`에는 코드별 추가 정보(수정 중인 사람, 넘겨야 할 팀 목록, 넘은 한도)를 담고, 없으면 `null`입니다(api-spec API-3, 1.5)
- 트랜잭션 안에서 예외가 나면 모두 취소되므로 "아무것도 바뀌지 않았다"는 안내가 사실이 됩니다(S-13)
- Spring Security가 거부한 요청(로그인 안 됨, CSRF 토큰 없음)도 같은 형식으로 답하도록 인증 실패·접근 거부 처리기를 둡니다. 기본 로그인 화면과 다른 곳으로 보내기(redirect)는 끕니다
- **예외를 오류 코드로 바꾸는 규칙:** 동시 가입으로 이메일 UNIQUE에 걸림 → `VALIDATION`(email "이미 가입된 이메일입니다") / 그 밖의 제약 위반(팀장 1명, 떠난 사람은 팀장 불가, 팀 삭제 중 FK) → `FORBIDDEN`(화면을 다시 불러오면 바뀐 상태가 보임, E-03) / 형식이 틀린 JSON·없는 상태 값·자료형 오류 → `VALIDATION` / 주소의 id가 숫자가 아님 → `NOT_FOUND`. 정말 예상하지 못한 오류만 `PROCESS_FAILED`

### 3.5 인증과 보안 (T-1~T-7)

> **2026-12-29 JWT 전환:** 아래 표 중 세션·쿠키·CSRF 관련 칸은 T-1~T-7의 바뀐 결정이 우선입니다. ~~가입·로그인은 성공하면 `accessToken`을 응답 본문으로 돌려주고, 이후 요청은 `Authorization: Bearer` 헤더로 보냅니다~~ → 로그인이 성공하면 JWT를 HttpOnly 쿠키로 주고 본문에는 내 정보만 담습니다(T-22, api-spec API-7). JWT 검증이 끝난 요청마다 `users`를 읽어 없거나 탈퇴한 계정이면 401입니다. 토큰에는 권한(역할) 클레임을 넣지 않습니다

| 항목 | 방식 |
|---|---|
| 로그인 | `/api/auth/login`이 JSON(email, password)을 받습니다. Service가 AttemptFailure(LOGIN)로 제한 여부를 확인하고(T-4), `PasswordEncoder`(BCrypt)로 비밀번호를 확인한 뒤, 세션에 로그인 정보를 저장합니다. 성공하면 세션 id를 새로 발급합니다(세션 고정 공격 방지) |
| 가입 | 비밀번호는 BCrypt로 저장합니다(A1). 가입이 끝나면 같은 방식으로 로그인 상태를 만듭니다 |
| 세션 | Spring Session JDBC(T-2). 마지막 요청 후 14일 동안 쓰지 않으면 만료됩니다(T-3). 쿠키는 `HttpOnly`, `SameSite=Lax`, 배포 환경에서는 `Secure` |
| 로그인한 사용자 꺼내기 | Controller는 `@AuthenticationPrincipal`로 사용자 id만 받습니다. 그 사람이 팀에서 무엇을 할 수 있는지는 Service가 판단합니다(3.3) |
| 로그인이 필요 없는 경로 | `POST /api/auth/signup`, `POST /api/auth/login`, `GET /api/invites/{code}`. 나머지는 모두 로그인 필요 |
| 로그아웃 | 세션을 지우고 마지막 접속 시각을 기록합니다(A3) |
| 비밀번호 변경 | 현재 세션만 남기고 그 사용자의 다른 세션을 모두 지웁니다(T-5) |
| 탈퇴 | 탈퇴 처리와 함께 그 사용자의 모든 세션을 지웁니다(A4) |
| CSRF | Spring Security CSRF 토큰, 쿠키 방식(`CookieCsrfTokenRepository`). 화면의 fetch 래퍼가 `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더에 담아 GET이 아닌 모든 요청에 보냅니다(T-7). 로그인과 가입 요청에도 적용합니다 |
| CORS | 설정하지 않습니다. 브라우저는 Next.js 주소에만 요청합니다(T-6) |
| 로그인 응답 시간 | 없는 이메일일 때도 미리 만든 가짜 해시로 BCrypt 비교를 한 번 합니다. 응답 시간으로 가입 여부를 알 수 없게 합니다(S-1) |
| 비밀번호 길이 | 8~64자 + UTF-8 72바이트 이하를 요청 DTO에서 검사합니다(S-19). BCrypt가 72바이트 뒤를 무시하기 때문입니다 |
| 시도 제한 | 로그인(LOGIN, 이메일), 현재 비밀번호 확인(PASSWORD_CHECK, 사용자 id), 초대 링크 확인(INVITE, 접속 IP, T-16)을 AttemptFailure 하나로 처리합니다. 제한 중이면 확인하지 않고 429 |
| 탈퇴한 계정 | 세션은 탈퇴 때 지우지만, 한 번 더 막기 위해 로그인 사용자를 읽을 때 `withdrawn_at`이 있으면 401로 처리합니다 |
| 세션에 넣지 않는 것 | 역할과 팀원 여부는 세션에 넣지 않고 요청마다 DB에서 확인합니다(내보내기·위임이 바로 반영됨) |
| 로그 | 이메일, 비밀번호, 요청 본문, 세션 id, 초대 코드를 로그에 남기지 않습니다. 사용자는 id로만 남깁니다 |

### 3.6 운영자 명령 (T-15)

- `admin` 프로필로 백엔드를 실행하면 웹 서버를 띄우지 않고 명령 하나를 처리한 뒤 끝납니다(`ApplicationRunner`). 서비스용 실행에서는 이 코드가 켜지지 않습니다
- 명령
  - `transfer-leader --team=<팀 id> --to=<사용자 id>`: 팀장 부재 시 팀장 변경(R-O4). B7과 같은 Service 메서드를 씁니다. 대상이 현재 팀원인지는 Service가 확인합니다
  - `delete-account --user=<사용자 id>`: 약관 위반 계정 삭제(R-O2). A4와 같은 처리입니다. 다른 팀원이 있는 팀의 팀장이면 거부하므로, 먼저 `transfer-leader`로 넘깁니다
  - 약관 위반 콘텐츠 삭제 방법은 절차가 정해지면 추가합니다(prd 10장 운영 준비)
- 비밀번호 확인과 권한 검사는 운영자 명령에서 건너뜁니다. 나머지 규칙(떠난 팀원 처리, 이력, 트랜잭션)은 서비스와 같습니다

---

## 4. API 목록

모든 경로 앞에 `/api`가 붙습니다. 로그인이 필요 없는 API는 🔓로 표시했습니다. **요청·응답 필드, 검증, 오류 예시는 [api-spec.md](./api-spec.md)를 따릅니다.**

### 4.1 계정

| 메서드 · 경로 | 기능 | 화면 | 비고 |
|---|---|---|---|
| 🔓 POST `/auth/signup` | A1 | SCR-02 | 가입 후 로그인 상태 |
| 🔓 POST `/auth/login` | A2 | SCR-01 | 실패 횟수 기록, 일시 제한 |
| POST `/auth/logout` | A3 | 계정 메뉴 | 마지막 접속 시각 기록 |
| GET `/auth/me` | — | 공통 틀 | 내 id, 이름, 전체 이메일(본인만) |
| PATCH `/me/name` | A5 | SCR-10 | |
| PATCH `/me/password` | A6 | SCR-10 | 현재 비밀번호 확인 |
| DELETE `/me` | A4 | M-04 | 본문에 비밀번호. 팀장 조건에 걸리면 LEADER_TRANSFER_REQUIRED + 팀 목록 |
| POST `/me/heartbeat` | R-A14 | 공통 틀 | 접속 신호(6.5) |

### 4.2 팀·초대·팀원

| 메서드 · 경로 | 기능 | 화면 | 비고 |
|---|---|---|---|
| GET `/teams` | B2 | 왼쪽 메뉴 | 팀 이름, 색, 내가 팀장인지 |
| POST `/teams` | B1 | M-01 | 이름, 설명, 색 |
| GET `/teams/{teamId}` | — | 팀 머리(6.6) | 이름, 설명, 색, 내 역할, 권한 플래그 |
| PATCH `/teams/{teamId}` | B11 | SCR-08 ① | 팀장만. 이력 없음 |
| DELETE `/teams/{teamId}` | B9 | SCR-08 ④ | 팀장 혼자일 때만 |
| GET `/teams/{teamId}/invite` | B3 | SCR-08 ② | 현재 초대 링크 |
| POST `/teams/{teamId}/invite/reissue` | B5 | SCR-08 ② | 팀장만 |
| 🔓 GET `/invites/{code}` | B4 | SCR-01·02 | 팀 이름만 반환(U-2). 쓸 수 없으면 INVITE_INVALID |
| POST `/invites/{code}/join` | B4 | 참여 처리 | 이미 팀원이면 그대로 성공, 복귀(D-1), 한도 |
| GET `/teams/{teamId}/members` | B2·O-10 | SCR-08 ③⑤ | 이름, 가린 이메일, 역할, 나, 접속 상태, 팀장 부재 여부, 현재 인원 "4/10" |
| POST `/teams/{teamId}/leader` | B7 | SCR-08 ③ | 본문에 새 팀장 id |
| DELETE `/teams/{teamId}/members/{userId}` | B6 | SCR-08 ③ | B10 + 링크 자동 재발급 |
| POST `/teams/{teamId}/leave` | B8 | SCR-08 ④ | 팀장은 거부 |

### 4.3 업무·댓글·보기

| 메서드 · 경로 | 기능 | 화면 | 비고 |
|---|---|---|---|
| GET `/me/tasks?includeDone=` | E1 | SCR-05 | 요약 숫자, 구역(지연·임박·그 이후·완료) |
| GET `/teams/{teamId}/dashboard` | E2 | SCR-06 | 숫자 카드 4개(G-2), 완료율, 주의할 업무, 팀원별 현황 |
| GET `/teams/{teamId}/tasks` | C2 | SCR-07 | 팀 업무 전체. 행마다 배지, 표시 이름, 권한 플래그, 등록 시각. 필터·정렬은 화면에서(T-12) |
| POST `/teams/{teamId}/tasks` | C1 | M-02 | 담당자는 팀장만 |
| GET `/tasks/{taskId}` | C3·F2 | SCR-09 | 업무, 권한 플래그, 잠금 상태, 댓글, 이력, 담당자 선택 목록 |
| POST `/tasks/{taskId}/lock` | C4 | SCR-09 "수정" | 잠금 토큰 반환. 다른 사람이 잡고 있으면 TASK_LOCKED |
| DELETE `/tasks/{taskId}/lock` | C4·U-24 | SCR-09 "취소", "수정 중단시키기" | 본인 잠금은 본인이, 다른 사람의 잠금은 팀장만 풉니다 |
| PATCH `/tasks/{taskId}` | C4 | SCR-09 편집 | 제목·설명·마감일 + 잠금 토큰. 저장하면 잠금 해제 |
| PATCH `/tasks/{taskId}/status` | C6 | SCR-05·07·09 | R-M6 포함 |
| PATCH `/tasks/{taskId}/assignee` | C5 | SCR-06·09 | 팀장만. null이면 해제(P-3) |
| DELETE `/tasks/{taskId}` | C7 | SCR-09 | 댓글·이력 함께 삭제 |
| POST `/tasks/{taskId}/comments` | D1 | SCR-09 | 잠금과 관계없음 |
| PATCH `/comments/{commentId}` | D2 | SCR-09 | 작성자 본인만 |
| DELETE `/comments/{commentId}` | D3 | SCR-09 | 작성자 본인, 팀장 |

- **화면이 없는 기능:** C8(DeadlineCalculator), B10(MemberDepartureService), F1(HistoryRecorder)은 API가 아니라 Service 안의 공통 처리입니다
- **운영 업무**(R-O2, R-O4): 관리 화면과 관리용 API를 만들지 않습니다. 명령줄로 실행합니다(3.6, T-15)
- 응답 DTO는 화면 하나를 그리는 데 필요한 값을 한 번에 담습니다. 예를 들어 `TaskDetailResponse`에는 업무, 권한 플래그(canEditContent, canChangeStatus, canAssign, canDelete, canForceUnlock), 잠금 상태(lockedBy, lockedByMe), 댓글 목록, 이력 목록이 들어갑니다

---

## 5. 프론트엔드 코드 구조

### 5.1 경로와 화면

App Router를 씁니다. 로그인 후 화면은 route group 하나로 묶어 공통 틀(왼쪽 메뉴, 계정 메뉴, 아래쪽 안내)을 layout에 둡니다.

| 경로 | 화면 | 비고 |
|---|---|---|
| `/login` | SCR-01 | `?invite=`, `?next=` 유지 |
| `/signup` | SCR-02 | `?invite=` 유지 |
| `/terms`, `/privacy` | SCR-03 | 로그인 여부와 관계없음, 새 탭 |
| `/invite/[code]` | 3.3 분기, 실패하면 SCR-04 | |
| `/` | SCR-05 내 업무 | 로그인 후 첫 화면 |
| `/teams/[teamId]` | SCR-06 대시보드 탭 | 팀에 들어가면 먼저 보임(U-7) |
| `/teams/[teamId]/tasks` | SCR-07 업무 탭 | `?assignee=`로 담당자 필터(대시보드에서 팀원 이름을 누를 때) |
| `/teams/[teamId]/members` | SCR-08 팀 탭 | |
| `/tasks/[taskId]` | SCR-09 업무 상세 | 고유 주소(U-9) |
| `/account` | SCR-10 계정 설정 | |
| 모달 | M-01~M-04 | 주소 없이 컴포넌트 상태로 엽니다 |
| 예외 | E-01(공통 컴포넌트), E-02(`/login?next=`), E-03·E-04(안내 메시지) | |

### 5.2 폴더

```
frontend/
├── app/                 경로와 페이지 (5.1)
├── components/
│   ├── ui/              공통 요소 (design-guide 5장): Button, Input, Select, StatusPill,
│   │                    DeadlineBadge, StatCard, ProgressBar, Tabs, Modal, ConfirmDialog,
│   │                    Toast, LockBar, Presence, EmptyState, TeamDot
│   ├── layout/          왼쪽 메뉴, 위쪽 막대, 공통 틀
│   └── <도메인>/         화면 부분 (my-tasks, dashboard, tasks, members, task-detail, account)
├── lib/
│   ├── api/             fetch 래퍼, 오류 코드 처리, 기능별 호출 함수
│   ├── types/           응답·요청 타입 (백엔드 DTO와 같은 모양)
│   └── format/          날짜 `2026.12.22`, 시각 `2026.12.22 14:03`, 상대 시간("3시간 전")
└── styles/              디자인 변수 (design-guide 11장)와 전역 스타일
```

- **디자인:** `prototype/styles.css`의 CSS 변수(`--color-*`, `--team-*` 등)를 전역 CSS로 옮겨 씁니다. Pretendard는 글꼴 파일을 함께 배포하고 `next/font/local`로 불러옵니다(design-guide 3.1)
- **API 호출:** `lib/api`의 fetch 래퍼 하나를 거칩니다. 같은 출처 `/api/...`로 보내고 쿠키를 함께 보냅니다. GET이 아닌 요청에는 `XSRF-TOKEN` 쿠키 값을 `X-XSRF-TOKEN` 헤더에 담습니다(T-7). 401이면 로그인 화면으로, 403이면 "권한이 없습니다"와 다시 불러오기, 그 밖의 코드는 호출한 화면이 처리합니다
- **데이터를 가져오는 곳:** 로그인 후 화면은 클라이언트 컴포넌트에서 가져옵니다. 검색 노출이 필요 없고, 로그인 쿠키가 브라우저에 있기 때문입니다. 서버 컴포넌트에서 Spring을 부르는 구조는 쓰지 않습니다
- **돌아갈 주소(`?next=`):** `/`로 시작하고 `//`로 시작하지 않는 서비스 안의 경로만 따릅니다. 그 밖의 값은 무시하고 SCR-05로 보냅니다(외부 사이트로 보내기 방지)
- **글 표시:** 업무 설명, 댓글, 이름, 팀 이름은 모두 글자 그대로 표시합니다. HTML로 해석하지 않고 `dangerouslySetInnerHTML`을 쓰지 않습니다. CSRF 토큰 쿠키를 화면 코드가 읽으므로 스크립트가 끼어들면 위험하기 때문입니다
- **같은 검사 규칙:** 화면의 입력 검사(글자 수, 비밀번호 64자·72바이트, 이름 괄호)는 서버와 같은 규칙을 씁니다(R-I2)
- **추가 라이브러리:** 상태 관리나 데이터 캐시 라이브러리는 두지 않고 React 상태로 시작합니다(10장)

### 5.3 화면 상태

서버에 저장하지 않고 화면에서만 관리하는 상태입니다.

| 상태 | 위치 | 근거 |
|---|---|---|
| 필터·정렬(상태, 담당자, 마감일순·등록순) | SCR-07. 받은 목록을 화면에서 걸러 정렬하고(T-12), 값은 주소의 query로 둡니다 | U-17 |
| "완료한 업무 보기" 토글(기본 꺼짐) | SCR-05 | U-16 |
| 방금 완료로 바꾼 행 남겨 두기 | SCR-05. 다시 불러오기 전까지 | ui-spec 6.5 |
| 입력값, 글자 수, 칸별 오류, 첫 오류 칸으로 이동, 비밀번호 칸만 비우기 | 모든 폼 | S-14, ui-spec 5.5 |
| 편집 모드, 편집 중인 내용, 잠금 토큰 | SCR-09. LOCK_LOST가 와도 입력 내용을 지우지 않습니다 | U-11, U-24 |
| 그 자리 편집(팀 정보, 이름, 댓글) | SCR-08, SCR-10, SCR-09 | |
| 모달(종류, 대상), 확인 창 10종의 문구 | 화면마다 | ui-spec 6.13 |
| 처리 중(버튼 막기), 드롭다운 저장이 거부되면 원래 값으로 | 모든 조작 | ui-spec 5.6, 5.7 |
| 안내 메시지 | 공통 틀 | ui-spec 5.6 |
| 계정 메뉴, 좁은 화면의 메뉴 접기 | 공통 틀 | ui-spec 5.1 |
| 팀 색 처음 값(무작위) | M-01 | G-5 |
| 초대 코드, 돌아갈 주소 | 주소의 `?invite=`, `?next=` | B4, E-02 |

- **반영 시점(U-3):** 내가 바꾼 결과는 응답 DTO로 바로 화면을 고칩니다. 다른 사람이 바꾼 내용은 화면을 다시 열거나 새로 고칠 때 가져옵니다. 실시간 갱신은 하지 않습니다

---

## 6. 데이터 흐름

### 6.1 상태 변경 (C6 — SCR-05·07·09)

```
[화면] 상태 드롭다운에서 "완료" 선택 → 드롭다운을 처리 중으로
  → PATCH /api/tasks/42/status { "status": "DONE" }
[Controller] 요청 DTO 검증, 로그인 사용자 id → TaskService.changeStatus(userId, 42, DONE)
[Service] @Transactional
  1. Task 조회 → TeamAccessChecker: 현재 팀원인지 (아니면 404)
  2. TaskPermission: 담당자 또는 팀장인지, 미배정이면 팀장만 (아니면 403)
  3. TaskLockService: 다른 사람이 잡은 유효한 잠금이 있는지 (있으면 409 TASK_LOCKED)
  4. task.changeStatus(DONE) → HistoryRecorder(STATUS, 이전 → 새 값)
  5. 담당자가 떠난 팀원이고 새 상태가 완료가 아니면 → 미배정 + 이력(auto) (R-M6)
  6. 커밋. 하나라도 실패하면 모두 취소 (S-13)
  → TaskRowResponse (상태, 배지, 표시 이름, 권한 플래그)
[화면] 성공: 행을 응답으로 교체 / 409: 원래 값으로 되돌리고 "○○ 님이 수정 중입니다…"
```

- 떠난 팀원이 담당한 완료 업무를 되돌릴 때는 화면이 먼저 확인 창을 띄웁니다(ui-spec 6.13). 서버는 확인 창과 관계없이 같은 규칙을 적용합니다

### 6.2 편집 잠금 (C4, O-8, O-11)

```
"수정" → POST /lock
   ├─ 잠금이 없거나 만료됐거나 내 잠금 → 조건부 update로 획득(새 토큰) → { lockToken, expiresAt } → 편집 모드
   └─ 다른 사람의 유효한 잠금 → 409 TASK_LOCKED (편집 모드로 바꾸지 않음)
"저장" → PATCH /tasks/42 { title, description, dueDate, lockToken }
   ├─ 토큰이 맞고 만료 전 → 저장, 마감일이 바뀌었으면 이력, 잠금 해제
   └─ 토큰이 다르거나 만료 → 409 LOCK_LOST (입력 내용은 화면에 남음)
"취소" → DELETE /lock → 해제
팀장 "수정 중단시키기" → DELETE /lock → 해제 (토큰이 바뀌므로 원래 사람의 저장은 LOCK_LOST)
```

- 잠금은 잠근 시각부터 **10분** 뒤에 만료됩니다(T-8). 편집 화면에 남은 시간은 표시하지 않습니다(ui-spec U-39)
- **만료는 따로 실행되는 작업 없이** 요청이 올 때 `lockExpiresAt`과 현재 시각을 비교해 판단합니다
- **획득은 조건부 update 한 번**으로 합니다. "잠금이 없거나, 만료됐거나, 내 잠금인 경우에만 내 것으로 바꾼다"는 조건이어서(내가 다른 탭에서 잡은 잠금은 새 토큰으로 바뀌어 이전 탭의 저장이 LOCK_LOST가 됨), 두 사람이 동시에 눌러도 한 명만 성공합니다
- 떠난 팀원 처리(B10)는 잠금을 확인하지 않고 담당자를 비우고, 떠나는 사람이 잡은 잠금을 풉니다(U-25)

### 6.3 초대 참여 (B4, ui-spec 3.3)

```
링크 /invite/7KQ2-M9XA 열기
  → GET /api/invites/7KQ2-M9XA
     ├─ INVITE_INVALID → SCR-04
     └─ { teamName } → 로그인 상태 확인 (GET /api/auth/me)
          ├─ 로그인 안 됨 → /login?invite=7KQ2-M9XA ("'캡스톤 3조' 팀에 초대받았습니다")
          │                  ⇄ /signup?invite=7KQ2-M9XA (주소에 코드가 남아 있어 다시 누를 필요 없음)
          │                  → 로그인·가입 성공 → 아래로
          └─ 로그인됨 → POST /api/invites/7KQ2-M9XA/join
                ├─ 이미 팀원 → /teams/{id} (안내 메시지 없음)
                ├─ LIMIT_EXCEEDED → SCR-04 (가입은 그대로 둠)
                └─ 참여·복귀 → /teams/{id} + "'캡스톤 3조' 팀에 참여했습니다"
```

### 6.4 팀원 내보내기 (B6 + B10)

```
DELETE /api/teams/7/members/15  — 트랜잭션 하나
  1. 요청한 사람이 팀장인지, 대상이 본인이 아닌 현재 팀원인지
  2. MemberDepartureService.depart(team, 대상, 일으킨 사람 = 팀장)
     a. TeamMember.leave() → leftAt 기록
     b. 대상이 담당한 미완료 업무 → 미배정 + 이력(actor = 팀장, auto = true)
     c. 완료 업무는 담당자를 그대로 둠
     d. 대상이 잡은 잠금 해제
  3. 초대 코드 재발급 (R-M3)
  → 하나라도 실패하면 모두 취소
```

- 나가기(B8)와 탈퇴(A4)도 같은 `depart`를 부릅니다. 일으킨 사람만 다릅니다(S-10)

### 6.5 접속 상태 (R-A14, R-A15, U-26)

- 로그인 후 화면이 하나라도 열려 있으면, 공통 틀이 **1분마다** `POST /me/heartbeat`를 보냅니다(T-9). 서버는 `lastHeartbeatAt`을 갱신합니다
- **"접속 중"** = 마지막 heartbeat가 **2분 안**에 있음(T-9). 모든 탭을 닫으면 heartbeat가 끊기고, 마지막 heartbeat 시각이 마지막 접속 시각이 됩니다
- 로그아웃하면 그 시각을 바로 마지막 접속 시각으로 기록하고 "접속 중"에서 뺍니다
- 팀장 부재(O-3)는 이 마지막 접속 시각이 14일 이상 지났는지로 판단합니다
- WebSocket 같은 추가 기술 없이 HTTP 요청만 씁니다
- heartbeat도 요청이므로, 화면을 열어 둔 동안은 로그인 유지 기간(T-3)이 계속 늘어납니다. 이것을 허용할지는 10장에 남겼습니다

### 6.6 대시보드 계산 (E2)

- 팀의 업무를 한 번에 조회해서 Service 안에서 숫자 카드, 완료율, 주의할 업무, 팀원별 현황을 **모두 같은 목록으로** 계산합니다. 그래서 숫자가 업무 목록과 항상 일치합니다(features E2)
- 팀당 업무가 최대 500개라서 메모리에서 계산해도 충분합니다
- 미배정 묶음에는 완료되지 않은 업무만 넣습니다(U-1). 팀원별 현황은 현재 팀원만 넣습니다(S-16, U-5)

### 6.7 동시 변경 (T-18)

JPA는 불러온 Entity의 모든 칸을 한꺼번에 저장하고, 권한·잠금 확인은 저장보다 먼저 일어납니다. 그래서 잠그지 않으면 다음 일이 생깁니다.

| 경우 | 잠그지 않으면 | 막는 방법 |
|---|---|---|
| 제목 저장(C4)과 팀원 내보내기(B10)가 동시에 | 내보내기가 처음 읽은 옛 제목·마감일·잠금 값으로 업무를 덮어씀 | 두 처리 모두 같은 `task` 행을 쓰기 잠금으로 읽으므로 하나씩 차례로 처리됨 |
| 담당자 지정(C1·C5)과 그 사람의 나가기(B8)가 동시에 | 떠난 사람이 미완료 업무의 담당자로 남음(R-M5 위반) | 두 처리 모두 먼저 `team` 행을 잠그므로, 나중 처리가 바뀐 멤버십·담당자를 보고 판단함 |
| 상태 변경(C6)과 다른 사람의 잠금 획득이 동시에 | 잠긴 업무의 상태가 바뀜(O-8) | 상태 변경이 `task` 행을 잠근 뒤 잠금을 확인 |
| 참여(B4)와 팀장 혼자 탈퇴·팀 삭제(A4, B9)가 동시에 | FK 오류로 처리 실패 | 둘 다 `team` 행을 먼저 잠금 |

- **잠그는 처리:** C1, C4~C7(잠금 획득·해제 포함), B4~B11, A4, 댓글 쓰기(D1~D3, 팀원 여부 확인과 함께). 읽기 API는 잠그지 않습니다
- **순서:** team → users → task. 여러 팀을 바꾸는 탈퇴(A4)는 팀 id 순서로 잠급니다(서로 기다리다 멈추는 일 방지)
- 업무 하나만 바꾸는 요청도 그 업무의 팀 행을 먼저 잠급니다. 팀원이 최대 10명이라 기다림은 짧습니다

---

## 7. 시간과 날짜

| 항목 | 방식 |
|---|---|
| 마감일 | `LocalDate`로 저장(시간 없음) |
| "오늘" | 서버에서 `Asia/Seoul` 기준으로 구합니다(D-2). 사용자 기기의 시간대와 관계없이 같은 판정을 냅니다(C8) |
| 시각(등록, 댓글, 이력, 접속) | UTC로 저장하고, 응답에는 시간대를 포함한 ISO 형식으로 보냅니다. 화면이 KST `2026.12.22 14:03`으로 표시합니다(U-32) |
| 마감일 검증 | "오늘 이후(오늘 포함)"를 서버가 KST 기준으로 확인. 내용 수정에서는 마감일이 바뀐 경우에만 확인(R-T3) |
| 테스트 | `Clock`을 Bean으로 주입하고 테스트에서 고정합니다. 마감 12/28 기준으로 12/25, 12/26, 12/28, 12/29를 확인(C8) |

---

## 8. 로컬 연결

### 8.1 구성

| 대상 | 주소 | 설정 |
|---|---|---|
| MySQL | `localhost:3306` | 개발 DB `teamplan`, 테스트 DB `teamplan_test`(T-11), 개발용 계정. 문자셋 `utf8mb4` |
| Spring Boot | `localhost:8080` | 기본 프로필 `local`. datasource는 `application.yml`에 두고, DB 비밀번호는 환경 변수 `DB_PASSWORD`나 저장소에 올리지 않는 `backend/local-secrets.properties`로 받습니다. 실행할 때 Flyway가 테이블을 만들거나 바꿉니다(T-10) |
| Next.js | `localhost:3000` | `next.config`의 rewrites로 `/api/:path*`를 `http://localhost:8080/api/:path*`로 넘깁니다. 백엔드 주소는 환경 변수로 둡니다 |

```
브라우저 ──▶ localhost:3000/api/tasks/42 ──(Next.js rewrites)──▶ localhost:8080/api/tasks/42
         ◀── 쿠키(Set-Cookie)도 localhost:3000 출처로 받음 ◀────────────────
```

- 브라우저는 모든 요청을 `localhost:3000`에 보냅니다. **같은 출처로 보이므로** 세션 쿠키와 CSRF 쿠키가 별도 설정 없이 오가고, CORS 설정이 필요 없습니다(T-6)
- Spring Boot는 `/api` 아래 경로만 제공합니다. 화면 파일은 제공하지 않습니다

### 8.2 실행 순서

1. MySQL을 실행하고 `teamplan`, `teamplan_test` DB와 계정을 만듭니다(테이블은 만들지 않음)
2. Spring Boot를 `local` 프로필로 실행합니다. Flyway가 테이블과 세션 테이블을 만듭니다
3. Next.js 개발 서버를 실행하고 `http://localhost:3000`을 엽니다
4. 운영자 명령은 Spring Boot를 `admin` 프로필로 따로 실행합니다(3.6)

### 8.3 저장소 구조 (제안)

```
team-project-menager/
├── frontend/     Next.js
├── backend/      Spring Boot
├── docs/         기획·설계 문서
├── prototype/    정적 프로토타입 (참고용)
└── CLAUDE.md
```

---

## 9. 테스트와 완료 기준

prd 8장의 완료 기준을 테스트로 연결합니다. 테스트는 로컬 MySQL의 `teamplan_test`에서 Flyway로 같은 테이블을 만들어 돌립니다(T-11).

| 완료 기준 | 테스트 |
|---|---|
| 권한표의 모든 허용·거부 경우(prd 7.1) | 행동 × 역할(팀장, 등록자, 담당자, 그 외 팀원, 떠난 팀원, 팀원이 아닌 사람) 조합을 API 테스트로. 현재 팀원이 아니면 404인지도 확인 |
| 떠난 팀원 처리(R-M3, R-M5, R-M6) | 나가기·내보내기·탈퇴 세 사유가 같은 결과인지, 이력에 일으킨 사람과 "(자동)"이 남는지 |
| 탈퇴(R-A4~A7) | 개인정보 삭제, 팀장 조건, 혼자 남은 팀 삭제, 실패하면 아무것도 바뀌지 않는지 |
| 복귀(R-M8, D-1) | 완료 업무가 다시 연결되는지, 대시보드에 다시 포함되는지, 재가입 계정은 새 팀원인지(S-5) |
| 지연·임박(C8) | 고정한 `Clock`으로 날짜 경계 확인 |
| 이력(F1) | 등록, 상태, 담당자, 마감일, 자동 변경 모든 경로에서 이력이 남는지 |
| 편집 잠금(O-8, O-11) | 다른 사람의 조작 거부, 댓글은 허용, 만료(10분)·강제 해제 뒤 저장 거부, B10은 잠금 무시, 두 사람이 동시에 잠글 때 한 명만 성공 |
| 인증(T-1~T-7) | 5번 실패 후 제한과 10분 뒤 해제, 비밀번호 변경 후 다른 세션 만료, 탈퇴 후 모든 세션 만료, CSRF 토큰 없는 요청 거부 |

---

## 10. 남은 결정

T-1~T-20은 0장에서 정했습니다. 아래는 아직 정하지 않은 내용입니다.

| 결정할 내용 | 선택지 | 언제 |
|---|---|---|
| ~~편집 중 잠금 남은 시간 표시~~ | 정함(2026-12-28): 표시하지 않는다(ui-spec U-39) | — |
| 배포 구성 | 같은 도메인 아래 프론트와 `/api`를 둘지, 배포할 곳 | 배포 단계. 같은 도메인으로 두면 로컬과 같은 구조(T-6)를 유지합니다 |
| 데이터 캐시 라이브러리 | 쓰지 않음(React 상태) / 쓴다 | 화면이 늘어나 같은 데이터를 여러 곳에서 다시 불러오는 일이 많아지면 검토 |
| 약관 버전 관리 | 동의 시각(T-14)에 약관 버전 추가 | 약관을 처음 바꿀 때 |
| 약관 위반 콘텐츠 삭제 명령 | 운영자 명령(3.6)에 추가 | 처리 절차가 정해질 때(prd 10장 운영 준비) |

### 10.1 기획 문서 반영 (완료, 2026-12-23)

| 결정 | 반영한 곳 |
|---|---|
| 팀 색(G-3·G-5·G-6) | prd R-M1, R-M10, 7.1 / features P-7, B1, B11 / policies 2.1, 5.1 / ui-spec 5.1, 6.5, 6.6, 6.9, M-01 |
| 숫자 카드(G-2) | prd R-V2 / features E2 / policies 10.2 / ui-spec 6.7 |
| 로그인 14일·5번·10분, 다른 기기 로그아웃(T-3, T-4, T-5) | prd R-A11, 10장 / features S-2, S-3, A2, A6, 4장 / policies 3.2, 13.2 |
| 잠금 10분(T-8), 접속 신호(T-9) | prd R-T10, 10장 / features O-11, 4장 / policies 11.4, 13.2 / ui-spec U-24, 5.7, 9장 |
| 동의 시각 저장(T-14) | prd R-A12 / features O-5, A1 / policies 3.1, 4장. **수집 항목 안내(U-28, SCR-03)에는 넣지 않기로 함** |
