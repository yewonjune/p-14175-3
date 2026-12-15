# p-14175-3

[스프링부트, 인증, 인가](https://www.slog.gg/p/14181) 강의를 따라 만드는 실습 프로젝트입니다.
글/댓글 REST API에 **인증**(요청한 사람이 누구인지)과 **인가**(그 일을 해도 되는지)를 단계적으로 붙여 나갑니다.

## 진행 상황

| 부 | 강의 | 주제 | 상태 |
| --- | --- | --- | --- |
| 1부 | 1 ~ 40강 | API KEY | 완료 |
| 2부 | 41 ~ 59강 | HTTP ONLY 쿠키 | 완료 |
| 3부 | 60 ~ 89강 | Access Token (JWT) | 완료 |
| 4부 | 90 ~ 132강 | 스프링 시큐리티 | 122강까지 진행 |

커밋 메시지의 번호(`119`, `119-2` …)가 강의 번호입니다.

## 기술 스택

- JDK 25, Spring Boot 4.2.0, Gradle (Kotlin DSL)
- Spring Security, JWT (jjwt)
- Spring Data JPA, H2 (개발: 파일 DB `./db_dev`, 테스트: 메모리 DB)
- Validation, Lombok, springdoc-openapi (Swagger UI)

## 실행

```bash
./gradlew bootRun   # http://localhost:8080
./gradlew test      # 테스트
```

- API 문서: `/swagger-ui/index.html`
- H2 콘솔: `/h2-console`
- Postman 컬렉션: [`postman/p-14175-3.postman_collection.json`](postman/p-14175-3.postman_collection.json)

샘플 회원은 `system`, `admin`, `user1`, `user2`, `user3`이고 비밀번호는 모두 `1234`입니다.
개발 환경에서는 각 회원의 apiKey가 아이디와 같습니다. (예: `user1`의 apiKey는 `user1`)

> 비밀번호는 암호화해서 저장합니다(104강). 그 전에 만들어진 `db_dev` 파일이 남아 있으면 로그인이 되지 않으니, 서버를 끄고 `db_dev.mv.db`를 지운 뒤 다시 실행하세요.

## 인증 방법

로그인하면 **apiKey**(바뀌지 않는 열쇠)와 **accessToken**(수명 20분짜리 JWT)을 함께 받습니다.

```http
POST /api/v1/members/login
Content-Type: application/json

{ "username": "user1", "password": "1234" }
```

이후 요청에는 아래 둘 중 한 가지 방법으로 실어 보냅니다.

- **헤더** (앱, Postman): `Authorization: Bearer {apiKey} {accessToken}`
- **쿠키** (브라우저): 로그인 응답이 `apiKey`, `accessToken`을 HttpOnly 쿠키로 심어 주고, 브라우저가 요청마다 자동으로 붙입니다.

서버는 accessToken이 유효하면 그것만으로 회원을 알아냅니다(DB 조회 없음).
accessToken이 만료됐거나 틀렸으면 apiKey로 회원을 찾고, 새 accessToken을 쿠키와 `Authorization` 응답 헤더로 다시 내려 줍니다.

## API

| 요청 | 설명 | 누가 |
| --- | --- | --- |
| `POST /api/v1/members` | 회원가입 | 누구나 |
| `POST /api/v1/members/login` | 로그인 | 누구나 |
| `DELETE /api/v1/members/logout` | 로그아웃 (쿠키 삭제) | 누구나 |
| `GET /api/v1/members/me` | 내 정보 | 로그인 |
| `GET /api/v1/posts`, `GET /api/v1/posts/{id}` | 글 목록, 한 건 | 누구나 |
| `POST /api/v1/posts` | 글 작성 | 로그인 |
| `PUT`, `DELETE /api/v1/posts/{id}` | 글 수정, 삭제 | 작성자 본인 |
| `GET /api/v1/posts/{postId}/comments`, `…/{id}` | 댓글 목록, 한 건 | 누구나 |
| `POST /api/v1/posts/{postId}/comments` | 댓글 작성 | 로그인 |
| `PUT`, `DELETE /api/v1/posts/{postId}/comments/{id}` | 댓글 수정, 삭제 | 작성자 본인 |
| `GET /api/v1/adm/members`, `…/{id}` | 회원 목록, 한 건 (아이디 포함) | 관리자 |
| `GET /api/v1/adm/posts/count` | 전체 글 개수 | 관리자 |

- 관리자는 아이디가 `system` 또는 `admin`인 회원입니다.
- 오류 응답은 `{ "resultCode": "401-1", "msg": "…" }` 모양이고, HTTP 상태코드는 `resultCode`의 앞 세 자리입니다.

## 오류 응답

| 상황 | resultCode | msg |
| --- | --- | --- |
| 로그인이 필요한 요청인데 인증 정보가 없음 | `401-1` | 로그인 후 이용해주세요. |
| `Authorization` 헤더가 `Bearer `로 시작하지 않음 | `401-2` | Authorization 헤더가 Bearer 형식이 아닙니다. |
| 없는 apiKey | `401-3` | API 키가 유효하지 않습니다. |
| 로그인: 없는 아이디 / 틀린 비밀번호 | `401-1` | 존재하지 않는 아이디입니다. / 비밀번호가 일치하지 않습니다. |
| 관리자가 아닌데 관리자용 주소 요청 | `403-1` | 권한이 없습니다. |
| 남의 글·댓글 수정 / 삭제 | `403-1` / `403-2` | N번 글(댓글) 수정(삭제) 권한이 없습니다. |
| 회원가입: 이미 있는 아이디 | `409-1` | 이미 존재하는 아이디입니다. |

## 요청이 처리되는 순서

```text
요청
 → CustomAuthenticationFilter   누구인지 알아낸다 (apiKey, accessToken 확인 → 시큐리티에 등록)
 → SecurityConfig 의 규칙       이 주소에 들어와도 되는지 본다 (누구나 / 로그인 / 관리자)
 → 컨트롤러                     rq.getActor() 로 회원을 꺼내 쓰고, "내 글인지" 같은 세부 검사를 한다
```

- [`CustomAuthenticationFilter`](src/main/java/com/back/global/security/CustomAuthenticationFilter.java): 인증. 요청마다 한 번만 합니다.
- [`SecurityConfig`](src/main/java/com/back/global/security/SecurityConfig.java): 주소별 접근 규칙. API는 기본이 "로그인 필요"이고, 허용할 것만 적어 둡니다.
- [`Rq`](src/main/java/com/back/global/rq/Rq.java): 필터가 알아낸 회원을 요청 동안 보관했다가 `getActor()`로 돌려주고, 쿠키·헤더를 다룹니다.
- 글·댓글의 "작성자 본인만" 검사는 [`Post`](src/main/java/com/back/domain/post/post/entity/Post.java), [`PostComment`](src/main/java/com/back/domain/post/postComment/entity/PostComment.java) 안에 있습니다.

## 인증 방식이 바뀌어 온 과정

```text
작성자를 user1 로 고정 (5강)
 → 아이디·비밀번호를 요청마다 전송 (9~11강)
 → 비밀번호 대신 apiKey (15강), 로그인으로 apiKey 발급 (20강)
 → Authorization: Bearer 헤더 (23강), 인증 코드를 Rq 한 곳으로 (33강)
 → HttpOnly 쿠키로도 인증 (48~51강), 로그아웃 (55강)
 → accessToken(JWT)으로 DB 조회 줄이기 (60~75강), 만료되면 apiKey 로 재발급 (~89강)
 → 스프링 시큐리티 도입, 비밀번호 암호화 (96~104강)
 → 인증을 필터로 옮기고 시큐리티에 알려 주기 (105~118강)
 → 관리자·로그인 검사를 시큐리티 규칙으로 (119~120강)
 → Rq 의 중복 인증 제거 (122강)
```

## 학습 노트

강의별로 배운 내용은 [`docs/STUDY_NOTES.md`](docs/STUDY_NOTES.md)에 정리합니다. (현재 122강까지)
