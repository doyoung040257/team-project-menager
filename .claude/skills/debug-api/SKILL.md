---
name: debug-api
description: 4xx·5xx 오류, 예외, 예상과 다른 응답이 발생했을 때 사용
disable-model-invocation: false
---

# API 오류 분석

API 오류의 근본 원인을 찾고, 수정 방향과 재현 테스트를 제안합니다.

## 입력값

분석할 오류: $ARGUMENTS

- API 주소와 오류 내용을 받습니다. 예: `POST /api/teams/1/tasks 500`, `상태 변경했는데 403이 나와요`
- 비어 있거나 무엇을 분석할지 알 수 없으면 **먼저 질문**합니다. 다음 중 없는 것을 한 번에 묻습니다
  - API 주소와 메서드
  - 보낸 요청 본문 (비밀번호·토큰은 지우고)
  - 받은 상태 코드와 응답 본문
  - 기대한 결과
  - 서버 콘솔의 오류 로그·스택 트레이스 (있으면)

## 분석 방법

### 1. 기준 확인
- CLAUDE.md와 docs/api-spec.md의 해당 API 절(권한, Request Body, 검증, 성공·실패 응답)을 읽습니다
- 받은 응답이 **명세대로의 정상 실패인지** 먼저 판단합니다. 명세에 있는 실패(예: 팀원이 `assigneeId`를 보내 403)라면 버그가 아니라고 알리고 이유를 설명합니다
- 권한·정책 관련이면 docs/policies.md, 데이터 관련이면 docs/erd.md도 확인합니다

### 2. 요청·응답·로그 확인
- 요청: 주소, 메서드, `Content-Type`, 본문 필드 이름과 자료형, 로그인 쿠키(`teamplan_token`)가 실렸는지
- 응답: 상태 코드, `code`, `message`, `fieldErrors`, `details` (api-spec 1.5 형식)
- 로그: 사용자가 준 스택 트레이스, 또는 서버 콘솔 출력. 스택 트레이스에서 `com.teamplan` 패키지의 가장 첫 줄을 찾습니다

### 3. 최초 실패 지점 추적
Controller → Service → Repository → DB 순서로 따라가며 **처음 실패한 곳**을 찾습니다.

| 단계 | 확인할 것 |
|---|---|
| 보안 필터 | `config/SecurityConfig.java`: 로그인 필요 여부, 쿠키 토큰 읽기, CORS(Origin) |
| Controller | 주소·메서드 매핑, `@PathVariable`·`@RequestParam`·`@RequestBody`, `@Valid` |
| 요청 DTO | 필드 이름·자료형, 검증 어노테이션, JSON을 읽을 때의 변환 |
| Service | 현재 팀원(404) → 권한(403) → 잠금(409) → 입력값(400) → 한도(409) 순서, `ApiException` 던지는 곳 |
| Repository | 쿼리 메서드 이름과 조건, `@Query`, 잠금(`@Lock`) |
| DB | 테이블·컬럼·제약조건(`backend/db/02_create_tables.sql`), 실제 데이터 |
| 오류 응답 | `controller/GlobalExceptionHandler.java`: 어떤 예외가 어떤 상태 코드로 바뀌는지 |

**이 프로젝트에서 상태 코드가 나오는 곳**

| 응답 | 주로 나오는 곳 |
|---|---|
| 400 `VALIDATION` (`fieldErrors` 있음) | `@Valid` 실패(`MethodArgumentNotValidException`) 또는 Service의 칸별 검사 |
| 400 `VALIDATION` (`fieldErrors` 빈 배열) | JSON 형식 오류, 날짜·enum 변환 실패(`HttpMessageNotReadableException`), 쿼리 값 자료형 오류 |
| 401 `UNAUTHENTICATED` | 쿠키 없음, 토큰 만료(60분), 위조, 탈퇴한 계정 |
| 401 `LOGIN_FAILED`, 429 | `AuthService.login`, 실패 기록(`attempt_failure`) |
| 403 `FORBIDDEN` | Service의 권한 검사, 허용하지 않은 Origin(CORS) |
| 404 `NOT_FOUND` | 현재 팀원이 아님(대상이 있어도 404), 없는 대상, 주소의 id가 숫자가 아님, 없는 주소·메서드 |
| 409 | `TASK_LOCKED`·`LOCK_LOST`(편집 잠금), `LIMIT_EXCEEDED`(한도) |
| 500 `PROCESS_FAILED` | 처리하지 못한 예외. 로그에는 예외 클래스 이름만 남으므로, 클래스 이름으로 원인 후보를 좁힙니다 |

### 4. 확정과 추정 구분
- **확정:** 파일명·메서드·줄, 로그나 실제 응답으로 직접 확인한 원인
- **추정:** 코드만 보고 가능성이 있다고 판단한 원인. 왜 그렇게 보는지와 무엇을 확인하면 확정되는지 함께 적습니다
- 확인하지 않은 내용을 확정된 원인으로 쓰지 않습니다

## 실행해도 되는 것

- 코드·설정·문서·로그 읽기
- 데이터가 바뀌지 않는 요청: `GET` 조회, 로그인 확인(로그인은 접속 기록만 남김)
- DB의 `SELECT` 조회

## 제한 사항

- **승인 전에는 코드, 설정, DB를 바꾸지 않습니다.** 수정 방향만 제안하고, 사용자가 승인하면 그때 고칩니다
- **데이터가 바뀌는 요청은 승인 없이 실행하지 않습니다.** `POST`·`PATCH`·`DELETE` 요청, DB의 `INSERT`·`UPDATE`·`DELETE`가 해당합니다. 재현에 필요하면 무엇을 바꾸는 요청인지 설명하고 먼저 승인을 받습니다
- 로그인 실패를 일부러 여러 번 일으키지 않습니다. 5번 연속 실패하면 그 계정이 10분 동안 막힙니다
- **비밀번호, 토큰, API 키를 출력하지 않습니다.** 사용자 입력·로그·설정 파일·쿠키 값에 있으면 `***`로 가려서 보여 줍니다(`application.yaml`의 DB 비밀번호·JWT 서명 키, `teamplan_token` 쿠키 값 포함)

## 결과 형식

아래 다섯 제목으로 답합니다.

### 오류 현상
- 요청(메서드, 주소, 본문 요약)과 실제 응답(상태 코드, `code`, `message`, `fieldErrors`)
- 명세가 기대하는 응답과 다른 점

### 원인과 근거
- 최초 실패 지점: 파일, 메서드, 줄
- 근거: 코드 내용, 로그, 응답
- 각 원인에 **확정** 또는 **추정** 표시

### 수정 방향
- 고칠 파일과 메서드, 바꿀 내용
- 명세·정책·DB 구조 변경이 필요하면 따로 표시하고, 이유와 영향 범위를 설명합니다(CLAUDE.md 개발 규칙)
- 승인 전이므로 코드는 고치지 않았다고 적습니다

### 재현 테스트
- 같은 오류를 다시 일으키는 요청(curl 또는 Postman Collection `postman/teamplan.postman_collection.json`의 요청 이름)
- 필요한 로그인 계정과 데이터 상태
- 데이터가 바뀌는 요청이면 그렇다고 표시합니다
- 수정 후 확인할 기대 결과(상태 코드, 응답 필드)

### 추가 확인 항목
- 원인을 확정하려면 더 필요한 정보와 확인 방법
- 같은 원인으로 영향을 받을 수 있는 다른 API
