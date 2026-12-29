# 팀플랜 코드 검토 — 업무 등록·조회·상태 변경

> **검토일:** 2026-12-29
> **기준 문서:** CLAUDE.md, [api-spec.md](./api-spec.md), [service-proposal.md](./service-proposal.md) (참고: development-plan 0장, architecture T-18)
> **검토 범위:** 업무 등록(6.4), 조회(6.1 내 업무, 6.2 대시보드, 6.3 팀 업무 목록, 6.5 상세), 상태 변경(6.9)의 백엔드·프론트엔드 코드. 같은 확인 도우미를 쓰는 6.6~6.11은 공통 코드에 영향이 있을 때만 다룸
> **검사 항목:** 권한 검사, 예외 처리, 중복 코드, 불필요한 기술
> **검토 방법:** 코드를 읽고 명세와 대조함. 서버·화면을 실행하거나 테스트를 돌리지 않았음. 실행으로 확인한 것은 로컬 MySQL의 격리 수준(`REPEATABLE-READ`, 8.0.46) 조회 하나뿐임
> **소스 코드는 수정하지 않았음**

---

## 0. 요약

| # | 항목 | 내용 | 확인 상태 | 수정 필요성 |
|---|---|---|---|---|
| R-1 | 예외·동시성 | 업무 등록 500개 한도가 동시 등록에서 넘을 수 있음 (MySQL 스냅숏 읽기) | 코드·DB 설정으로 판단, 재현 안 함 | **높음** (배포 전) |
| R-2 | 권한 | 업무 변경 시 팀원·역할 확인이 팀 잠금 **전** 스냅숏을 읽음 | 코드로 판단. 지금은 역할·소속을 바꾸는 API가 없어 발생 불가 | 중간 (W-12 전에) |
| R-3 | 성능·정보 | 목록·상세·상태 변경마다 `users` 테이블 **전체**를 읽음 | 코드로 확인 | 중간 (배포 전) |
| R-4 | 예외 처리 | 예상하지 못한 오류의 로그에 예외 클래스 이름만 남음 | 코드로 확인 | 중간 |
| R-5 | 예외 처리 | 두 탭에서 같은 업무를 편집하면 한 탭이 떠날 때 다른 탭의 잠금을 풂 | 코드로 확인(명세대로의 동작) | 낮음 (명세 변경 필요, 결정 사항) |
| R-6 | 예외 처리 | 화면별 오류 처리가 서로 다르고 일부 문구가 어색함 | 코드로 확인 | 낮음 |
| R-7 | 예외 처리 | `@Valid`가 팀원 확인(404)보다 먼저 400을 냄 | 코드로 확인. development-plan 0장 결정 2로 **알려진 차이** | 다음 단계 (이미 계획됨) |
| D-1~D-4 | 중복 코드 | 백엔드 팀원 확인·입력 검사 중복 | 코드로 확인 | 낮음~중간 |
| D-5~D-8 | 중복 코드 | 프론트엔드 폼 검사·상태 변경 오류 처리·확인 창 중복 | 코드로 확인 | 중간 (R-6과 함께) |
| N-1 | 불필요한 기술 | 불필요한 라이브러리 없음 | 확인함 | 없음 |
| C-1~C-4 | 문서·주석 | 낡은 주석과 문서 문장 | 코드로 확인 | 낮음 |

권한 검사의 **결과 자체**(누가 등록·조회·상태 변경을 할 수 있는가)는 api-spec 8장 표와 모두 일치했습니다(1.1). 문제는 동시 요청에서의 시점(R-1, R-2)입니다.

---

## 1. 권한 검사

### 1.1 권한 표 대조 (문제 없음)

`TaskService`의 권한 결과를 api-spec 8장과 1.3(로그인 → 현재 팀원 404 → 권한 403 → 잠금 409 → 입력 400 → 한도 409)에 맞춰 읽었습니다.

