# 팀플랜 개발 작업 계획

> **기준 문서:** [prd.md](./prd.md) · [features.md](./features.md) · [policies.md](./policies.md) · [ui-spec.md](./ui-spec.md) · [design-guide.md](./design-guide.md) · [architecture.md](./architecture.md) · [erd.md](./erd.md) · [api-spec.md](./api-spec.md) · [prototype](../prototype/index.html)
> **작성 시점:** 2026-12-23
> **상태:** 진행 중(2026-12-28 시작). 지금 진행하는 범위는 0장, 진행 기록은 9장
> **작업 번호:** W-nn은 이 문서의 작업 번호입니다. 결정 번호(R·D·P·S·O·U·G·T·DB·API)가 아니므로 결정을 새로 만들지 않습니다
> **원칙:** 이 계획은 기존 문서를 **구현 순서로 다시 묶은 것**입니다. 기능·정책·화면을 더하지 않습니다. 이 문서와 다른 문서가 다르면 다른 문서(CLAUDE.md의 우선순위)가 맞습니다

---

## 0. 현재 단계

### 2026-12-28 업무 기능 (로컬 개발)

**범위:** 처음에는 업무 등록(C1, 6.4)과 목록 조회(C2, 6.3)만 했고, 2026-12-28 사용자 요청으로 아래 작업을 더했습니다. 모두 로그인 없이 같은 임시 저장소로 합니다.

| 작업 | 이번에 하는 것 | 이번에 하지 않는 것 |
|---|---|---|
| W-13 나머지 | 6.5 업무 상세(읽기), 등록 이력(`CREATED`), SCR-09 읽기 부분 | 상세의 댓글(`comments`는 항상 `[]`, W-16) |
| W-14 | 6.9 상태 변경, 6.10 담당자, 6.11 업무 삭제, 상태 드롭다운·담당자 선택·삭제 확인 창 | — |
| W-15 | 6.6~6.8 편집 잠금·내용 수정, SCR-09 편집 모드·잠김 표시·수정 중단 | — |
| W-19 | 6.1 내 업무, SCR-05 | "+ 새 팀 만들기"(M-01, W-10) |
| W-20 | 6.2 대시보드, SCR-06 | — |
| (W-10 일부, 2026-12-30) | 5.1 내 팀 목록 API, 왼쪽 메뉴 팀 목록(팀 이름·색, 누르면 그 팀 화면) | 5.2 팀 생성(M-01, "+ 새 팀"), 5.4 팀 정보 수정, 소속 팀 10개 한도, SCR-08 ① |
| (W-12 일부) | 5.10 팀원 목록을 읽기 전용으로(담당자 선택 목록용) | 접속 상태·팀장 부재(접속 신호 W-09 전이라 항상 `online: false`, `lastSeenAt: null`, `leaderAbsent: false`), SCR-08 화면 |

| 하는 것 | 하지 않는 것 (다음 개발 단계) |
|---|---|
| 로컬 MySQL(`teamplan_dev`) + Spring Data JPA로 저장·조회(2026-12-28 전환, 그전에는 `ArrayList`). 테이블·가상 데이터는 `backend/db` SQL | 배포용 DB, Flyway(T-10) |
| 업무 등록·목록 API와 SCR-07(업무 탭), M-02(업무 등록) 화면 | 인증(회원가입·로그인·세션) |

**작업 분담**

| 담당 | 내용 |
|---|---|
| AI | 프로젝트 구성, DTO, Controller, 데이터 모델, 임시 Repository, 목록 조회 기능, 프론트엔드. 위 표의 추가 작업 전체 |
| 사용자 | 업무 등록 Service의 핵심 메서드. → 2026-12-28 사용자 요청으로 AI가 작성함. 추가 작업에는 사용자가 직접 작성할 메서드가 없음 |

**이번 단계에서 정한 것 (2026-12-28, 사용자 결정)**

| # | 결정 | api-spec·ui-spec과 다른 점 (다음 단계에서 명세대로 맞춤) |
|---|---|---|
| 1 | ~~"요청한 사람"은 `UserRepository.CURRENT_USER_ID`(1번) 상수~~ → 2026-12-29부터 **JWT의 `sub`**(Controller가 `@AuthenticationPrincipal Jwt`로 읽음, architecture T-1). 상수는 지움 | 완료 |
| 2 | 제목 필수·50자, 마감일 필수는 `@Valid`, 나머지(설명 1,000자, 마감일 오늘 이후, 담당자)는 Service | 제목·마감일 오류는 현재 팀원 확인(404)보다 먼저 400(api-spec 1.3 순서와 다름). 제목은 앞뒤 공백 포함·UTF-16 기준으로 셈(1.4와 다름) |
| 3 | 실패 응답은 `ApiException` + `@RestControllerAdvice` 하나로 api-spec 1.5 형식 | 없음 |
| 4 | ~~등록 이력(task_history `CREATED`)은 저장하지 않음~~ → W-13 나머지에서 저장함. 처음 데이터 9개에도 등록 이력을 넣음 | 없음 |
| 5 | 5.3 팀 머리 API를 읽기 전용으로 더함. ~~M-02 담당자 목록은 6.3 `filterMembers` 사용~~ → 5.10을 더해 M-02·SCR-06 담당자 목록에 씀(아래 9) | ~~담당자 목록에 가린 이메일이 같은 이름일 때만 붙음~~ → U-4대로 항상 붙음 |
| 6 | 편집 잠금 남은 시간은 표시하지 않음(5장 ④, ui-spec U-39) | 없음 |
| 7 | 완료율은 "40% 완료 12 / 전체 30" + 가로 막대, % 버림(5장 ⑤, ui-spec U-38) | 없음 |
| 8 | ~~요청한 사람은 결정 1대로 1번에 고정~~(2026-12-29 JWT로 바뀜, 사람마다 토큰으로 확인 가능). 여러 사람이 필요한 확인(다른 사람의 잠금, 등록자·담당자·팀원별 권한)은 화면 대신 서버 테스트로 함 | 화면에서는 팀장(팀 1)과 팀원(팀 2) 시점만 볼 수 있음 |
| 9 | 5.10 팀원 목록을 읽기 전용으로 더함 | 접속 상태·팀장 부재는 고정값(위 표) |
| 10 | ~~모든 변경 Service 메서드를 `synchronized`로 두어 차례로 처리~~ → 2026-12-28 JPA 전환 때 `@Transactional` + 팀 행 → 업무 행 쓰기 잠금(architecture T-18)으로 바꿈 | 완료 |
| 11 | 서버 자동 테스트(JUnit)는 기능을 만든 뒤 따로 작성(사용자 지시) | prd 8장 권한표 테스트는 아직 없음 |

**진행 상황**
- 백엔드: 만듦(Spring Boot 4.1.4, ArrayList 저장소, API 6.3·5.3·6.4). `TaskService.createTask`까지 작성(사용자 요청으로 AI가 작성)
- 프론트엔드: JavaScript로 다시 만듦. SCR-07 업무 탭(필터·정렬·빈 상태·좁은 화면), M-02 업무 등록. 대시보드·팀 탭·내 업무는 "아직 만들지 않았습니다" 자리
- 확인(등록·목록까지): API 응답을 명세와 대조(조회·검증 38개, 등록 28개)하고, 브라우저(headless Edge)에서 화면 흐름 28개를 확인함. 자동 테스트 코드는 아직 없음
- 추가 작업(2026-12-28): W-13 나머지·W-14·W-15·W-19·W-20과 5.10 읽기 전용을 백엔드·프론트엔드에 만듦. API 응답을 명세와 대조(91개)하고, 브라우저(headless Edge)에서 화면 흐름 58개를 확인함. 서버 자동 테스트(JUnit)는 아직 없음

