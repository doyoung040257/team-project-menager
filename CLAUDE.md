# 팀플랜 — 팀 프로젝트 업무 관리 서비스

대학생·부트캠프 수강생을 위한 팀 업무 관리 웹 서비스. 차별점은 변경 이력 기반 팀원별 기여 기록.
1인 기획·개발, 포트폴리오 목적, 배포까지 완료가 목표.

**현재 단계:** 기획·화면 설계·디자인 가이드·프로토타입·시스템 설계·개발 계획 완료. 개발 프로젝트는 아직 만들지 않음. 일정·배포 환경 미정.
**기술 스택:** Next.js · Spring Boot · Spring Data JPA · MySQL (docs/architecture.md)

## 문서 지도

| 파일 | 역할 |
|---|---|
| docs/idea.md | 처음 아이디어 |
| docs/service-proposal.md | 서비스 목적과 방향 |
| docs/prd.md | MVP 범위, 요구사항(R-xx), 완료 기준, 미정 사항 |
| docs/features.md | 기능별 요구사항(A~F), 결정 번호 D·P·S·O-n |
| docs/policies.md | 주제별 서비스 정책과 예외 상황 |
| docs/ui-spec.md | 화면 목록(SCR·M·E), 사용자 흐름, 화면 결정 U-n |
| docs/design-guide.md | 색·글자·간격·컴포넌트, 디자인 변수(11장), 결정 G-n |
| docs/architecture.md | 기술별 역할, 데이터·API·코드 구조, 로컬 연결, 기술 결정 T-n, 남은 기술 결정(10장) |
| docs/erd.md | MySQL 테이블·컬럼·제약조건·관계, 등록·수정·삭제 규칙, 결정 DB-n |
| docs/api-spec.md | REST API별 요청·응답 필드, 권한, 검증, 오류 예시, 컬럼↔필드 대응, 결정 API-n |
| docs/development-plan.md | 개발 작업 계획(W-nn): 작업별 범위·참고 문서·선행 작업·완료 확인, 의존 관계, 디렉터리 구성, 개발 전 결정 |
| prototype/index.html, styles.css | 정적 프로토타입. JS 없음, `#화면ID`로 화면 전환. `wf-` 클래스는 설명용 |
| image/ | 디자인 캡처 |

문서 우선순위: 범위는 prd, 기능은 features, 정책은 policies, 화면은 ui-spec, 시각 요소는 design-guide, 기술 구조는 architecture, 데이터베이스는 erd, 요청·응답과 API 동작은 api-spec, 작업 순서와 범위는 development-plan.

## 공통 규칙
- 작업 유형(기획/디자인/시스템 설계·개발)에 맞는 규칙을 적용하고, 시작 전에 관련 문서를 먼저 읽는다
- 중요한 질문은 한 번에 하나씩, 선택지와 추천 이유를 함께 제시한다. 중요한 결정은 사용자가 내린다
- 문서끼리 내용이 충돌하면 임의로 정하지 말고 질문한다
- 확정된 기능·정책·디자인을 임의로 바꾸거나 추가하지 않는다
- 새 결정은 해당 문서의 번호 체계를 이어 쓴다(R-xx, D·P·S·O-n, U-n, G-n, T-n, DB-n, API-n)
- 한 문서를 바꾸면 관련 문서와 프로토타입에도 일관되게 반영한다

## 기획 작업
- 아이디어는 idea.md, 목적·방향은 service-proposal.md로 확인한다
- MVP·개발 범위는 prd.md, 기능 요구사항은 features.md, 정책·예외는 policies.md를 기준으로 관리한다
- prd 6.2에서 보류한 기능은 사용자 결정 없이 범위에 넣지 않는다

## 디자인 작업
- 기획 문서와 정책을 바탕으로 디자인한다
- 화면 구성·흐름은 ui-spec.md, 시각 일관성은 design-guide.md를 따른다(새 화면은 8장 순서와 점검표)
- 색·크기는 design-guide 11장 변수로만 쓰고, 글꼴(Pretendard)·레이아웃·컴포넌트를 prototype/styles.css와 맞춘다
- 디자인을 바꾸면 design-guide, ui-spec, prototype에 함께 반영한다

## 시스템 설계·개발
- 기술 구조는 architecture.md, 데이터베이스 설계는 erd.md, 요청·응답과 API 동작은 api-spec.md를 기준으로 한다
- 구현할 기능과 권한은 기획 문서(prd, features)와 서비스 정책(policies)을 따른다
- 구현 작업은 development-plan.md에서 선택한 작업(W-nn)의 범위만 진행한다. 범위 밖의 기능·API·입력 칸은 더하지 않는다
- 문서끼리 다르거나 설계를 바꿔야 한다면 구현하기 전에 먼저 확인한다. 확인받은 변경은 해당 문서에 먼저 반영한 뒤 구현한다
- architecture.md 10장의 남은 결정은 사용자에게 선택지를 제시하고 결정을 받는다
- 완료 기준은 prd 8장(배포 환경 동작, 권한표 서버 테스트, 떠난 팀원·탈퇴 규칙 검증)
