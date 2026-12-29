# 팀플랜

대학생·부트캠프 수강생을 위한 팀 업무 관리 웹 서비스입니다. 기획·설계 문서는 [docs/](./docs), 개발 순서는 [docs/development-plan.md](./docs/development-plan.md)에 있습니다.

| 폴더 | 내용 |
|---|---|
| `backend/` | Spring Boot 4.1.4 · Lombok (Java 21). 로컬 MySQL `teamplan_dev`를 Spring Data JPA로 씁니다(테이블·가상 데이터는 `backend/db`) |
| `frontend/` | Next.js 16.5 App Router (JavaScript). `/api` 요청은 백엔드로 넘깁니다 |
| `docs/` | 기획·디자인·시스템 설계 문서 |
| `prototype/` | 정적 프로토타입 (화면 비교용) |

## 로컬 실행

지금 단계는 데이터베이스와 로그인 없이 서버 안의 확인용 데이터로 동작합니다(docs/development-plan.md 0장). 서버를 다시 켜면 데이터가 처음 상태로 돌아갑니다.

### 백엔드 (127.0.0.1:8080, 이 PC에서만 접속)

```bash
cd backend
# 먼저 MySQL을 켜고 backend/db의 SQL로 teamplan_dev를 만들어 둡니다(backend/db/README.md)
./gradlew bootRun
./gradlew build      # 빌드와 테스트
```

| API | 설명 |
|---|---|
| `GET /api/teams/{teamId}` | 팀 머리 (api-spec 5.3) |
| `GET /api/teams/{teamId}/tasks` | 팀 업무 목록 (api-spec 6.3) |
| `POST /api/teams/{teamId}/tasks` | 업무 등록 (api-spec 6.4) |
| `GET /api/teams/{teamId}/members` | 팀원 목록, 읽기 전용 (api-spec 5.10) |
| `GET /api/teams/{teamId}/dashboard` | 팀 대시보드 (api-spec 6.2) |
| `GET /api/me/tasks?includeDone=` | 내 업무 (api-spec 6.1) |
| `GET /api/tasks/{taskId}` | 업무 상세 (api-spec 6.5) |
| `POST·DELETE /api/tasks/{taskId}/lock` | 편집 시작 / 편집 취소·수정 중단 (api-spec 6.6, 6.7) |
| `PATCH /api/tasks/{taskId}` | 업무 내용 수정 (api-spec 6.8) |
| `PATCH /api/tasks/{taskId}/status` | 상태 변경 (api-spec 6.9) |
| `PATCH /api/tasks/{taskId}/assignee` | 담당자 배정·변경·해제 (api-spec 6.10) |
| `DELETE /api/tasks/{taskId}` | 업무 삭제 (api-spec 6.11) |

확인용 데이터: 요청한 사람은 1번 김민지(팀 1 "캡스톤 3조" 팀장, 팀 2 "웹프로그래밍 2팀" 팀원)입니다.

### 프론트엔드 (localhost:3000)

```bash
cd frontend
npm install
npm run dev
```

- 백엔드를 먼저 켜고 http://localhost:3000 을 엽니다. 로그인 화면이 먼저 나옵니다
  - 처음 데이터 계정: `minji@example.com` 등(backend/db/README.md), 비밀번호 `teamplan1234!`
  - 로그인은 HttpOnly 쿠키로 유지되어 새로 고쳐도 60분 동안 풀리지 않습니다(ui-spec U-40)
  - `/` 내 업무, `/teams/1` 대시보드, `/teams/1/tasks` 업무 목록, `/tasks/1` 업무 상세
  - 김민지로 로그인하면 팀 1은 팀장 시점, 팀 2(`/teams/2`)는 팀원 시점입니다
- `127.0.0.1:3000`이 아니라 `localhost:3000`으로 엽니다. Next.js 개발 서버가 다른 주소에서 온 개발용 요청을 막아 화면이 멈춥니다
- 백엔드 주소를 바꾸려면 `.env.local`에 `BACKEND_URL`을 둡니다(`.env.example` 참고)