| API | 명세 | 코드 근거 | 결과 |
|---|---|---|---|
| 모든 업무 API 로그인 | 없으면 401 | `SecurityConfig.securityFilterChain` — `anyRequest().authenticated()`, 쿠키에서만 토큰을 읽음(`cookieTokenResolver`). 탈퇴·없는 회원은 `JwtUserConverter.convert`가 401 | 일치 |
| 요청한 사람 | 토큰의 `sub` | `TaskController.userId(jwt)` — 본문 값을 쓰지 않음 | 일치 |
| 6.3 목록, 6.2 대시보드 | 현재 팀원, 아니면 404 | `getTeamTasks`·`getDashboard` 첫 줄 `requireCurrentMember` | 일치 |
| 6.5 상세 | 업무 팀의 현재 팀원, 아니면 404 | `getTaskDetail` — `requireTask` → `requireCurrentMember` (없는 업무와 남의 팀 업무가 같은 404) | 일치 |
| 6.1 내 업무 | 떠난 팀 업무 제외 | `getMyTasks` — `findByUserIdAndLeftAtIsNull`로 만든 `myTeams`에 없는 팀은 `continue` | 일치 |
| 6.4 등록 | 팀원 누구나, `assigneeId`는 팀장만(값이 있을 때만 403, API-6) | `createTask` 256행 `request.getAssigneeId() != null && !creator.isLeader()` → 403 | 일치 |
| 6.4 담당자 값 | 현재 팀원(본인 포함), 아니면 400 | `createTask` 270행 `isCurrentMember` → `assigneeId` 칸 오류 | 일치 |
| 6.9 상태 | 담당자·팀장, 미배정이면 팀장만 | `canChangeStatus` — 팀장이면 true, 아니면 `viewer.getUserId().equals(task.getAssigneeId())` (미배정이면 `equals(null)`이 false) | 일치 |
| 6.9 잠금 | 다른 사람이 잠갔으면 409, 잠근 본인은 됨 | `changeStatus` 308행 `requireNotLockedByOther` — `Task.isLockedByOther`가 본인 잠금은 제외 | 일치 |
| 6.9 같은 값 | 검사는 똑같이 하고 저장·이력 없이 200(API-1) | 311행 비교가 권한·잠금 검사 **뒤** | 일치 |
| 6.9 R-M6 | 떠난 담당자 + 새 상태가 완료가 아니면 미배정 + 자동 이력 | 319~323행 | 일치 |
| `TaskRow.canChangeStatus` | 역할만 반영, 잠금 미반영 | `toTaskRow`가 `canChangeStatus(task, viewer)` | 일치 |
| 화면 | 권한은 서버 값으로만 결정 | `TeamTasks`는 `task.canChangeStatus`, `TaskDetail`은 `task.permissions`, `MyTasks`는 `task.canChangeStatus`. `TaskCreateModal`은 팀원이면 `assigneeId: null`을 보내고, 서버가 다시 검사 | 문제 없음 |

- **확인 방법(남은 일):** prd 8장 완료 기준대로 이 표를 서버 테스트로 확인해야 합니다. 서버 자동 테스트는 사용자가 따로 지시할 때 작성합니다(development-plan 0장 결정 11). 지금은 `TeamplanApplicationTests` 하나뿐입니다.

### R-2. 업무 변경 시 팀원·역할 확인이 오래된 스냅숏을 읽음

- **파일·메서드:** `backend/.../service/TaskService.java`
  - `requireTaskForUpdate` (474~479행), `createTask` (251~253행), `changeStatus` (320행 `isCurrentMember`)
