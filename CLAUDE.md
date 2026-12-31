# 팀플랜 — 팀 프로젝트 업무 관리 서비스

대학생·부트캠프 수강생을 위한 팀 업무 관리 웹 서비스. 차별점은 변경 이력 기반 팀원별 기여 기록.
1인 기획·개발, 포트폴리오 목적, 배포까지 완료가 목표.

**현재 단계:** 개발 중(2026-12-28 시작, 진행 기록은 development-plan 9장). 일정·배포 환경 미정.
**기술 스택:** Next.js · Spring Boot · Spring Data JPA · MySQL (docs/architecture.md, 개발 규칙은 아래 "개발 규칙" 절)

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
| backend/ | Spring Boot 4.1.4 (Gradle Groovy, `com.teamplan`, Lombok). 로컬 MySQL `teamplan_dev` + Spring Data JPA(테이블·가상 데이터는 `backend/db` SQL) |
| frontend/ | Next.js (App Router, JavaScript). 디자인 변수는 `styles/globals.css` |

문서 우선순위: 범위는 prd, 기능은 features, 정책은 policies, 화면은 ui-spec, 시각 요소는 design-guide, 기술 구조는 architecture, 데이터베이스는 erd, 요청·응답과 API 동작은 api-spec, 작업 순서와 범위는 development-plan.

## 현재 작업 범위 (2026-12-28, development-plan 0장)
- 업무 등록·목록에 더해 W-13 나머지(상세·이력), W-14, W-15, W-19, W-20과 5.10 읽기 전용을 구현한다(0장 표). 2026-12-30 W-10 일부(5.1 내 팀 목록, 왼쪽 메뉴 팀 목록)를 더했다. 서버 자동 테스트는 사용자가 따로 지시할 때 쓴다. 2026-12-28부터 로컬 MySQL과 Spring Data JPA로 저장·조회한다(ArrayList 저장소는 없앰). 인증은 JWT를 담은 HttpOnly 쿠키(architecture T-1, T-22)이고 업무·팀 API의 요청한 사람은 토큰의 `sub`다. 화면은 회원가입·로그인·로그아웃과 쿠키 로그인 유지까지 연결했다
- AI: 프로젝트 구성, DTO, Controller, 데이터 모델, 임시 Repository, 목록 조회 기능, 프론트엔드
- 업무 등록 Service의 핵심 메서드(`TaskService.createTask`)는 처음에 사용자 몫이었으나, 2026-12-28 사용자 요청으로 AI가 작성했다

## 공통 규칙
- 작업 유형(기획/디자인/시스템 설계·개발)에 맞는 규칙을 적용하고, 시작 전에 관련 문서를 먼저 읽는다
- 중요한 질문은 한 번에 하나씩, 선택지와 추천 이유를 함께 제시한다. 중요한 결정은 사용자가 내린다(개발 중 질문 기준은 "개발 규칙 > 작업 범위와 의사결정"을 따른다)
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

## 개발 규칙

### 기술 스택
- 백엔드: Java 21, Spring Boot 4.1.x의 안정 버전, Gradle Groovy, Lombok
- 프론트엔드: Next.js App Router, React, JavaScript, CSS, npm
- DB를 연동하는 단계에는 MySQL 8과 Spring Data JPA를 사용한다
- docs/architecture.md와 위 기술이 충돌하면 적용 전에 알린다
- 현재 작업에 필요한 기술만 사용하고 미래 기능을 미리 구현하지 않는다

### 패키지와 클래스 구조
- controller, service, repository, dto, entity 패키지로 구분한다
- Controller는 `@RestController`와 `@GetMapping`, `@PostMapping`, `@PutMapping`, `@PatchMapping`, `@DeleteMapping` 중 필요한 어노테이션을 사용한다
- `@PathVariable`, `@RequestParam`, `@RequestBody`로 요청을 받고 `ResponseEntity`와 `HttpStatus`로 명세에 맞는 응답을 반환한다
- Service는 `@Service`를 붙인 일반 클래스로 작성하고 비즈니스 로직은 Service에서 처리한다. Service 인터페이스와 Impl 클래스는 만들지 않는다
- Controller와 Service는 `@RequiredArgsConstructor`를 붙이고 의존 객체를 `private final` 필드로 선언해 생성자 주입을 사용한다. 생성자를 중복 작성하거나 `@Autowired` 필드 주입을 사용하지 않는다
- DTO는 일반 class로 만들고 private 필드를 사용한다
  - 요청 DTO: `@Getter`, `@NoArgsConstructor`, 필요한 `@Setter`
  - 응답 DTO: `@Getter`, `@AllArgsConstructor`
  - getter, setter, 생성자를 Lombok과 중복 작성하지 않는다
- 데이터 모델의 필드와 자료형은 ERD와 API 명세를 확인해 결정한다. 수정이 필요한 필드는 의미가 분명한 수정 메서드로 변경한다
- Service에서 getter와 new 생성자로 DTO와 데이터 모델을 직접 변환한다. 별도 Mapper 클래스나 매핑 프레임워크는 기본적으로 사용하지 않는다

