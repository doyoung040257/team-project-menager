---
name: update-postman
description: API 개발 후 Postman Collection json 파일 생성
disable-model-invocation: false
---

# Postman Collection 갱신

API를 만든 뒤 Postman Collection json 파일을 만들거나 고치고, 그 요청으로 API를 테스트합니다.
목적: API 테스트를 편하게 하려고, API를 만들 때마다 Collection을 최신 상태로 유지합니다.

## 입력값

갱신할 API: $ARGUMENTS

- 예: `6.4`, `POST /api/teams/{teamId}/tasks`, `업무 등록`, `6장 전체`
- 비어 있으면 Collection에 없는 구현된 API를 찾아 목록을 보여 주고, 어느 API를 갱신할지 묻습니다

## 파일

- Collection: `postman/teamplan.postman_collection.json` (없으면 새로 만듭니다)
- 형식: Postman Collection v2.1 (`info.schema`는 `https://schema.getpostman.com/json/collection/v2.1.0/collection.json`)

## 순서

1. CLAUDE.md와 docs/api-spec.md에서 대상 API의 절(주소, 권한, Request Body, 검증, 성공·실패 응답)을 읽습니다
2. 실제 Controller와 요청 DTO를 읽어 주소, HTTP 메서드, 필드 이름이 명세와 같은지 확인합니다
   - 명세와 코드가 다르면 Collection은 **코드 기준**으로 만들고, 다른 점을 보고에 적습니다. 코드와 문서는 고치지 않습니다
   - 아직 구현되지 않은 API는 Collection에 넣지 않습니다
3. 기존 Collection을 읽고, 대상 API만 추가하거나 고칩니다. 다른 요청은 그대로 둡니다
4. 요청을 테스트하고 결과를 보고합니다

## Collection 작성 규칙

- **폴더:** api-spec 장 단위로 나눕니다. `4. 인증·내 정보`, `5. 팀`, `6. 업무`
- **요청 이름:** `6.4 업무 등록`처럼 api-spec 절 번호 + 이름
- **변수:** 주소와 id는 Collection 변수로 씁니다
  - `baseUrl` = `http://127.0.0.1:8080` (서버가 `server.address: 127.0.0.1`에만 열려 있어, `localhost`가 IPv6 `::1`로 연결되면 접속이 거부될 수 있음. 쿠키도 이 주소 기준으로 저장되므로 한 주소로 통일)
  - `teamId`, `taskId`, `userId`, `inviteCode` 등. 주소는 `{{baseUrl}}/api/teams/{{teamId}}/tasks` 형식으로 씁니다. 처음 값은 `backend/db/03_insert_data.sql`의 실제 id로 둡니다
- **로그인:** 인증은 HttpOnly 쿠키 `teamplan_token`(Path=`/api`, 60분)입니다(api-spec 1.3). `4.2 로그인` 요청을 Collection 맨 앞에 두면 Postman 쿠키 저장소가 이후 요청에 자동으로 보냅니다. `Authorization` 헤더는 넣지 않습니다
  - 로그인 계정은 `backend/db/README.md`의 개발용 가상 계정을 씁니다
  - 쿠키는 한 사람 것만 유지되므로, 권한이 다른 사람이 필요하면 `4.2 로그인 (팀장 김민지)`, `4.2 로그인 (팀원 …)`처럼 계정별 로그인 요청을 두고 그 뒤에 요청을 배치합니다
  - 60분이 지나면 401이 나므로 로그인 요청부터 다시 실행합니다
  - 로그인 실패 예시는 1~2개만 둡니다. 같은 이메일로 5번 연속 실패하면 10분 동안 429가 되어 이후 테스트가 막힙니다(T-4)
- **Origin 헤더:** 넣지 않습니다. 허용 주소(`http://localhost:3000`)가 아닌 Origin을 보내면 403입니다(T-7)
- **본문:** `raw` + JSON, `Content-Type: application/json` 헤더를 붙입니다. 예시 값은 api-spec의 검증 규칙을 통과하는 값으로 씁니다
  - 마감일은 고정 날짜를 쓰지 않습니다. 날이 지나면 400이 나므로 `prerequest` 스크립트에서 KST 오늘 날짜를 `{{today}}` 변수로 만들어 씁니다(과거 날짜 실패 예시는 `{{yesterday}}`)
- **다시 실행:** 삭제·나가기·잠금처럼 데이터를 바꾸는 요청은 다시 실행하면 결과가 달라집니다. 이런 요청은 Collection 안에서 대상을 새로 만든 뒤(`pm.collectionVariables.set`) 그 대상에 실행해서, 처음 데이터를 건드리지 않고 여러 번 돌릴 수 있게 합니다
- **실패 예시:** 명세의 주요 실패 응답마다 요청을 하나씩 둡니다. 예: `6.4 업무 등록 - 제목 없음 (400)`, `6.4 업무 등록 - 팀원이 담당자 지정 (403)`
- **테스트 스크립트:** 요청마다 `event`의 `test` 스크립트로 다음을 확인합니다
  - 상태 코드 (`pm.response.to.have.status(201)`)
  - 성공: 명세의 필수 필드가 응답에 있는지
  - 실패: `code` 값과 `fieldErrors`의 `field` (api-spec 1.5 형식)
  - 만든 대상의 id가 다음 요청에 필요하면 `pm.collectionVariables.set("taskId", ...)`로 저장합니다
- json 문법이 맞는지 확인한 뒤 저장합니다

## 테스트

- 로컬 서버(`http://127.0.0.1:8080`)가 켜져 있는지 먼저 확인합니다. 꺼져 있으면 켜 달라고 요청하고 기다립니다
- `newman`이 설치되어 있으면 `newman run postman/teamplan.postman_collection.json --folder "<폴더명>"`로 실행합니다
- 없으면 설치하지 않습니다. 새 도구가 필요하면 먼저 승인을 받습니다. 그 대신 Collection과 같은 요청을 `curl`로 보내 확인합니다(쿠키는 `-c`/`-b` 파일로 유지)
- 테스트는 로컬 개발 DB(`teamplan_dev`)에 데이터를 만듭니다. 기존 데이터를 지우거나 초기화하지 않으며, 만든 테스트 데이터는 보고에 적습니다

## 보고

- 추가·수정한 요청 목록 (폴더, 요청 이름, 메서드, 주소)
- 테스트 결과: 요청별 통과·실패, 실패한 경우 실제 상태 코드와 응답
- 명세와 코드가 다른 점
- 테스트 중 DB에 만든 데이터
- 확인하지 못한 것 (서버를 켜지 못함, 여러 사람이 필요한 경우 등)

## 하지 않는 것

- 백엔드·프론트엔드 코드, 문서, DB 구조를 고치지 않습니다
- 대상이 아닌 API의 요청을 지우거나 바꾸지 않습니다
- 토큰·비밀번호 같은 비밀 값을 Collection 변수의 기본값이나 환경 파일에 따로 저장하지 않습니다. 가상 데이터 계정 정보만 씁니다