- **근거 코드**

  ```java
  // requireTaskForUpdate
  Long teamId = taskRepository.findTeamIdById(taskId)...;   // ① 잠그지 않는 읽기
  lockTeam(teamId);                                         // ② SELECT … FOR UPDATE (기다릴 수 있음)
  return taskRepository.findWithLockById(taskId)...;        // ③ 잠금 읽기(최신 값)
  // 이어서 호출하는 쪽
  TeamMember viewer = requireCurrentMember(task.getTeamId(), userId); // ④ 잠그지 않는 읽기
  ```

  ```java
  // createTask
  TeamMember creator = requireCurrentMember(teamId, userId); // ① 잠그지 않는 읽기
  lockTeam(teamId);                                          // ② 팀 잠금은 그다음
  ```
- **원인:** 로컬 MySQL은 `REPEATABLE-READ`입니다(직접 조회: `select @@global.transaction_isolation` → `REPEATABLE-READ`). InnoDB는 트랜잭션의 **첫 번째 잠그지 않는 읽기** 시점에 스냅숏을 만들고, 그 뒤 잠그지 않는 읽기는 모두 그 스냅숏을 봅니다. ①이 팀 잠금(②)을 기다리기 **전에** 스냅숏을 만들므로, ②에서 기다리는 동안 다른 트랜잭션이 커밋한 `team_member` 변경(나가기·내보내기·팀장 위임)이 ④에 보이지 않습니다. 잠금 읽기(③)만 최신 값을 봅니다.
  architecture T-18·api-spec 1.3의 의도("팀 행을 먼저 잠근 뒤 권한·잠금·한도를 확인해 검사와 저장 사이에 끼어들지 않게")가 역할·소속 확인에는 지켜지지 않습니다.
- **발생 조건:** 요청 A가 팀 잠금을 기다리는 동안 요청 B가 같은 팀에서 A 요청자의 역할이나 소속을 바꾸고 커밋함.
  - 예: 팀장 위임(5.11) 직후 이전 팀장의 담당자 변경이 팀장 권한으로 통과 / 내보내기(5.12)가 커밋된 뒤 내보낸 사람의 상태 변경이 통과
  - `changeStatus`의 R-M6 판정(320행 `isCurrentMember(assignee)`)도 같은 스냅숏을 읽어, 방금 떠난 담당자를 현재 팀원으로 볼 수 있음
- **지금 발생 여부:** 역할·소속을 바꾸는 API(5.11~5.13, B10)가 아직 없어 **현재 코드로는 발생하지 않습니다.** W-12를 만들면 발생할 수 있습니다.
- **확인 방법:** MySQL 세션 두 개로 재현할 수 있습니다. 세션 1: `START TRANSACTION; SELECT team_id FROM task WHERE id=1;` → 세션 2: `START TRANSACTION; SELECT * FROM team WHERE id=1 FOR UPDATE; UPDATE team_member SET left_at=NOW() WHERE …; COMMIT;`(테스트용 DB에서) → 세션 1: `SELECT * FROM team WHERE id=1 FOR UPDATE; SELECT * FROM team_member WHERE …;` 결과에 `left_at`이 비어 있으면 재현됨. 실제 데이터가 있는 DB에서는 하지 않습니다.
- **수정 필요성:** 중간. W-12(팀원 관리)를 만들기 **전에** 고쳐야 합니다. 고치는 방법이 architecture T-18의 구현 방식에 관한 것이라 먼저 확인이 필요합니다. 선택지:
  1. (추천) 팀 잠금을 트랜잭션의 첫 읽기로 만들기: `createTask`는 `lockTeam`을 맨 앞으로, `findTeamIdById`는 잠금 읽기(`FOR SHARE` 등)로 바꿔 스냅숏이 팀 잠금 **뒤에** 만들어지게 함. 기술·설정 변경 없음
  2. 이 트랜잭션들의 격리 수준을 `READ COMMITTED`로 낮춤. 설정 변경이라 영향 범위가 넓음
  3. `team_member` 확인도 잠금 읽기로 바꿈

---

## 2. 예외 처리

### R-1. 업무 500개 한도가 동시 등록에서 넘을 수 있음