### Java 문법과 명명 규칙
- if/else, for, 향상된 for, 일반 메서드, 생성자, getter를 우선 사용한다
- ArrayList와 List를 기본으로 쓰고, 필요할 경우 HashMap과 HashSet을 사용한다
- 정해진 상태값은 필요할 때 enum으로 표현한다
- 람다식과 Stream은 단순해지는 경우 사용할 수 있지만, 복잡한 체이닝이나 중첩된 람다 대신 조건문과 반복문을 우선한다
- 불필요한 추상 클래스, 인터페이스, 제네릭 공통 클래스, record, Builder는 만들지 않는다
- Lombok은 `@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@RequiredArgsConstructor`를 용도에 맞게 사용한다
- 클래스명 PascalCase, 변수와 메서드명 camelCase, 패키지명 소문자, 상수명 UPPER_SNAKE_CASE. 이름은 기능을 설명하도록 작성한다

### Repository와 데이터 저장
- DB 연동 전에는 `@Repository` 일반 클래스에 ArrayList를 두고 add와 반복문으로 저장과 조회를 구현한다. 테스트 데이터는 서버에만 두고 같은 저장소를 공유한다
- JPA를 연동하는 단계에는 `@Entity`, `@Id`를 사용하고, 자동 증가 PK로 설계한 경우 `@GeneratedValue(strategy = GenerationType.IDENTITY)`를 사용한다
  - 엔티티에는 `@Getter`, `@NoArgsConstructor`를 사용한다. 필요한 매개변수 생성자나 수정 메서드는 엔티티의 필드와 ID 생성 방식에 맞춰 작성한다
  - 엔티티 전체에 `@Setter` 또는 `@Data`를 일괄 적용하지 않는다
- JPA Repository는 `JpaRepository<Entity, ID 타입>`을 상속하는 인터페이스로 작성한다. ID 타입은 ERD와 맞추고, BIGINT 식별자라면 Long을 사용한다. `save`, `findAll`, `findById`, `deleteById` 및 필요한 `findBy...` 쿼리 메서드를 우선 사용한다
- 수정은 필요한 경우 Service 메서드에 `@Transactional`을 붙여 엔티티를 조회한 뒤 수정 메서드를 호출한다. 변경 감지를 이용하고 `jakarta.transaction.Transactional`을 import한다
- DB 관계의 자바 매핑 방식은 ERD와 정책에 맞춰 연동 단계에서 결정한다
- 실제 데이터가 있는 DB의 테이블·데이터를 임의 삭제하거나 초기화하지 않는다

### 검증과 예외 처리
- 요청 필드의 필수 여부와 길이, 숫자 범위는 명세에 맞게 `@Valid`, `@NotBlank`, `@NotNull`, `@Size`, `@Min`, `@Max` 등을 필요한 경우만 사용한다
- Service에서 권한, 팀 소속, 자료의 존재 여부와 비즈니스 규칙을 검사한다
- 조회 실패를 성공 응답의 null로 처리하지 않는다
- 실패한 요청은 명세에 정한 상태 코드와 오류 응답을 반환한다
  - 간단한 비즈니스 오류는 `org.springframework.web.server.ResponseStatusException`과 `HttpStatus`로 전달한다
  - 공통 오류 JSON 형식이 명세에 있을 때만 하나의 `@RestControllerAdvice`와 필요한 `@ExceptionHandler`를 사용한다
- 검증이 끝나기 전에 데이터를 저장하거나 수정하지 않는다

### 프론트엔드
- 기존 HTML과 CSS 디자인(prototype)을 유지하면서 React 컴포넌트로 구현한다
- useState, useEffect, 이벤트 처리, fetch를 우선 사용한다
- 실제 API 응답을 표시하고 실패한 응답은 성공한 것처럼 처리하지 않는다
- 추가 UI 라이브러리, 전역 상태 관리 라이브러리, 별도 HTTP 요청 라이브러리를 임의로 도입하지 않는다

### 작업 범위와 의사결정
- 관련 기획·디자인·설계 문서를 읽고 선택된 기능만 구현한다
- Redis, Kafka, MapStruct, ModelMapper, QueryDSL, 복잡한 설계 패턴은 현재 요구사항에 필요하지 않으면 사용하지 않고, 도입 여부를 질문하지도 않는다
- 변수명, 파일명, 기존 기술 안에서의 구현 방법은 위 규칙에 따라 스스로 결정한다
- 기능, 정책, API, DB 구조, 기술 스택 변경이나 필수 정보 부족이 있을 때만 이유와 영향 범위를 설명하고 중요한 질문을 한 번에 하나씩 한다
- 새로운 기술이 꼭 필요하면 기존 방식으로 해결할 수 없는 이유를 설명하고 승인받는다
- 사용자가 직접 구현한다고 지정한 메서드는 완성하거나 수정하지 않는다
- 작업이 끝나면 변경한 파일, 실제 검증 결과, 검증하지 못한 사항을 알린다