**구현하며 정한 작은 것 (2026-12-28)**
- 등록할 때 제목·설명은 앞뒤 공백을 지우고 저장합니다. 설명 1,000자는 지운 뒤 글자 수(이모지도 한 글자, api-spec 1.4)로 셉니다. 제목 50자 검사는 결정 2대로 `@Size`(지우기 전, UTF-16)입니다
- 설명·마감일·담당자 오류는 한 번에 모아 칸별로 보냅니다
- 500개 한도 확인과 저장이 겹치지 않도록 `createTask`는 한도를 세기 전에 팀 행을 쓰기 잠금으로 읽습니다(api-spec 1.3, T-18. 2026-12-28 전에는 `synchronized`)
- 화면의 "나"(담당자 필터)는 아직 상수 1(`frontend/lib/currentUser.js`)입니다. 백엔드 상수는 2026-12-29에 지웠습니다. 로그인 단계에서 `GET /auth/me`로 바꿉니다
- 왼쪽 메뉴의 "+ 새 팀"·계정 메뉴는 없습니다. ~~내 팀 목록도 없음(5.1 API가 범위 밖), 팀 화면은 주소(`/teams/1/tasks`)로 엽니다~~ → 2026-12-30 5.1과 왼쪽 메뉴 팀 목록을 범위에 더함(위 표 W-10 일부)
- 담당자 변경 요청에 `assigneeId` 키가 없으면 칸별 오류 없이 400입니다(명세에 칸 문구가 없음)
- 주소의 id가 숫자가 아니면 404, 쿼리 값(`includeDone=abc`)이 틀리면 400입니다
- 업무 상세에서 편집 중에 다른 화면으로 가면 잠금을 풉니다(다른 사람이 10분을 기다리지 않게)
- 내 업무의 요약 숫자는 처음에는 서버 값과 같고, 상태를 바꾸면 화면의 행으로 다시 셉니다. 바꾼 행은 화면을 다시 열기 전까지 원래 구역에 남습니다(ui-spec 6.5)
- 내 업무의 "+ 새 팀 만들기"(M-01)는 W-10에서 붙입니다. 지금 빈 화면에는 문구만 있습니다
- 대시보드는 업무를 등록하면 다시 불러옵니다. 팀원 이름을 누르면 `/teams/{id}/tasks?assignee={userId}`로 가서 담당자 필터가 정해집니다
- 개발 서버는 `localhost:3000`으로 엽니다. `127.0.0.1:3000`으로 열면 Next.js가 개발용 스크립트를 막아 화면이 "불러오는 중…"에서 멈춥니다

---

## 1. 진행 방식

- **세로로 자릅니다.** 한 작업은 가능하면 "API + 화면 + 테스트"까지 묶어, 끝날 때마다 브라우저에서 동작을 확인할 수 있게 합니다. 기반 작업(W-01~W-06)만 예외입니다
- **확인 지점 6개**(2.2)마다 처음부터 끝까지 눌러 보며 앞 작업이 깨지지 않았는지 확인합니다
- **작업 하나 = 브랜치 하나 = 커밋 묶음 하나.** 브랜치 이름 예: `w07-auth-api`. 작업이 끝나면 4장 완료 점검표를 확인하고 main에 합칩니다
- **확인 방법은 두 가지입니다.**
  - 자동: 백엔드 테스트(`teamplan_test` DB, T-11). 권한·떠난 팀원·이력·잠금 규칙은 반드시 자동 테스트로 남깁니다(prd 8장)
  - 수동: 브라우저에서 화면 ID(SCR·M·E)의 상태를 prototype의 같은 화면(`prototype/index.html#화면ID`)과 비교합니다
- **문서에 없는 것은 만들지 않습니다.** 필요해 보이면 구현을 멈추고 질문을 남깁니다(5장)

---

## 2. 작업 순서와 의존 관계

### 2.1 의존 관계

```mermaid
graph TD
  W00[W-00 문서 정리·결정] -.-> W01
  W01[W-01 저장소·프로젝트 생성] --> W02[W-02 DB 마이그레이션]
  W02 --> W03[W-03 Entity·Repository]
  W01 --> W04[W-04 백엔드 공통]
  W03 --> W05[W-05 인증 기반]
  W04 --> W05
  W01 --> W06[W-06 프론트 기반]
  W05 --> W07[W-07 가입·로그인 API]
  W06 --> W08[W-08 로그인 화면·공통 틀]
  W07 --> W08
  W08 --> W09[W-09 계정 설정·접속 신호]
  W08 --> W10[W-10 팀 생성·조회·수정]
  W10 --> W11[W-11 초대·참여]
  W11 --> W12[W-12 팀원 목록·접속 상태]
  W09 --> W12
  W12 --> W13[W-13 업무 등록·목록·상세]
  W13 --> W14[W-14 상태·담당자·삭제]
  W14 --> W15[W-15 편집 잠금·내용 수정]
  W13 --> W16[W-16 댓글]
  W14 --> W17[W-17 팀원 변화·떠난 팀원 처리]
  W15 --> W17
  W17 --> W18[W-18 회원 탈퇴]
  W14 --> W19[W-19 내 업무]
  W14 --> W20[W-20 대시보드]
  W17 --> W21[W-21 운영자 명령·정리 작업]
  W18 --> W21
  W16 --> W22[W-22 완료 기준 테스트]
  W19 --> W22
  W20 --> W22
  W21 --> W22
  W22 --> W23[W-23 배포]
```

- **함께 진행할 수 있는 작업:** W-02·W-04·W-06(W-01 다음), W-09·W-10(W-08 다음), W-15·W-16·W-19·W-20(W-14 다음)
- **W-00**은 점선입니다. 막지는 않지만, 표시된 작업 전에 해당 결정이 있어야 합니다(5장)

### 2.2 확인 지점

| # | 이 작업까지 | 브라우저에서 확인할 흐름 |
|---|---|---|
| 1 | W-06 | `localhost:3000`이 뜨고, `/api/...` 요청이 Spring Boot의 JSON 오류 형식으로 돌아옵니다(프록시 연결, T-6) |
| 2 | W-09 | 가입 → 로그아웃 → 로그인(5번 실패 → 제한) → 이름·비밀번호 변경 |
| 3 | W-12 | 계정 A가 팀을 만들고 초대 링크를 복사 → 계정 B가 링크로 가입하며 참여 → 두 사람이 팀 탭에서 서로 보임(prd 5장 흐름 1~3) |
| 4 | W-16 | 업무 등록 → 담당자 지정 → 상태 변경 → 편집 잠금 충돌 → 댓글 → 이력 확인(흐름 4, 5, 8) |
| 5 | W-20 | 내 업무와 대시보드에서 현황 확인(흐름 6, 7), 나가기·내보내기·탈퇴 뒤 업무·이력·대시보드 표시 |
| 6 | W-23 | 배포 환경에서 흐름 1~8 전체(prd 8장 1번) |