- **파일·메서드:** `TaskService.createTask` (251~282행)
- **근거 코드**

  ```java
  TeamMember creator = requireCurrentMember(teamId, userId); // 스냅숏이 여기서 만들어짐
  lockTeam(teamId);                                          // 다른 등록이 끝날 때까지 기다림
  ...
  if (taskRepository.countByTeamId(teamId) >= MAX_TASKS_PER_TEAM) { // 스냅숏에서 셈
  ```
- **원인:** R-2와 같습니다. `countByTeamId`는 잠그지 않는 읽기라, 팀 잠금을 기다리는 동안 다른 트랜잭션이 커밋한 업무 행을 세지 않습니다. 팀 행 잠금이 두 등록을 차례로 처리하게는 하지만, 뒤에 처리된 쪽이 앞의 결과를 보지 못합니다. development-plan 0장 "500개 한도 확인과 저장이 겹치지 않도록 … 팀 행을 쓰기 잠금으로 읽습니다"의 목적이 이루어지지 않습니다.
- **발생 조건:** 팀 업무가 499개일 때 두 사람이 거의 동시에 등록(요청 B의 `requireCurrentMember`가 요청 A의 커밋보다 먼저 실행됨). 둘 다 499개로 세어 501개가 됩니다.
- **확인 상태:** 코드와 DB 격리 수준으로 판단했고, 실제로 재현하지는 않았습니다(재현하려면 업무 499개를 넣어야 해서 실제 데이터를 건드리게 됨).
- **확인 방법:** 테스트용 DB에서 R-2의 두 세션 방식으로 `SELECT COUNT(*) FROM task WHERE team_id=…`를 확인합니다. 또는 `createTask`의 `lockTeam` 다음 줄에 디버거 중단점을 두고 두 요청을 보낸 뒤 순서대로 진행합니다.
- **수정 필요성:** **높음(배포 전).** O-7 한도는 명세의 업무 규칙이고, 한 번 넘으면 되돌리는 처리가 없습니다. R-2의 선택지 1로 함께 고쳐집니다.

### R-4. 예상하지 못한 오류의 로그에 클래스 이름만 남음

- **파일·메서드:** `controller/GlobalExceptionHandler.handleUnexpected` (206~211행)
- **근거 코드:** `log.error("처리하지 못한 오류: {}", e.getClass().getName());`
- **발생 조건:** DB 연결 끊김, 잠금 대기 시간 초과(`PessimisticLockingFailureException`), 코드의 `NullPointerException` 등 처리하지 않은 모든 예외
- **영향:** 화면에는 명세대로 500 `PROCESS_FAILED`가 가지만, 서버 로그에는 원인 메시지와 발생 위치(스택)가 없어 원인을 찾을 수 없습니다. 배포 환경에서는 디버거를 붙일 수 없으므로 문제가 됩니다.
- **확인 방법:** DB를 끈 채 `GET /api/teams/1/tasks`를 요청하고 서버 로그를 봅니다. `java.lang.…Exception` 같은 한 줄만 남습니다.
- **수정 필요성:** 중간. "요청 내용은 남기지 않는다"는 의도는 유지하면서 `log.error("처리하지 못한 오류", e)`처럼 예외 객체를 넘기면 스택이 남습니다(스택에는 요청 본문이 들어가지 않음).

### R-5. 두 탭 편집에서 한 탭이 다른 탭의 잠금을 풂

