# p-14175-3

[스프링부트, 인증, 인가 - 1부(API KEY)](https://www.slog.gg/p/14181) 1강 ~ 24강 실습 프로젝트입니다.
글/댓글 REST API에 **"요청자가 누구인지"** 확인하는 인증을 단계적으로 붙이고, 최종적으로 **글 작성을 `apiKey` 파라미터로 인증**합니다.

## 기술 스택

- JDK 25, Spring Boot 4.2.0, Gradle (Kotlin DSL)
- Spring Data JPA, H2 (개발: 파일 DB `./db_dev`, 테스트: 메모리 DB)
- Validation, Lombok, springdoc-openapi (Swagger UI)

## 실행

```bash
./gradlew bootRun   # http://localhost:8080
./gradlew test      # 테스트
```

- Swagger UI: `/swagger-ui/index.html`
- H2 콘솔: `/h2-console`
- Postman 컬렉션: [`postman/p-14175-3.postman_collection.json`](postman/p-14175-3.postman_collection.json)
  - [회원] 로그인을 보내면 apiKey 변수가 자동으로 갱신되고, 나머지 요청에 `Authorization: Bearer {{apiKey}}`가 자동으로 붙습니다.

샘플 회원은 `system`, `admin`, `user1`, `user2`, `user3`이고 비밀번호는 모두 `1234`입니다.
각 회원의 apiKey는 H2 콘솔에서 다음 쿼리로 확인합니다.

```sql
select username, api_key from member;
```

## 로그인과 글 작성 (apiKey 인증)

```http
POST /api/v1/members/login
Content-Type: application/json

{ "username": "user1", "password": "1234" }
```

응답의 `data.apiKey`를 저장해 두고, 글 작성 요청의 `Authorization` 헤더에 담아 보냅니다.

```http
POST /api/v1/posts
Authorization: Bearer {apiKey}
Content-Type: application/json

{ "title": "제목입니다.", "content": "내용입니다." }
```

| 상황 | HTTP | resultCode | msg |
| --- | --- | --- | --- |
| 성공 | 201 | `201-1` | `N번 글이 작성되었습니다.` (작성자 = apiKey 주인) |
| Authorization 헤더 없음 | 400 | `400-1` | `authorization-NotBlank-must not be blank` |
| Bearer 형식이 아님 | 401 | `401-2` | `Authorization 헤더는 'Bearer {apiKey}' 형식이어야 합니다.` |
| 존재하지 않는 apiKey | 401 | `401-1` | `존재하지 않는 apiKey 입니다.` |

모든 응답은 `RsData` 형식(`resultCode`, `msg`, `data`)이고, HTTP 상태코드는 `resultCode`의 앞자리에서 정해집니다.

## 강의별 요약 (1강 ~ 24강)

| 태그 | 주제 | 핵심 |
| --- | --- | --- |
| 001 | 프로젝트 세팅 | JDK 25, Spring Boot 4.2.0, Gradle Kotlin DSL |
| 002 | 기반 프로젝트 가져오기 | 이전 강의(REST API 068) 코드를 `merge --squash`로 커밋 하나로 합침 |
| 003 | squash 안 했을 때 정리법 | 원격 재생성, `.git` 삭제, 재커밋 (squash 했으므로 작업 불필요) |
| 004 | 회원 엔티티와 샘플 회원 | 로그인/인증/인가 개념, `Member` 엔티티, 샘플 회원 5명 |
| 005 | 글/댓글에 작성자 | `@ManyToOne(fetch = LAZY) Member author`, 작성자는 임시로 user1 고정 |
| 006 | DTO에 작성자 정보 | `authorId`, `authorName` (댓글은 `postId`까지) |
| 007 | DTO 스펙 변경과 테스트 | 응답 필드가 늘면 테스트도 그 필드를 검증해 스펙을 고정 |
| 008 | 최소공개원칙 | 엔티티 대신 필요한 값만 DTO에 담음 (password 노출, 지연로딩 폭발 방지) |
| 009 | username으로 인증 (1차) | `?username=`, `@Validated` 파라미터 검증. **사칭 가능** |
| 010 | password까지 받기 | 사칭 차단. 하지만 오류 응답이 404와 500으로 제각각 |
| 011 | ServiceException | 인증 실패를 `401-1`, `401-2`로 통일. 처리기에서 `response.setStatus()` |
| 012 | ServiceException을 쓰는 이유 | 메시지는 사람용, **resultCode**는 프로그램용 약속 |
| 013 | 중간 정리 | 서버는 요청을 기억 못 하는 "금붕어" → 매 요청마다 신분증 필요 |
| 014 | 회원에게 apiKey 발급 | 가입 시 `UUID` 발급, `username`과 `apiKey`에 unique 제약 |
| 015 | apiKey로 글 작성 인증 | `?apiKey=`로 작성자 확인, 실패 시 `401-1`. 테스트와 Postman 반영 |
| 016 | apiKey의 보안 | 탈취 가능성은 같지만, 다른 사이트에 재사용되지 않고 재발급 가능해서 피해가 작음 |
| 017 | apiKey의 한계 | 사람이 외울 수 없음 → 로그인으로 apiKey를 발급받는 구조로 개선 예정 (TODO) |
| 018 | 회원가입 | `POST /api/v1/members`, 중복 아이디 `409-1`, 응답은 MemberDto (apiKey 제외) |
| 019 | 중복 체크를 서비스로 | 업무 규칙은 서비스에 → `join`을 누가 부르든 중복 체크 적용 |
| 020 | 로그인 | `POST /api/v1/members/login` → `item` + `apiKey` 반환 (200), 실패 `401-1`/`401-2` |
| 021 | Postman 컬렉션 변수 | 회원 폴더 추가, 모든 요청에 `{{apiKey}}` |
| 022 | Postman 자동 갱신 | 로그인 Post Response Script로 apiKey 변수 자동 저장 |
| 023 | Authorization 헤더 | `?apiKey=` 대신 `Authorization: Bearer {apiKey}`, `@RequestHeader` |
| 024 | Postman Bearer Token | 컬렉션 Authorization 탭에 Bearer `{{apiKey}}`, 요청은 상속 |

강의별 상세 정리는 [`docs/STUDY_NOTES.md`](docs/STUDY_NOTES.md)에 있습니다.

## 인증 방식의 변화

```text
user1 하드코딩 (5강)
  → ?username=          사칭 가능 (9강)
  → ?username=&password= 사칭 차단, 하지만 매 요청마다 비밀번호 전송 (10~11강)
  → ?apiKey=            비밀번호 대신 서비스 전용 랜덤 키 (15강)
  → 로그인으로 apiKey 발급 (20강)
  → Authorization: Bearer {apiKey} 헤더 (23강)
```

## 문제 해결 현황

| 문제 | 상태 |
| --- | --- |
| 사칭이 가능하다 | ✅ 해결 (10강 password → 15강 apiKey) |
| 오류 응답이 통일되지 않는다 | ✅ 해결 (11강 ServiceException) |
| 매 요청마다 username/password를 보내야 한다 | ✅ 해결 (15강 apiKey) |
| 클라이언트에 username/password가 저장된다 | ✅ 해결 (15강 apiKey) |
| apiKey는 외워서 쓰기 어렵다 | ✅ 해결 (20강 로그인) |
| apiKey가 URL에 남는다 | ✅ 해결 (23강 Authorization 헤더) |
| 댓글 작성은 아직 user1로 고정되어 있다 | ❌ 미해결 |