---

## 3. 작업 목록

각 작업은 같은 형식입니다: **범위** / **참고 문서** / **코드 영역** / **먼저 끝낼 작업** / **완료 확인**.
코드 영역의 경로는 6장 디렉터리 구성을 따릅니다.

### 단계 0. 준비

#### W-00 문서 정리와 개발 전 결정
- **범위:** 코드 작업 전에 문서끼리 어긋난 곳을 고치고 5장의 결정을 받습니다. 정한 내용을 바꾸지 않고 문구만 맞춥니다
  - prd 10장 "화면 세부", features의 🎨 항목: ui-spec에서 정한 결정 번호로 바꾸어 "결정됨"으로 표시
  - ui-spec U-12 근거: O-8(잠금 중에는 상태·담당자 변경도 거부)과 맞게 고침
  - ui-spec 6.10: 완료 취소 확인 창 문장을 "잠겨 있을 때" 구역 밖으로 옮김
  - prototype SCR-06 "담당자 지정" 목록에 가린 이메일 표시(U-4)
  - 대시보드 완료율 표기를 ui-spec 6.7과 prototype 중 하나로 맞춤(5장 결정 ⑤)
- **참고 문서:** 이 계획 5장, CLAUDE.md 공통 규칙
- **코드 영역:** 없음 (docs, prototype)
- **먼저 끝낼 작업:** 없음
- **완료 확인:** 5장 표의 "W-01 전" 결정이 모두 기록됨. `grep -n "🎨" docs/features.md`에 미정 항목이 남지 않음

### 단계 1. 기반

#### W-01 저장소 구성과 프로젝트 생성
- **범위:** `backend/`(Spring Boot), `frontend/`(Next.js App Router, JavaScript) 프로젝트를 만들고, 루트에 `.gitignore`와 실행 방법을 담은 `README.md`를 둡니다. `docs/`, `prototype/`, `image/`, `CLAUDE.md`는 그대로 둡니다
  - backend 의존성: Web, Security, Data JPA, Validation, MySQL Driver, Flyway(MySQL), Spring Session JDBC, 테스트
  - frontend: `next.config`의 rewrites `/api/:path*` → 백엔드 주소(환경 변수)
  - 설정 파일: `application.yml`(공통, 기본 프로필 `local`, DB 비밀번호는 환경 변수 `DB_PASSWORD` 또는 저장소에 올리지 않는 `local-secrets.properties`), `application-test.yml`(`teamplan_test`), `application-admin.yml`(웹 서버 끔, W-21)
- **참고 문서:** architecture 1장, 8장, T-6, T-10, T-11, T-15
- **코드 영역:** `backend/` 빌드 파일·설정, `frontend/` 설정, 루트 `.gitignore`, `README.md`
- **먼저 끝낼 작업:** W-00의 "프로젝트 생성 값" 결정(5장 ①)
- **완료 확인**
  - MySQL에 `teamplan`, `teamplan_test` DB를 만들고 백엔드가 `local` 프로필로 8080에서 뜸
  - 프론트가 3000에서 뜨고, `localhost:3000/api/없는주소` 요청이 백엔드까지 전달됨(Next.js의 404 화면이 아님)
  - `git status`에 비밀번호, `.env.local`, `node_modules`, 빌드 결과물이 나타나지 않음

#### W-02 DB 마이그레이션
- **범위:** erd 3장의 모든 테이블(`users`, `attempt_failure`, `team`, `team_member`, `task`, `comment`, `task_history`)과 Spring Session JDBC 테이블을 Flyway SQL로 만듭니다. PK·FK·UNIQUE·CHECK·INDEX·생성 컬럼(`leader_team_id`, DB-5)과 문자셋 `utf8mb4`, `sql_mode` STRICT(erd 2장)를 포함합니다
- **참고 문서:** erd 1장(ERD), 2장(공통 규칙), 3장(테이블), 4장(등록·수정·삭제 규칙), DB-1~DB-9, architecture T-10
- **코드 영역:** `backend/src/main/resources/db/migration/V1__init.sql`, `V2__spring_session.sql`
- **먼저 끝낼 작업:** W-01
- **완료 확인**
  - 빈 DB 두 개에 마이그레이션이 오류 없이 적용됨
  - 제약 확인 테스트(SQL 직접 실행): 공백만 있는 팀 이름, 이름에 괄호, 한 팀에 팀장 2명, 떠난 사람을 팀장으로, 이전·새 값이 같은 이력, 같은 (team, user) 두 행이 모두 거부됨
  - 삭제 규칙: 업무를 지우면 댓글·이력이, 팀을 지우면 팀의 모든 데이터가 함께 지워짐(erd 4장)

#### W-03 Entity와 Repository
- **범위:** architecture 2.1의 Entity와 Enum(TeamRole, TaskStatus, HistoryType, attempt kind)을 만들고 `ddl-auto=validate`로 테이블과 맞춥니다. 공개 setter 없이 상태를 바꾸는 메서드만 둡니다(3.2). Repository에는 문서에 있는 조회만 둡니다(현재 팀원, 현재 팀원 수, 팀 업무 목록, 잠금 획득 조건부 update, `SELECT … FOR UPDATE` 팀 잠금, 실패 횟수 한 문장 증가)
- **참고 문서:** architecture 2장, 3.2, 6.7, T-13, T-18, erd 3장, api-spec 9장(컬럼↔필드)
- **코드 영역:** `backend/.../<도메인>/` 의 Entity, Repository
- **먼저 끝낼 작업:** W-02
- **완료 확인:** 백엔드가 `validate`로 뜸. Repository 테스트로 잠금 획득(두 번 시도하면 한 번만 성공, 내 잠금은 다시 획득), 실패 횟수 증가(동시 6회 요청 후 값과 제한 시각)를 확인

#### W-04 백엔드 공통 부품
- **범위**
  - 오류 응답 형식 `{ code, message, fieldErrors, details }`와 오류 코드표, 예외를 오류 코드로 바꾸는 처리(architecture 3.4, api-spec 1.5)
  - 입력값 앞뒤 공백 제거와 공통 검증(R-I1, R-I2, api-spec 1.4)
  - `Clock`(KST) 주입과 `DeadlineCalculator`(C8, S-9, U-29)
  - `EmailMasker`(P-8), `MemberDisplayResolver`(ui-spec 5.2, U-4)
- **참고 문서:** architecture 3.3, 3.4, 7장, api-spec 1.4, 1.5, 2장(Person, MemberOption, DeadlineBadge)
- **코드 영역:** `backend/.../common/exception`, `common/time`, `common/validation`, `common/display`
- **먼저 끝낼 작업:** W-01 (MemberDisplayResolver는 W-03 이후 연결)
- **완료 확인:** 단위 테스트
  - DeadlineCalculator: 고정한 날짜로 오늘·내일·임박 경계·지난 날·완료 업무
  - EmailMasker: 앞부분 3글자 초과, 3글자 이하, 1글자
  - MemberDisplayResolver: 현재 팀원, 떠난 팀원, 탈퇴한 사용자, 미배정, 자동, 같은 이름일 때 가린 이메일(5장 결정 ③에 따름)