- **파일·메서드:** `frontend/components/task-detail/TaskDetail.js` 82~88행(화면을 떠날 때 `releaseLock`), 210~217행 `handleCancelEdit` / `TaskService.releaseLock` (397~408행)
- **근거:** `releaseLock`은 잠금 토큰을 받지 않고 "잠금이 내 것이면 푼다"만 봅니다(명세 6.7 그대로). 6.6은 같은 사람이 다시 잠그면 새 토큰을 줍니다.
- **발생 조건:** 같은 사람이 탭 A에서 "수정" → 탭 B에서 "수정"(새 토큰) → 탭 A에서 취소하거나 다른 화면으로 이동 → 탭 B의 잠금도 풀림 → 탭 B 저장 시 `LOCK_LOST`
- **영향:** 입력 내용은 지워지지 않고 "수정이 중단되었습니다" 안내가 나옵니다(U-24). 데이터가 잘못 저장되지는 않습니다.
- **확인 방법:** 브라우저 탭 두 개로 위 순서를 따라 합니다.
- **수정 필요성:** 낮음. 고치려면 6.7에 `lockToken`을 받는 등 **API 변경**이 필요하므로 사용자 결정 사항입니다. 지금은 알려진 한계로 두는 것을 추천합니다.

### R-6. 화면별 오류 처리가 서로 다름

같은 서버 오류에 화면마다 다르게 반응합니다(D-6과 같은 원인).

| 오류 | `TeamTasks.saveStatus` | `MyTasks.saveStatus` | `TaskDetail.handleActionError` | `TeamDashboard.assign` |
|---|---|---|---|---|
| `TASK_LOCKED` | 안내만 | 안내만 | 안내 + 다시 불러옴 | 안내만 |
| `NOT_FOUND` | 안내 없이 다시 불러옴 | **404 기본 문구**를 안내 + 다시 불러옴 | E-01 화면 | 안내 없이 다시 불러옴 |
| `VALIDATION`(칸 오류 없음) | 처리 실패 문구 | 처리 실패 문구 | 처리 실패 문구 | 처리 실패 문구 |

- **구체적 문제**
  1. `MyTasks.js` 69행: `NOT_FOUND`이면 `error.message`, 즉 "이 화면을 볼 수 없습니다. 팀을 떠났거나, 삭제되었거나, 없는 주소입니다"를 **토스트**로 띄웁니다. 화면 전체 안내(E-01)용 문구라 내 업무 목록 위의 짧은 안내로는 어색합니다. 발생 조건: 내 업무를 열어 둔 사이 그 업무가 삭제됨.
  2. `TaskDetail.js` 292~293행: 저장 중 칸 오류 없는 `VALIDATION`(본문 형식 오류)이 오면 "처리하지 못했습니다…"로 보입니다. 화면 입력으로는 거의 생기지 않습니다.
- **확인 방법:** 두 탭에서 한쪽은 내 업무, 다른 쪽에서 그 업무를 삭제한 뒤 내 업무에서 상태를 바꿉니다.
- **수정 필요성:** 낮음. 1은 ui-spec의 문구 규칙을 확인해 맞추면 되고, D-6을 정리할 때 함께 고치는 것이 좋습니다.

### R-7. `@Valid`가 팀원 확인(404)보다 먼저 400을 냄 (알려진 차이)

- **파일·메서드:** `TaskController.createTask`·`updateTask`·`changeStatus`의 `@Valid @RequestBody`
- **근거:** Spring은 컨트롤러 메서드를 부르기 전에 `@Valid`를 검사하므로, 팀원이 아닌 사람이 제목 없이 등록하거나 `status: null`로 상태를 바꾸면 404 대신 400입니다. api-spec 1.3의 순서와 다릅니다.
- **확인 상태:** development-plan 0장 결정 2에 "다음 단계에서 명세대로 맞춤"으로 이미 적혀 있습니다. 400 응답에는 대상이 있는지에 대한 정보가 없어 P-1(존재 여부 숨김)은 지켜집니다.
- **수정 필요성:** 계획대로 다음 단계. 결정 2는 등록의 제목·마감일만 예로 들었으므로, 6.8·6.9에도 같은 차이가 있다는 점을 문서에 더하는 것을 추천합니다.

### 2.1 확인했고 문제가 없는 예외 처리