#### W-05 인증 기반
- **범위:** Spring Security 설정, 세션 쿠키(Spring Session JDBC, 14일, T-2·T-3), CSRF 쿠키 토큰(T-7), 인증 실패·접근 거부를 공통 JSON으로 답하기, 기본 로그인 화면·redirect 끄기, 로그인 사용자 꺼내기(탈퇴한 계정은 401), 신뢰 프록시의 `X-Forwarded-For`로 IP 읽기(T-16), 로그에 개인정보를 남기지 않는 설정
- **참고 문서:** architecture 3.5, T-1~T-7, T-16, api-spec 1.3
- **코드 영역:** `backend/.../common/security`
- **먼저 끝낼 작업:** W-03, W-04, 5장 결정 ②(접속 신호가 로그인 유지 기간을 늘릴지)
- **완료 확인:** 테스트로 로그인 없이 보호된 주소 → 401 JSON, CSRF 헤더 없는 POST → 403 JSON, 외부에서 꾸민 `X-Forwarded-For`는 무시됨

#### W-06 프론트엔드 기반
- **범위**
  - `prototype/styles.css`의 디자인 변수(design-guide 11장)를 전역 CSS로, Pretendard 로컬 글꼴(design-guide 3.1)
  - 공통 요소(architecture 5.2 `components/ui`): Button, Input, Select, StatusPill, DeadlineBadge, StatCard, ProgressBar, Tabs, Modal, ConfirmDialog, Toast, LockBar, Presence, EmptyState, TeamDot
  - `lib/api` fetch 래퍼: CSRF 헤더, 401 → `/login?next=`(안전한 경로만), 403 → "권한이 없습니다" + 다시 불러오기, 오류 코드 전달
  - `lib/format`: 날짜·시각·상대 시간(U-32, U-26), `lib/types`: api-spec 2장 공통 객체 타입
  - E-01(대상 없음), E-03·E-04(안내 메시지) 공통 컴포넌트
- **참고 문서:** design-guide 3·4·5·11장, ui-spec 5장(공통 표시), 7장(예외), architecture 5.2
- **코드 영역:** `frontend/styles`, `frontend/components/ui`, `frontend/lib`
- **먼저 끝낼 작업:** W-01
- **완료 확인:** `npm run build`와 lint 통과. 공통 요소의 모양은 처음 쓰는 화면(W-08 이후)에서 prototype과 비교. 화면에 `wf-` 설명용 클래스가 들어가지 않음

### 단계 2. 계정

#### W-07 가입·로그인·로그아웃·내 정보 API
- **범위:** api-spec 4.1~4.4. 이메일 소문자 저장(S-6), 탈퇴하지 않은 계정끼리 중복 검사(S-5), 비밀번호 8~64자·72바이트(S-19), 이름 규칙(S-17), 동의 시각(T-14), 로그인 실패 5회 → 10분(LOGIN, T-4), 없는 이메일의 가짜 해시 비교, 세션 id 재발급, 로그아웃 시 마지막 접속 시각 기록
- **참고 문서:** features A1~A3, policies 3.1·3.2, api-spec 4.1~4.4, erd 3.1·3.2
- **코드 영역:** `backend/.../auth`
- **먼저 끝낼 작업:** W-05
- **완료 확인:** API 테스트로 가입 성공·중복·탈퇴한 이메일 재가입, 칸별 오류 메시지, 5번 실패 후 429와 10분 뒤 해제(고정 Clock), 성공 시 실패 기록 삭제, 로그아웃 후 `me`가 401

#### W-08 로그인·가입·약관 화면과 공통 틀
- **범위:** SCR-01, SCR-02, SCR-03(`/terms`, `/privacy`, 문구는 자리만), 로그인 후 공통 틀(왼쪽 메뉴, 계정 메뉴, 아래쪽 안내), `?invite=`·`?next=` 유지, E-02(로그인 필요)
- **참고 문서:** ui-spec 3장(흐름), 6.1~6.3, 5장, architecture 5.1, prototype `#scr-01`~`#scr-03`
- **코드 영역:** `frontend/app/(auth)`, `frontend/app/(main)/layout`, `frontend/components/layout`
- **먼저 끝낼 작업:** W-06, W-07
- **완료 확인:** 브라우저에서 가입 → 첫 화면(빈 내 업무 자리) → 로그아웃 → 로그인. 입력 오류가 칸 아래에 보임(S-14). 로그인하지 않고 `/`를 열면 로그인 화면으로 갔다가 원래 주소로 돌아옴. `next=//example.com`은 무시됨

#### W-09 계정 설정과 접속 신호
- **범위:** api-spec 4.5(이름), 4.6(비밀번호, PASSWORD_CHECK 제한, 다른 세션 종료 T-5), 4.8(접속 신호), SCR-10의 이름·비밀번호 부분, 공통 틀에서 1분마다 접속 신호 보내기(T-9). 탈퇴 버튼은 W-18에서 연결
- **참고 문서:** features A5, A6, policies 3.2·3.3, ui-spec 6.11, api-spec 4.5·4.6·4.8, architecture 6.5
- **코드 영역:** `backend/.../account`, `frontend/app/(main)/account`, `frontend/components/account`
- **먼저 끝낼 작업:** W-08
- **완료 확인:** 비밀번호를 바꾸면 다른 브라우저의 세션이 끝나고 지금 브라우저는 유지됨. 현재 비밀번호 5번 틀림 → 429 문구(U-36). 이름에 괄호 거부. 접속 신호마다 `last_heartbeat_at` 갱신
- **확인 지점 2**

### 단계 3. 팀

#### W-10 팀 생성·목록·팀 머리·팀 정보 수정
- **범위:** api-spec 5.1~5.4. 팀장 1명으로 생성(T-13), 팀 색 8가지(G-3), 소속 팀 10개 한도(O-7, `users` 행 잠금), `TeamAccessChecker`(현재 팀원이 아니면 404, P-1). 화면: M-01, 왼쪽 메뉴 팀 목록, 팀 화면 위쪽(이름·색·탭), SCR-08 ①(팀장만 수정)
- **참고 문서:** features B1, B2, B11, ui-spec 6.6·6.9·6.12(M-01), api-spec 5.1~5.4, architecture 3.3, prototype `#m-01`, `#scr-08`
- **코드 영역:** `backend/.../team`, `frontend/app/(main)/teams/[teamId]`(layout, 팀 탭 틀), `frontend/components/members`
- **먼저 끝낼 작업:** W-08
- **완료 확인:** 팀 생성 후 왼쪽 메뉴에 색과 함께 보임. 11번째 팀 생성 거부. 다른 사람의 팀 주소를 열면 E-01. 팀원이 수정 API를 직접 부르면 403

#### W-11 초대 링크와 참여
- **범위:** api-spec 5.6~5.9. 8자리 코드(API-2, 31가지 글자), 재발급, 로그인 없이 팀 이름만 확인, 참여(팀원 10명 한도, 이미 팀원이면 그 팀으로, 떠났던 사람은 같은 행으로 복귀 D-1), INVITE IP 제한(S-18). 화면: SCR-08 ② 링크 복사·재발급, `/invite/[code]` 분기(ui-spec 3.3), SCR-04, 가입·로그인을 거쳐 참여
- **참고 문서:** features B3, B4, B5, policies 5장, ui-spec 3.3·6.4·6.9, api-spec 5.6~5.9, architecture 6.3, erd 3.3·3.4
- **코드 영역:** `backend/.../invite`, `frontend/app/invite/[code]`, `frontend/components/members`
- **먼저 끝낼 작업:** W-10
- **완료 확인:** 두 계정으로 확인 지점 3의 흐름. 재발급 뒤 예전 링크는 SCR-04. 11번째 참여 거부. 없는 코드 5번 → 429 문구(U-36), 그동안 맞는 코드도 429. 복귀 동작은 W-17에서 다시 확인

#### W-12 팀원 목록과 접속 상태
- **범위:** api-spec 5.10. 현재 팀원만, 가린 이메일 항상(U-4), 접속 중·N분 전(R-A14, U-26), 팀원 수 "7/10명", 팀장 14일 부재 안내(팀원에게만, R-A11). 화면: SCR-08 ③⑤(보기만. 위임·내보내기 버튼은 W-17)
- **참고 문서:** features B2, O-10, ui-spec 6.9, api-spec 5.10, architecture 6.5, prototype `#scr-08`, `#scr-08-absent`
- **코드 영역:** `backend/.../member`, `frontend/components/members`
- **먼저 끝낼 작업:** W-11, W-09
- **완료 확인:** 두 브라우저에서 서로 "접속 중", 한쪽을 닫고 2분 뒤 "방금 전·N분 전". 고정 Clock 테스트로 팀장 마지막 접속 14일 경계
- **확인 지점 3**

### 단계 4. 업무

#### W-13 업무 등록·목록·상세(읽기)
- **범위:** api-spec 6.3, 6.4, 6.5(이력 목록 포함). 마감일 필수, 팀원은 담당자 없이 등록(`assigneeId: null` 허용, API-6), 팀장은 등록할 때 담당자 지정, 팀 업무 500개 한도, 등록 이력(F1), 지연·임박 배지. 화면: SCR-07(필터·정렬은 화면에서, T-12, U-17), M-02, SCR-09 읽기 부분(내용, 이력 F2, 권한에 따른 버튼 표시)
- **참고 문서:** features C1, C2, C3, C8, F1, F2, ui-spec 6.8·6.10·6.12(M-02), api-spec 2.3·2.4·6.3~6.5, prototype `#scr-07`, `#scr-09`, `#m-02`
- **코드 영역:** `backend/.../task`, `backend/.../history`, `frontend/app/(main)/teams/[teamId]/tasks`, `frontend/app/(main)/tasks/[taskId]`, `frontend/components/tasks`, `components/task-detail`
- **먼저 끝낼 작업:** W-12 (담당자 선택 목록에 팀원 목록 사용)
- **완료 확인:** 팀원이 등록한 업무는 미배정, 팀원이 `assigneeId`에 값을 보내면 403. 필터(상태·담당자)·정렬(마감일순·등록순)이 prototype과 같게 동작. 상세의 이력 첫 줄이 "등록"

#### W-14 상태 변경·담당자·업무 삭제
- **범위:** api-spec 6.9, 6.10, 6.11. `TaskPermission`(prd 7.1 권한표, P-2·P-4)과 응답의 권한 플래그, 상태·담당자 변경 이력, 담당자가 떠난 완료 업무를 되돌리면 미배정(R-M6, M-03 확인 창), 팀 행 먼저 잠그기(T-18). 화면: SCR-07·SCR-09의 상태 드롭다운(즉시 저장, U-12), 담당자 선택(팀장), 업무 삭제 확인 창(M-03)
- **참고 문서:** features C5, C6, C7, prd 7.1, ui-spec 6.10·6.13, api-spec 6.9~6.11·8장, architecture 6.1·6.7
- **코드 영역:** `backend/.../task`, `common/security`(TaskPermission), `frontend/components/tasks`, `components/task-detail`
- **먼저 끝낼 작업:** W-13
- **완료 확인:** 권한표의 상태 변경·담당자·삭제 행을 역할별 API 테스트로(팀장, 등록자, 담당자, 그 외 팀원, 팀원 아님). 변경마다 이력 한 줄, 같은 값으로 바꾸면 이력이 생기지 않음(API-1). 실패하면 드롭다운이 원래 값으로 돌아옴

#### W-15 편집 잠금과 업무 내용 수정
- **범위:** api-spec 6.6~6.8. 조건부 update로 잠금 획득(내 잠금 포함), 10분 만료(T-8), 토큰 확인 저장, 취소, 팀장의 수정 중단시키기, LOCK_LOST 때 입력 내용 유지, 잠금 중 다른 사람의 상태·담당자·삭제 거부(O-8, 409 TASK_LOCKED, 댓글은 허용), 마감일 변경 이력. 화면: SCR-09 편집 모드, 잠김 표시(LockBar), M-03 수정 중단
- **참고 문서:** features C4, O-8, O-11, ui-spec 6.10·6.12·6.13, api-spec 6.6~6.8, architecture 6.2, erd 3.5
- **코드 영역:** `backend/.../task`(TaskLockService), `frontend/components/task-detail`
- **먼저 끝낼 작업:** W-14, 5장 결정 ④(잠금 남은 시간 표시)
- **완료 확인:** 두 브라우저에서 동시에 "수정" → 한 명만 편집, 다른 쪽은 "OOO님이 수정 중". 10분 지난 잠금으로 저장 → LOCK_LOST, 입력 내용 남음. 팀장이 수정 중단 → 편집하던 쪽 저장 거부. 잠긴 업무의 상태 변경 409, 댓글은 성공

#### W-16 댓글
- **범위:** api-spec 7.1~7.3. 현재 팀원만 작성, 본인만 수정, 본인과 팀장만 삭제(prd 7.1), "(수정됨)" 표시(U-20), 떠난 사람·탈퇴한 사람의 댓글 표시 이름(ui-spec 5.2). 화면: SCR-09 댓글 영역
- **참고 문서:** features D1~D3, ui-spec 6.10, api-spec 7장
- **코드 영역:** `backend/.../comment`, `frontend/components/task-detail`
- **먼저 끝낼 작업:** W-13
- **완료 확인:** 권한표의 댓글 행 API 테스트. 수정한 댓글에 "(수정됨)"
- **확인 지점 4**

### 단계 5. 팀원 변화

#### W-17 팀장 위임·내보내기·나가기·팀 삭제와 떠난 팀원 처리
- **범위:** api-spec 5.5, 5.11~5.13. `MemberDepartureService`(B10): 떠난 시각 기록, 미완료 담당 업무 미배정 + "(자동)" 이력, 그 사람이 잡은 잠금 해제(잠금 무시), 내보내기 후 초대 코드 재발급. 팀장 나가기 거부(API-4), 다른 팀원이 있는 팀 삭제 거부. 복귀(D-1, R-M8) 확인. 화면: SCR-08 ③ 위임·내보내기, ④ 나가기·팀 삭제, 확인 창(M-03)
- **참고 문서:** features B6~B10, policies 6장(떠난 팀원), prd R-M3~R-M8, ui-spec 6.9·6.12·6.13, api-spec 5.5·5.11~5.13, architecture 6.4·6.7
- **코드 영역:** `backend/.../member`, `backend/.../team`, `frontend/components/members`
- **먼저 끝낼 작업:** W-14, W-15
- **완료 확인:** 나가기·내보내기 각각 뒤에 미완료 업무 미배정, 완료 업무는 담당자 "이름 (나간 팀원)", 이력에 일으킨 사람과 "(자동)". 내보낸 사람의 예전 링크는 SCR-04. 다시 참여하면 완료 업무가 이름으로 다시 보임. 편집 중이던 사람을 내보내면 잠금이 풀림