| 항목 | 근거 |
|---|---|
| 오류 형식 | `ApiException` + `GlobalExceptionHandler` 하나로 api-spec 1.5(`code`, `message`, `fieldErrors`, `details`)를 맞춤. 공통 오류 JSON이 명세에 있으므로 CLAUDE.md 규칙상 `@RestControllerAdvice`를 쓰는 경우에 해당 |
| 조회 실패를 null로 보내지 않음 | `requireTask`, `requireCurrentMember`, `lockTeam` 모두 `orElseThrow` |
| 검증 전에 저장하지 않음 | `createTask`는 403 → 400(칸별로 모아서) → 409 → 저장 순서. `changeStatus`는 권한·잠금 검사 뒤 저장 |
| 상태값 | `TaskStatus` enum. `"FOO"` 같은 값은 JSON을 읽을 때 `HttpMessageNotReadableException` → 400 |
| 주소의 id가 숫자가 아님 | `handleTypeMismatch`가 404 (development-plan 0장에 적힌 결정) |
| 내 업무에서 팀 행이 없음 | `getMyTasks` 121행 `PROCESS_FAILED` (FK가 있어 정상적으로는 없는 상황) |
| 화면의 실패 처리 | `lib/api.js request`가 실패 응답을 `ApiError`로 던지고, 네트워크 오류·JSON이 아닌 응답도 `PROCESS_FAILED`로 바꿈. 성공처럼 처리하는 곳 없음. 401 `UNAUTHENTICATED`만 로그인 화면으로 보냄 |
| 상태 변경 실패 시 드롭다운 | `StatusSelect`는 제어 컴포넌트이고 값은 응답으로만 바뀌어, 실패하면 원래 값이 남음(api-spec 6.9 "드롭다운을 원래 값으로") |

---

## 3. 중복 코드

### 백엔드

| # | 위치 | 중복 내용 | 수정 필요성 |
|---|---|---|---|
| D-1 | `TaskService.requireCurrentMember` (461행), `TeamService.getTeamHeader` (31행), `TeamService.getMembers` (50행) | `findByTeamIdAndUserIdAndLeftAtIsNull(...).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND))`를 세 곳에서 따로 씀. 404 규칙(P-1)이 바뀌면 세 곳을 고쳐야 함 | 낮음. W-12에서 `TeamService`가 커지기 전에 한곳(예: 팀원 확인용 `@Service` 클래스)으로 모으는 것을 추천 |
| D-2 | `TaskService.createTask` 260~275행, `updateTask` 430~446행 | 제목·설명 `trim`, 설명 1,000자, 마감일 오늘 이후, 칸 오류 모으기가 거의 같음 | 중간. R-7을 고칠 때(제목 검사를 Service로 옮길 때) 한 메서드로 모으면 두 API의 규칙이 어긋나지 않음 |
| D-3 | `changeStatus`, `changeAssignee`, `deleteTask`, `acquireLock`, `updateTask` | "업무 잠금 읽기 → 현재 팀원 → 권한 403 → 잠금 409" 네 줄이 다섯 번 반복 | 낮음. 메서드마다 권한이 달라 지금 형태가 읽기 쉬움. 그대로 둬도 됨 |
| D-4 | `getMyTasks`, `getDashboard`(두 곳), `toSection` | `badge != null && badge.getType() == DeadlineBadge.Type.OVERDUE` 같은 비교가 7번 | 낮음. `isOverdue(badge)` 같은 작은 메서드로 줄일 수 있음 |

### 프론트엔드