#### W-18 회원 탈퇴
- **범위:** api-spec 4.7. 비밀번호 재입력(PASSWORD_CHECK 제한 공유), 다른 팀원이 있는 팀의 팀장이면 거부하고 팀 목록 전달(LEADER_TRANSFER_REQUIRED), 혼자인 팀 삭제, 나머지 팀은 B10, 개인정보 삭제(R-A4), 실패 기록·세션 삭제, 한 트랜잭션(S-13). 화면: M-04, SCR-10 탈퇴 버튼
- **참고 문서:** features A4, policies 3.5, prd R-A4~R-A7, ui-spec 6.11·6.12(M-04), api-spec 4.7, erd 3.1
- **코드 영역:** `backend/.../account`, `frontend/components/account`
- **먼저 끝낼 작업:** W-17
- **완료 확인:** 탈퇴 뒤 다른 기기 세션 401, 이력·댓글에 "(탈퇴한 사용자)", 같은 이메일로 새로 가입하면 새 팀원(S-5). 중간에 실패하면 아무것도 바뀌지 않음(테스트에서 강제로 실패시켜 확인)

### 단계 6. 보기

#### W-19 내 업무
- **범위:** api-spec 6.1. 현재 소속 팀의 내 담당 업무, 완료 업무 보기 토글, 화면에서 바로 상태 변경, 빈 화면 구분(팀 없음 / 배정된 업무 없음 / 남은 업무 없음). 화면: SCR-05
- **참고 문서:** features E1, ui-spec 6.5, api-spec 6.1, prototype `#scr-05`와 빈 화면들
- **코드 영역:** `backend/.../mytask`, `frontend/app/(main)/page`, `frontend/components/my-tasks`
- **먼저 끝낼 작업:** W-14
- **완료 확인:** 떠난 팀의 업무는 보이지 않음. 지연·임박 배지와 정렬이 prototype과 같음. 빈 화면 세 가지가 각각 보임

#### W-20 팀 대시보드
- **범위:** api-spec 6.2. 숫자 카드 4개(G-2), 전체 완료율(떠난 팀원의 완료 업무 포함, S-16), 팀원별 현황(이름을 누르면 업무 탭 담당자 필터), 지연·임박·미배정 목록, 미배정 업무에 바로 담당자 지정(팀장). 화면: SCR-06
- **참고 문서:** features E2, ui-spec 6.7·U-31, api-spec 6.2, architecture 6.6, prototype `#scr-06`
- **코드 영역:** `backend/.../dashboard`, `frontend/app/(main)/teams/[teamId]/page`, `frontend/components/dashboard`
- **먼저 끝낼 작업:** W-14, 5장 결정 ⑤(완료율 표기·반올림). 떠난 팀원 경우는 W-17 뒤에 다시 확인
- **완료 확인:** 고정 데이터로 숫자 카드·완료율·팀원별 숫자가 직접 센 값과 같음. 업무 0개일 때 안내 문구
- **확인 지점 5** (W-17, W-18까지 끝난 뒤)

### 단계 7. 운영과 마무리

#### W-21 운영자 명령과 실패 기록 정리
- **범위:** `admin` 프로필 명령 `transfer-leader`, `delete-account`(T-15, architecture 3.6). 하루 한 번 24시간 지난 실패 기록 삭제(T-17, O-12). 약관 위반 콘텐츠 삭제는 절차가 정해진 뒤(5장 결정 ⑦)
- **참고 문서:** architecture 3.6, T-15, T-17, prd R-O1·R-O2·R-O4·R-O6
- **코드 영역:** `backend/.../admin`, `backend/.../auth`(정리 작업)
- **먼저 끝낼 작업:** W-17, W-18
- **완료 확인:** 명령으로 팀장을 바꾸면 이력·권한이 서비스에서 바꾼 것과 같음. 다른 팀원이 있는 팀의 팀장 계정 삭제는 거부. 정리 작업 테스트(고정 Clock)

#### W-22 완료 기준 테스트 정리
- **범위:** prd 8장 2·3번을 테스트 목록으로 정리하고 빠진 경우를 채웁니다. 권한표 전체(행동 × 역할), 떠난 팀원 세 사유, 탈퇴, 복귀, 지연·임박 경계, 이력 모든 경로, 편집 잠금, 인증(architecture 9장 표)
- **참고 문서:** prd 7.1·8장, architecture 9장, api-spec 8장
- **코드 영역:** `backend/src/test`
- **먼저 끝낼 작업:** W-16, W-19, W-20, W-21
- **완료 확인:** architecture 9장 표의 각 줄에 대응하는 테스트 이름이 있고 모두 통과. prd 7.1 권한표의 칸마다 테스트 하나 이상

#### W-23 배포
- **범위:** 배포 구성(5장 결정 ⑥)에 따라 MySQL, 백엔드, 프론트를 배포합니다. 같은 도메인 아래 `/api` 연결(T-6 유지), HTTPS와 `Secure` 쿠키, 신뢰 프록시 주소(T-16), 환경 변수로 비밀번호 관리, Flyway로 테이블 생성. 약관·개인정보 문구와 문의 이메일 반영(결정 ⑧)
- **참고 문서:** architecture 8장·10장, prd 8장·10장
- **코드 영역:** 배포 설정 파일, `application-prod.yml`(이름은 배포 구성 결정 후)
- **먼저 끝낼 작업:** W-22, 5장 결정 ⑥·⑧
- **완료 확인:** 배포 주소에서 prd 5장 흐름 1~8을 두 계정으로 진행(**확인 지점 6**). 같은 IP를 공유하는 두 사용자가 초대 제한을 서로 받지 않는지 확인(T-16)

---

## 4. 작업마다 확인할 것 (완료 점검표)

작업을 끝내기 전에 아래를 확인합니다.

- [ ] 범위에 적힌 API·화면만 만들었다. 문서에 없는 칸, 버튼, API, 옵션을 더하지 않았다
- [ ] 요청·응답 필드 이름과 오류 코드가 api-spec과 같다. 바꿀 필요가 있으면 문서를 먼저 고쳤다
- [ ] 권한과 규칙은 Service에서 확인한다. 화면에서 버튼을 숨긴 것만으로 막지 않았다(API-4)
- [ ] 데이터를 바꾸는 처리는 트랜잭션 하나이고, 팀 행을 먼저 잠근다(S-13, T-18)
- [ ] 이력을 남겨야 하는 변경이면 이력을 남겼다(F1)
- [ ] 화면 문구는 ui-spec에 있는 그대로이고, 색·크기는 디자인 변수로만 썼다
- [ ] 화면이 prototype의 같은 화면 ID와 같은 구성이다
- [ ] 백엔드 테스트가 모두 통과하고, 이번 작업의 규칙을 확인하는 테스트를 더했다
- [ ] 이메일, 비밀번호, 요청 본문, 초대 코드를 로그에 남기지 않았다
- [ ] 이전 확인 지점의 흐름이 여전히 동작한다

---

## 5. 개발 전에 정해야 할 것

전체 검토에서 남은 결정입니다. **언제까지** 칸의 작업을 시작하기 전에 정합니다.

| # | 결정할 내용 | 선택지 (추천) | 언제까지 | 근거 |
|---|---|---|---|---|
| ① | ~~프로젝트 생성 값~~ | **결정(2026-12-28): architecture T-20** — Java 21, Spring Boot 4.2.1(3.x는 더 이상 제공되지 않음), Gradle, Next.js 16.5 App Router + TypeScript, npm, 패키지 `com.teamplan` | W-01 전 | 완료 |
| ② | ~~접속 신호가 로그인 유지 기간(14일)을 늘릴지~~ | **결정(2026-12-28): 늘린다, architecture T-19** | W-05 전 | 완료 |
| ③ | ~~가린 이메일을 붙일 "같은 이름"의 범위~~ | **결정(2026-12-28): 떠난 팀원 포함, ui-spec U-37** | W-04 전 | 완료 |
| ④ | ~~편집 잠금 남은 시간 표시~~ | **결정(2026-12-28): 표시하지 않는다, ui-spec U-39** | W-15 전 | 완료 |
| ⑤ | ~~완료율 표기와 반올림~~ | **결정(2026-12-28): "40% 완료 12 / 전체 30" + 가로 막대(prototype 형식), % 버림, ui-spec U-38** | W-20 전 | 완료 |
| ⑥ | 배포 구성 | 같은 도메인 아래 프론트와 `/api`, 배포할 곳 | W-23 전 | architecture 10장, prd 8장 |
| ⑦ | 약관 위반 콘텐츠 삭제 방법 | 운영자 명령 추가 등 | W-21 전 (또는 배포 전) | prd R-O2, architecture 3.6 |
| ⑧ | 약관·개인정보 문구, 운영 문의 이메일 | — | W-23 전 | prd 10장 운영 준비 |
| ⑨ | 이름 "미배정"을 막을지 | 막는다 / 허용한다 | W-07 전 | S-17로는 막히지 않아 시스템 표시와 구분되지 않음 |

- ①은 기술 선택이므로 추천대로 정하고 W-01에서 README와 architecture 8장에 적어도 됩니다. ②~⑨는 사용자가 정합니다(CLAUDE.md)
- 정한 내용은 해당 문서(architecture, ui-spec, api-spec, policies)에 결정 번호를 이어 적고, 이 표에서 지웁니다

---

## 6. 프로젝트 디렉터리 구성 (제안)

기존 `docs/`, `prototype/`, `image/`, `CLAUDE.md`는 위치와 내용을 그대로 둡니다. `prototype/`은 화면 비교용으로만 쓰고 프론트 코드에서 불러오지 않습니다(`styles.css`의 변수는 복사해서 옮김).

```
team-project-menager/
├── CLAUDE.md
├── README.md                  실행 방법(MySQL 준비, 백엔드·프론트 실행, 환경 변수 목록)
├── .gitignore                 node_modules, .next, build, .gradle, .env*, local-secrets.properties
├── docs/                      기획·설계 문서 (기존 + development-plan.md)
├── prototype/                 정적 프로토타입 (보존, 화면 비교용)
├── image/                     디자인 캡처 (보존)
│
├── backend/                   Spring Boot
│   ├── build.gradle, settings.gradle, gradlew
│   └── src/
│       ├── main/
│       │   ├── java/<기본 패키지>/teamplan/
│       │   │   ├── TeamplanApplication.java
│       │   │   ├── auth/          가입·로그인·로그아웃, 실패 기록       (W-07, W-21)
│       │   │   ├── account/       이름·비밀번호·탈퇴·접속 신호           (W-09, W-18)
│       │   │   ├── team/          팀 생성·조회·수정·삭제                 (W-10, W-17)
│       │   │   ├── invite/        초대 코드·참여                         (W-11)
│       │   │   ├── member/        팀원 목록·위임·내보내기·나가기·B10      (W-12, W-17)
│       │   │   ├── task/          업무, 상태, 담당자, 편집 잠금            (W-13~W-15)
│       │   │   ├── comment/       댓글                                   (W-16)
│       │   │   ├── history/       이력 기록·조회                         (W-13)
│       │   │   ├── mytask/        내 업무                                (W-19)
│       │   │   ├── dashboard/     대시보드 집계                          (W-20)
│       │   │   ├── admin/         운영자 명령, admin 프로필만            (W-21)
│       │   │   └── common/        security, exception, time, validation, display (W-04, W-05)
│       │   │      각 도메인 안: XxxController, XxxService, XxxRepository, Entity, dto/ (record)
│       │   └── resources/
│       │       ├── application.yml, application-test.yml, application-admin.yml
│       │       └── db/migration/   V1__init.sql, V2__spring_session.sql, 이후 V3__...
│       └── test/java/<기본 패키지>/teamplan/
│           ├── support/           테스트 데이터 만들기, 고정 Clock, 로그인한 요청 도우미
│           └── <도메인>/          API 테스트, Service 테스트 (권한표는 permission/ 에 모음)
│
└── frontend/                  Next.js (App Router, JavaScript)
    ├── package.json, next.config.mjs(rewrites), jsconfig.json(@/ 경로), .env.local(올리지 않음)
    ├── public/fonts/          Pretendard
    ├── app/
    │   ├── (auth)/login, (auth)/signup        SCR-01, SCR-02
    │   ├── terms, privacy                       SCR-03
    │   ├── invite/[code]                        초대 분기, SCR-04
    │   └── (main)/                              공통 틀 layout (왼쪽 메뉴, 계정 메뉴)
    │       ├── page                             SCR-05 내 업무
    │       ├── teams/[teamId]/                  팀 머리·탭 layout
    │       │   ├── page                         SCR-06 대시보드
    │       │   ├── tasks/page                   SCR-07 업무
    │       │   └── members/page                 SCR-08 팀
    │       ├── tasks/[taskId]/page              SCR-09 업무 상세
    │       └── account/page                     SCR-10 계정 설정
    ├── components/
    │   ├── ui/            공통 요소 (W-06)
    │   ├── layout/        공통 틀
    │   └── my-tasks, dashboard, tasks, members, task-detail, account, team   화면 부분, 모달 M-01~M-04
    ├── lib/
    │   ├── api/           fetch 래퍼, 오류 처리, 기능별 호출 함수 (api-spec 절 번호 순)
    │   └── format/        날짜·시각·상대 시간
    └── styles/            디자인 변수(design-guide 11장), 전역 스타일
```

- architecture 3.1(패키지), 5.1(경로), 5.2(폴더), 8.3(저장소 구조)를 합친 것입니다. 다른 점은 `README.md`, 테스트 폴더, 설정 파일 이름을 더한 것뿐입니다
- `frontend/`와 `backend/`는 각자 실행합니다. 루트에 둘을 묶는 빌드 도구는 두지 않습니다

---

## 7. AI에게 작업을 맡길 때

작업 하나를 맡길 때 아래 틀을 씁니다. 여러 작업을 한꺼번에 맡기지 않습니다.