| # | 위치 | 중복 내용 | 수정 필요성 |
|---|---|---|---|
| D-5 | `tasks/TaskCreateModal.js` `validate`·`showErrors`·서버 칸 오류 변환(332~395행), `task-detail/TaskDetail.js` 같은 이름의 함수(219~285행), 상수 `TITLE_MAX`·`DESCRIPTION_MAX` | 제목·설명·마감일 검사와 오류 칸으로 이동이 거의 같음. 차이는 "마감일이 바뀐 경우에만 오늘 이후"(R-T3) 하나 | 중간. `lib/taskRules.js`에 업무 입력 검사 함수를 두면 서버(D-2)와 화면 규칙을 한곳에서 대조 가능(R-I2) |
| D-6 | `TeamTasks.saveStatus`, `MyTasks.saveStatus`, `TaskDetail.handleActionError`, `TeamDashboard.assign` | 상태·담당자 변경 실패 처리(`TASK_LOCKED`/`FORBIDDEN`/`NOT_FOUND`/기타)를 화면마다 따로 작성. 그 결과 R-6처럼 반응이 달라짐 | 중간. ui-spec 5.7·7.3·7.4의 규칙을 하나의 함수로 두고 화면별로 다른 부분(다시 불러오기 방식)만 넘기는 방식 추천 |
| D-7 | `TeamTasks.js` 272~280행, `TaskDetail.js` 467~476행 | 떠난 담당자 확인 창("완료를 취소할까요?")의 제목·본문 문구가 두 곳에 그대로 있음. 판정 함수(`needsLeftAssigneeConfirm`)는 이미 공통 | 낮음. 문구가 바뀔 때 한쪽만 고칠 위험 |
| D-8 | 각 화면의 `useEffect` 불러오기(`active` 플래그, `reloadCount`) | 같은 형태가 반복되지만 CLAUDE.md가 권하는 useState·useEffect·fetch 방식이라 공통화 대상 아님 | 불필요 |

---

## 4. 불필요한 기술

### N-1. 불필요한 라이브러리·패턴 없음 (확인함)

| 확인한 것 | 결과 |
|---|---|
| `backend/build.gradle` | data-jpa(T-21), oauth2-resource-server(JWT, T-1·T-22), validation(`@Valid`), webmvc, Lombok, MySQL 드라이버. 모두 쓰임. Redis·QueryDSL·MapStruct 등 없음 |
| `frontend/package.json` | `next`, `react`, `react-dom`만. UI·전역 상태·HTTP 라이브러리 없음. 요청은 `fetch` |
| Service 구조 | 인터페이스·Impl 없음, `@RequiredArgsConstructor` 생성자 주입, Mapper 없이 Service가 DTO를 만듦 |
| Entity | `@Getter`·`@NoArgsConstructor`, 수정 메서드(`changeStatus`, `changeAssignee`, `updateContent`, `lock`/`unlock`), 연관관계 없음(T-21) |
| 트랜잭션 | `jakarta.transaction.Transactional` 사용(CLAUDE.md 규칙) |

참고(조치 불필요):
- `TaskAssigneeRequest`의 직접 작성한 setter는 "키가 왔는지"를 알기 위한 것으로 필요합니다(6.10 "키는 있어야 함").
- `lib/auth.js`의 `useSyncExternalStore`는 React 기본 기능이라 새 라이브러리가 아닙니다. 검토 범위(로그인) 밖입니다.

### R-3. 요청마다 `users` 테이블 전체를 읽음 (기술보다는 불필요한 처리)

- **파일·메서드:** `TaskService.loadPeople` (668~675행)
- **근거 코드:** `for (User user : userRepository.findAll()) { userById.put(user.getId(), user); }`
- **호출되는 곳:** `getTeamTasks`, `getDashboard`, `getTaskDetail`(`toTaskDetail`), `createTask`·`changeStatus`의 응답(`toTaskRow(task, viewer)`), 잠금 충돌 시 `requireNotLockedByOther`
- **영향**
  - 가입자가 늘면 업무 목록 한 번에 모든 회원을 읽습니다. 화면에 필요한 사람은 그 팀에 속했던 사람(최대 수십 명)뿐입니다.
  - 다른 팀 회원의 이메일·비밀번호 해시까지 서버 메모리로 읽습니다. 응답에는 나가지 않지만 필요 없는 개인정보 처리입니다.