```
CLAUDE.md와 docs/development-plan.md의 W-nn을 읽고 그 작업만 구현해 줘.

- 범위·참고 문서·코드 영역은 W-nn에 적힌 대로. 참고 문서의 해당 절을 먼저 읽어 줘
- 문서에 없는 기능, 칸, API, 옵션을 더하지 마. 문서끼리 다르거나 빠진 내용이 있으면
  구현을 멈추고 무엇이 다른지 알려 줘
- 요청·응답 필드와 오류 코드는 api-spec 그대로, 화면 문구는 ui-spec 그대로 써 줘
- "완료 확인"에 적힌 경우를 테스트로 만들고 모두 통과시켜 줘
- 끝나면 4장 점검표를 하나씩 확인한 결과와, 직접 정한 것이 있으면 그 목록을 알려 줘
- 커밋은 내가 확인한 뒤에 해
```

- **먼저 끝낼 작업**이 끝나지 않았으면 맡기지 않습니다. 5장의 결정이 필요한 작업은 결정을 먼저 문서에 적습니다
- 결과를 받으면 직접 확인하는 것: 완료 확인의 수동 항목, prototype과 화면 비교, 테스트 이름이 완료 확인 항목과 대응하는지
- 작업 중 문서를 고쳐야 했다면 CLAUDE.md 공통 규칙대로 관련 문서와 prototype을 함께 고칩니다

---

## 8. 기능과 작업 대응

빠진 기능이 없는지 확인하기 위한 표입니다(features 기능 ID → 작업).

| 기능 | 작업 | 기능 | 작업 |
|---|---|---|---|
| A1 회원가입 | W-07, W-08 | C1 업무 등록 | W-13 |
| A2 로그인 | W-07, W-08 | C2 팀 업무 목록 | W-13 |
| A3 로그아웃 | W-07, W-08 | C3 업무 상세 | W-13 |
| A4 회원 탈퇴 | W-18 | C4 업무 내용 수정 | W-15 |
| A5 이름 변경 | W-09 | C5 담당자 | W-14 |
| A6 비밀번호 변경 | W-09 | C6 상태 변경 | W-14 |
| B1 팀 생성 | W-10 | C7 업무 삭제 | W-14 |
| B2 내 팀·팀원 목록 | W-10, W-12 | C8 지연·임박 | W-04, W-13 |
| B3 초대 링크 | W-11 | D1~D3 댓글 | W-16 |
| B4 초대로 참여 | W-11 | E1 내 업무 | W-19 |
| B5 링크 재발급 | W-11 | E2 대시보드 | W-20 |
| B6 내보내기 | W-17 | F1 이력 기록 | W-13, W-14, W-15, W-17 |
| B7 팀장 위임 | W-17 | F2 이력 보기 | W-13 |
| B8 나가기 | W-17 | 접속 상태(R-A14) | W-09, W-12 |
| B9 팀 삭제 | W-17 | 운영자 작업(R-O1~R-O4) | W-21 |
| B10 떠난 팀원 처리 | W-17, W-18 | 실패 기록 정리(R-O6) | W-21 |
| B11 팀 정보 수정 | W-10 | | |

화면 대응: SCR-01~03 W-08 / SCR-04 W-11 / SCR-05 W-19 / SCR-06 W-20 / SCR-07 W-13·W-14 / SCR-08 W-10·W-11·W-12·W-17 / SCR-09 W-13~W-16 / SCR-10 W-09·W-18 / M-01 W-10 / M-02 W-13 / M-03 W-14·W-15·W-17 / M-04 W-18 / E-01~E-04 W-06·W-08

prd 6.2에서 보류한 기능(이메일 인증, 비밀번호 찾기, 칸반, 기여도 요약, 소셜 로그인, 알림 등)은 어느 작업에도 넣지 않았습니다.

---

## 9. 진행 기록

### 2026-12-28 업무 등록·목록을 웹으로 연결 (W-13 일부, 사용자 선택 "가")

> **폐기:** 아래 기록의 백엔드(MySQL·JPA·인증 포함)는 사용자가 지웠고, 0장 범위로 다시 만들었습니다. 결정(T-19, U-37, 등록순)과 문서 수정은 그대로 유효합니다. 프론트엔드는 아직 남아 있습니다

팀·초대 화면(W-10, W-11)보다 먼저 업무 등록·목록을 확인하려고, 앞선 작업 중 필요한 부분만 만들었습니다.

| 작업 | 한 것 | 남은 것 |
|---|---|---|
| W-01 | `backend/`, `frontend/` 생성, 루트 README, rewrites 프록시 | `application-admin.yml`(W-21) |
| W-02 | Flyway V1(erd 전체 테이블), V2(세션 테이블) | — |
| W-03 | Entity: User, AttemptFailure, Team, TeamMember, Task, TaskHistory | Comment Entity(W-16) |
| W-04 | 오류 형식·예외 변환, Clock·DeadlineCalculator, EmailMasker, 표시 이름(TeamPeople) | — |
| W-05 | Spring Security(세션 쿠키, CSRF, 401·403 JSON, 탈퇴 계정 거부) | 신뢰 프록시 IP(T-16, W-11 전) |
| W-06 | 디자인 변수·공통 스타일(prototype에서 옮김), Pretendard, fetch 래퍼, 공통 요소 일부 | 나머지 공통 요소는 쓰는 화면에서 |
| W-07 | API 4.1~4.4(가입·로그인·로그아웃·내 정보), 로그인 5회 제한 | — |
| W-08 | SCR-01 로그인 화면, 공통 틀(왼쪽 메뉴·계정 메뉴) | SCR-02·03, 초대 안내, "+ 새 팀"·계정 설정 링크 |
| W-10·W-12 | 읽기 API만: 5.1 내 팀 목록, 5.3 팀 머리, 5.10 팀원 목록 | 팀 만들기·수정, SCR-08 화면 |
| W-13 | API 6.3·6.4, SCR-07 업무 탭(필터·정렬·빈 상태·좁은 화면), M-02 업무 등록 | 6.5 업무 상세, SCR-09 |

**임시로 둔 것 (해당 작업에서 바꿈)**
- `backend/dev/seed-local.sql`: 팀·팀원을 만들 화면이 없어 로컬 DB에 넣는 확인용 데이터. W-11 뒤에 지웁니다
- SCR-07 상태는 모두 읽기 전용 알약으로 보여 줍니다. 상태 드롭다운(U-12)은 W-14에서 붙입니다
- SCR-05 내 업무, SCR-06 대시보드, SCR-08 팀 탭 자리에는 "아직 만들지 않았습니다" 안내를 둡니다
- 업무 제목 링크(`/tasks/{id}`)는 SCR-09(W-13 나머지)를 만들 때까지 열리지 않습니다

**구현하며 정한 작은 것**
- "등록순" 정렬은 먼저 등록한 업무가 위(오래된 순)입니다
- 담당자 필터의 "현재 팀원별" 목록에서 나는 빼고 보여 줍니다("나" 선택지가 따로 있음, prototype과 같음)
- 마감일 선택은 브라우저 날짜 선택기(`type="date"`)를 씁니다. 표시 형식은 브라우저 언어 설정을 따릅니다(U-32와 다를 수 있음)