- **확인 방법:** `application.yaml`에 `spring.jpa.show-sql: true`를 임시로 켜고 팀 업무 목록을 요청하면 `select … from users`(조건 없음)가 보입니다. 코드로 확실하므로 실행 확인은 하지 않았습니다.
- **수정 필요성:** 중간(배포 전). 업무의 담당자·등록자·이력의 사람·잠금 보유자는 모두 그 팀에 속했던 사람이므로, `memberships`의 `userId` 목록으로 `userRepository.findAllById(...)`를 쓰면 됩니다(기본 JPA 메서드, 새 기술 아님).
- 같은 이유로 `getMyTasks` 121행의 팀별 `findById` 반복(최대 10번)도 `findAllById` 한 번으로 줄일 수 있습니다(낮음).

---

## 5. 문서·주석 불일치

| # | 위치 | 내용 | 수정 필요성 |
|---|---|---|---|
| C-1 | `TaskController.java` 29행 클래스 주석 | "요청한 사람은 로그인 전 단계라 userId(jwt)" — 이제 JWT `sub`를 씀. 문장이 낡음 | 낮음 |
| C-2 | `docs/development-plan.md` 0장 | "모두 로그인 없이 같은 임시 저장소로 합니다", 진행 상황의 "ArrayList 저장소" — JPA·JWT로 바뀜. "화면의 '나'는 아직 상수 1(`currentUser.js`)" — 파일은 지워졌고 `useCurrentUser()`로 바뀜 | 낮음 |
| C-3 | `docs/api-spec.md` 머리말 | "Controller·DTO 코드는 아직 만들지 않았습니다" — 구현됨 | 낮음 |
| C-4 | `docs/service-proposal.md` 5.1 "마감 3일 전부터 **임박**" ↔ 코드 `IMMINENT_DAYS = 2`(D-2, D-1, 오늘) | 코드는 api-spec 2.3(2·1·0, 3일 이상 남으면 `null`)과 일치. 기획서 문장은 "오늘을 포함한 3일"로도 읽혀 모순은 아니지만 모호함. **코드 수정 불필요**, 기획서 문장을 api-spec 기준으로 다듬을지는 사용자 결정 | 낮음 |

---

## 6. 수정 우선순위 제안

| 순서 | 항목 | 이유 | 필요한 결정 |
|---|---|---|---|
| 1 | R-1 + R-2 (팀 잠금을 첫 읽기로) | 업무 규칙(O-7) 위반 가능, 앞으로 만들 팀원 관리의 권한 검사 전제 | architecture T-18 구현 방식 확인(선택지 1 추천) |
| 2 | R-3 (`findAll` 제거) | 배포 후 데이터가 늘면 바로 느려지고 불필요한 개인정보를 읽음 | 없음 |
| 3 | R-4 (오류 로그) | 배포 환경 장애 원인 파악 | 없음 |
| 4 | D-2·D-5·D-6 + R-6 | 규칙·문구가 화면마다 어긋나는 것을 막음 | 없음 |
| 5 | 권한 표 서버 테스트 | prd 8장 완료 기준 | 사용자가 테스트 작성을 지시할 때 |
| 6 | R-5, R-7, C-1~C-4 | 알려진 차이·문서 정리 | R-5는 API 변경 결정 |

## 7. 검증하지 못한 것

- 서버·화면을 실행하지 않았고, 빌드·테스트를 돌리지 않았습니다. 이 문서의 결과는 모두 코드를 읽고 판단한 것입니다.
- R-1·R-2는 MySQL 격리 수준(`REPEATABLE-READ`)을 실제로 조회해 근거로 삼았지만, 동시 요청으로 재현하지는 않았습니다(실제 데이터를 바꾸지 않기 위해).
- 검토 범위 밖(로그인·쿠키·CORS, 팀 API)은 업무 API가 의존하는 부분만 읽었습니다. 범위 밖에서 눈에 띈 것: `application.yaml`에 JWT 서명 키 기본값이 들어 있어 배포 때 `JWT_SECRET`을 꼭 설정해야 합니다(파일 주석에도 적혀 있음).
