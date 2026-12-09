# p-14175-3

[스프링부트, 인증, 인가](https://www.slog.gg/p/14181) 1강 ~ 52강 실습 프로젝트입니다. (1부 API KEY 1~40강, 2부 HTTP ONLY 쿠키 41~52강)
글/댓글 REST API에 **"요청자가 누구인지"(인증)**와 **"그 일을 해도 되는지"(인가)**를 단계적으로 붙입니다.

- 24강까지: 로그인으로 apiKey를 받아 `Authorization: Bearer` 헤더로 글 작성을 인증
- 40강까지: 인증 코드를 `Rq.getActor()`로 모으고, 글/댓글 수정·삭제는 **작성자 본인만** 가능 (403)
- 52강까지: 로그인하면 apiKey를 **HttpOnly 쿠키**로도 발급하고, 서버는 **헤더 또는 쿠키**로 인증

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
  - 인증 설정은 컬렉션에 한 번만 있고, 폴더와 요청은 상속합니다(26강). 회원가입/로그인만 No Auth입니다.

샘플 회원은 `system`, `admin`, `user1`, `user2`, `user3`이고 비밀번호는 모두 `1234`입니다.
각 회원의 apiKey는 H2 콘솔에서 다음 쿼리로 확인합니다.

```sql
select username, api_key from member;
```

## 회원 API (18~20강, 40강, 48강)

| 요청 | 성공 | 실패 |
| --- | --- | --- |
| `POST /api/v1/members` 회원가입<br>`{ username, password, nickname }` | 201 `201-1` `{name}님 환영합니다. 회원가입이 완료되었습니다.`<br>`data` = MemberDto | 409 `409-1` 이미 존재하는 아이디입니다.<br>400 `400-1` 입력값 검증 실패 |
| `POST /api/v1/members/login` 로그인<br>`{ username, password }` | 200 `200-1` `{name}님 환영합니다.`<br>`data` = `{ item: MemberDto, apiKey }`<br>응답 헤더 `Set-Cookie: apiKey=...; Path=/; HttpOnly` | 401 `401-1` 존재하지 않는 아이디입니다.<br>401 `401-2` 비밀번호가 일치하지 않습니다. |
| `GET /api/v1/members/me` 내 정보 (인증 필요) | 200 `200-1` `{name}님의 정보입니다.`<br>`data` = MemberDto | 아래 "인증 실패" 표 |

- `MemberDto`는 `id`, `createDate`, `modifyDate`, `name`만 담습니다. username, password, apiKey는 넣지 않습니다(최소공개원칙).
- apiKey는 비밀번호로 본인임을 증명한 **로그인 응답에서만** 받습니다. 회원가입 응답에는 없습니다.

## 인증과 인가 (52강 기준)

```http
POST /api/v1/members/login
Content-Type: application/json

{ "username": "user1", "password": "1234" }
```

로그인하면 apiKey를 두 가지로 받습니다. 인증이 필요한 요청에는 둘 중 하나만 있으면 됩니다.

| 방법 | 누가 주로 쓰나 | 보내는 법 |
| --- | --- | --- |
| `Authorization: Bearer {apiKey}` 헤더 (1순위) | 앱, Postman | 응답의 `data.apiKey`를 저장해 두고 직접 붙임 |
| `apiKey` HttpOnly 쿠키 (2순위) | 웹(브라우저) | 브라우저가 자동으로 붙임. 자바스크립트로는 읽을 수 없음(XSS 방어) |

```http
POST /api/v1/posts
Authorization: Bearer {apiKey}
Content-Type: application/json

{ "title": "제목입니다.", "content": "내용입니다." }
```

인증이 필요한 요청: 글/댓글 **작성·수정·삭제**, **내 정보**. 조회는 누구나 할 수 있습니다.

**인증 실패** (`Rq.getActor()`, 33·37·51강)

| 상황 | HTTP | resultCode | msg |
| --- | --- | --- | --- |
| 헤더에도 쿠키에도 apiKey 없음 | 401 | `401-1` | `로그인 후 이용해주세요.` |
| 헤더가 `Bearer `로 시작하지 않음 | 401 | `401-2` | `Authorization 헤더가 Bearer 형식이 아닙니다.` |
| 존재하지 않는 apiKey | 401 | `401-3` | `API 키가 유효하지 않습니다.` |

**인가 실패** (작성자 본인이 아님, `Post`/`PostComment`의 `checkActorCanModify/Delete`, 36·38강)

| 상황 | HTTP | resultCode | msg |
| --- | --- | --- | --- |
| 남의 글/댓글 수정 | 403 | `403-1` | `N번 글(댓글) 수정 권한이 없습니다.` |
| 남의 글/댓글 삭제 | 403 | `403-2` | `N번 글(댓글) 삭제 권한이 없습니다.` |

모든 응답은 `RsData` 형식(`resultCode`, `msg`, `data`)이고, HTTP 상태코드는 `resultCode`의 앞자리에서 정해집니다.

## 강의별 요약 (1강 ~ 52강)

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
| 025 | 헤더가 없을 때 | `MissingRequestHeaderException`을 `400-1`로 처리 |
| 026 | Postman 인증 상속 | 요청 → 폴더 → 컬렉션 순서로 인증 설정을 찾음 |
| 027 | 글 수정 인가 | 작성자가 아니면 `403-1`. LAZY 프록시 때문에 `BaseEntity.equals`를 `instanceof` + `getId()`로 |
| 028 | 글 삭제 인가 | 작성자가 아니면 403 |
| 029 | 댓글 작성자 | 고정된 user1 대신 apiKey 주인이 작성자 |
| 030 | 댓글 수정/삭제 인가 | 작성자가 아니면 403 |
| 031 | Rq 추가 | 요청마다 새로 만들어지는 `@RequestScope` 도우미 |
| 032 | 한 요청 = 한 Rq | 컨트롤러에 들어간 rq는 대리 객체(프록시). 요청 안에서는 같은 Rq |
| 033 | 인증을 Rq로 | 5곳의 인증 코드 → `rq.getActor()`. `401-1`/`401-2`/`401-3` |
| 034 | Rq의 역할 | 컨트롤러 공통의 요청 관련 일. 서비스는 HTTP를 모름 |
| 035 | `@RequestScope` 제거 | `HttpServletRequest`도 프록시라 Rq는 1개로 충분 (요청별 값을 필드에 저장하지 않을 때) |
| 036 | 인가를 엔티티로 | `post.checkActorCanModify(actor)`, 삭제는 `403-2` |
| 037 | 로그인 안내 | 인증정보 없으면 `401-1 로그인 후 이용해주세요.` |
| 038 | 글 인가 테스트 | 남의 글 수정/삭제 → 403, 글은 그대로. 메시지에 글 번호 |
| 039 | 댓글 인가 테스트 | 남의 댓글 수정/삭제 → 403, 댓글은 그대로 |
| 040 | 내 정보 API | `GET /api/v1/members/me`, `rq.getActor()` 한 줄 |
| 041 | 로컬 스토리지 | 브라우저는 apiKey를 로컬 스토리지에 두고 매 요청 직접 붙임 |
| 042 | XSS | 글 속 스크립트가 다른 사람 브라우저에서 실행되는 공격 |
| 043 | XSS 탈취 시나리오 | 로그인한 채 글을 보기만 해도 로컬 스토리지의 apiKey가 털림 |
| 044 | 쿠키 자동 전송 | 쿠키는 요청마다 브라우저가 `Cookie` 헤더로 자동으로 붙임 |
| 045 | 쿠키 실험 | 쿠키를 만든 뒤 요청에만 `Cookie: myCookie=hello`가 붙는 것 확인 |
| 046 | HttpOnly 쿠키 | 자바스크립트로 못 읽지만 자동 전송은 됨 → XSS로 못 훔침 |
| 047 | 헤더와 쿠키 둘 다 | 앱은 헤더, 웹은 쿠키 → 서버는 둘 다 받기 |
| 048 | 로그인 시 쿠키 발급 | `Set-Cookie: apiKey=...`, `rq.setCookie()` |
| 049 | Path=/, HttpOnly | 모든 주소에 따라가고, 자바스크립트로 못 읽게 |
| 050 | 모든 요청에 쿠키 동행 | 로그인 후엔 어떤 요청이든 apiKey 쿠키가 붙음 |
| 051 | 쿠키로 인증 | 헤더가 없으면 apiKey 쿠키에서 찾음 |
| 052 | getActor 정리 | `getHeader`, `getCookieValue`, `Optional`로 null 처리 |

강의별 상세 정리는 [`docs/STUDY_NOTES.md`](docs/STUDY_NOTES.md)에 있습니다.

## 18강 ~ 24강 정리

17강까지의 남은 문제는 **"apiKey는 사람이 외울 수 없다"**였습니다. 18~24강은 이 문제를 로그인으로 풀고, 인증정보를 표준 자리(Authorization 헤더)로 옮깁니다.

### 18강 · 회원가입

- 로그인하려면 회원이 있어야 하므로 `POST /api/v1/members`부터 만듭니다.
- **테스트를 먼저** 작성하고(실패), 구현해서 통과시킵니다.
- 중복 아이디는 `ServiceException("409-1", ...)` → **409 Conflict**. 처리기를 새로 만들 필요 없이 11강의 ServiceException 처리기가 그대로 처리합니다.
- `Optional.ifPresent(_ -> throw ...)`는 값이 **있으면** 예외, `orElseThrow`는 값이 **없으면** 예외입니다.

### 19강 · 중복 체크를 서비스로 (리팩토링)

- 중복 체크가 컨트롤러에만 있으면, `MemberService.join`을 직접 부르는 곳(초기 데이터, 다른 서비스, 테스트)은 체크를 건너뜁니다.
- "아이디 중복 금지"는 HTTP와 상관없는 **업무 규칙**이므로 서비스에 둡니다.

| 컨트롤러 | 서비스 |
| --- | --- |
| 요청 받기, 입력 형식 검증(`@NotBlank`, `@Size`), 응답 만들기 | 업무 규칙(비즈니스 로직) |

- 서비스에서 던진 예외는 컨트롤러를 그대로 통과해 GlobalExceptionHandler가 응답으로 바꿉니다.
- 리팩토링은 동작은 그대로 두고 구조만 바꾸므로, 18강의 컨트롤러 테스트는 고치지 않아도 통과합니다.

### 20강 · 로그인

```text
사람: username/password만 기억
  → POST /api/v1/members/login
  → 서버가 apiKey를 돌려줌
  → 앱이 apiKey를 저장해 두고 이후 요청에 사용
```

- username/password는 **로그인할 때 한 번만** 네트워크를 오갑니다.
- 새로 만드는 것이 없으므로 201이 아니라 **200**, `@Transactional(readOnly = true)`입니다.
- 비밀번호가 URL(브라우저 기록, 서버 로그)에 남지 않도록 GET이 아니라 **POST**로 body에 담습니다.

### 21강 · Postman 컬렉션 변수

- `{{baseURL}}`, `{{apiKey}}`처럼 컬렉션 전체가 쓰는 변수로, 한 곳만 바꾸면 모든 요청에 반영됩니다.
- 회원 폴더(회원가입, 로그인)를 추가했습니다.
- 이때는 로그인 응답의 apiKey를 **손으로** 복사해 변수에 붙여 넣어야 했습니다.

### 22강 · 로그인하면 apiKey 변수 자동 갱신

로그인 요청의 **Post Response Script**(응답 직후 실행되는 JavaScript)입니다.

```js
if (pm.response.code !== 200) return;              // 실패하면 기존 값 유지
const apiKey = pm.response.json()?.data?.apiKey;   // data가 null이어도 오류 대신 undefined
if (!apiKey) return;
pm.collectionVariables.set("apiKey", apiKey);
```

- 이제 회원을 바꾸려면 **로그인 요청만 다시 보내면** 됩니다.

### 23강 · 인증정보는 Authorization 헤더에

```http
POST /api/v1/posts
Authorization: Bearer {apiKey}
```

- HTTP 헤더는 키-값 쌍(해시맵)이고, `Authorization`은 인증정보를 담는 **표준 자리**입니다.
- URL은 기록과 로그에 남기 쉽습니다. **URL은 "무엇을", 헤더는 "누가"**를 담습니다.
- **Bearer = 소지자**: 토큰을 가진 사람이 누구든 접근할 수 있으므로, 훔치면 그대로 쓸 수 있습니다.

```java
@RequestHeader(value = "Authorization", required = false) @NotBlank String authorization
...
if (!authorization.startsWith("Bearer ")) throw new ServiceException("401-2", ...);
String apiKey = authorization.substring("Bearer ".length());
```

| 요청 | 결과 |
| --- | --- |
| 헤더 없음 (예전 방식 `?apiKey=` 포함) | 400 `400-1` |
| `Bearer ` 없이 apiKey만 | 401 `401-2` |
| `Bearer {없는 키}` | 401 `401-1` |

### 24강 · Postman Authorization 탭

- 모든 요청에서 `?apiKey={{apiKey}}`를 지웠습니다.
- Headers 탭에 직접 쓰지 않고 **Authorization 탭 → Bearer Token → `{{apiKey}}`**를 씁니다. `Bearer `는 Postman이 붙여 줍니다.
- **컬렉션에 한 번** 설정하고, 각 요청은 "Inherit auth from parent"로 상속합니다.
- 회원가입과 로그인은 apiKey를 받기 전 요청이므로 **No Auth**입니다.

### 18~24강 전체 흐름

```text
① [회원] 로그인 (user2 / 1234)
     → 22강 스크립트가 컬렉션 변수 apiKey를 user2의 키로 갱신
② [글] 작성
     → 24강: Postman이 "Authorization: Bearer {apiKey}" 헤더를 자동으로 붙임
     → 23강: 서버가 헤더에서 apiKey를 꺼내 user2를 찾음
     → 작성자 "유저2"
```

## 25강 ~ 52강 정리

24강까지의 남은 문제는 **"수정·삭제에 본인 확인(인가)이 없다"**와 **"댓글 작성자가 user1로 고정"**이었습니다. 25~40강은 이를 해결하고 인증 코드를 `Rq`로 모읍니다. 41~52강은 **브라우저에서 apiKey를 안전하게 보관하는 법(HttpOnly 쿠키)**을 다룹니다.

### 25~30강 · 인증과 인가를 모든 쓰기 요청에

- **인증** = "너 누구야?" (apiKey로 회원 찾기, 실패 401)
- **인가** = "너 이거 해도 돼?" (작성자 본인인지, 실패 403)
- 글/댓글의 수정·삭제는 작성자만, 댓글 작성자는 apiKey 주인이 됩니다.
- `post.getAuthor()`는 LAZY라서 **프록시**입니다. 클래스도 다르고 `id` 필드도 비어 있으므로 `equals`를 이렇게 바꿨습니다.

```java
if (!(o instanceof BaseEntity that)) return false;
return getId() == that.getId();
```

### 31~35강 · Rq

```java
// 전: 컨트롤러 5곳에 7줄씩 복사
// 후:
Member actor = rq.getActor();
```

- `Rq`는 컨트롤러들이 공통으로 하는 **요청 관련 일**을 모아 둔 도우미입니다. 서비스는 HTTP를 모르게 둡니다.
- 컨트롤러(싱글톤)에 주입된 `rq`, `Rq`에 주입된 `req`/`resp`는 **프록시**라서, 쓸 때마다 "지금 처리 중인 요청"으로 연결됩니다.
- 그래서 `Rq`가 요청별 값을 필드에 저장하지 않는 한 `@RequestScope` 없이 1개로 충분합니다(35강). user1/user2 동시 요청 40번에도 작성자가 섞이지 않는 것을 확인했습니다.

### 36~40강 · 인가를 엔티티로, 실패 테스트, 내 정보

```java
post.checkActorCanModify(actor); // 아니면 403-1
post.checkActorCanDelete(actor); // 아니면 403-2
```

- "누가 이 글을 고칠 수 있나"는 글의 규칙이므로 글이 직접 판단합니다.
- 입력값 검사는 스프링이 해 주지만, 인증/인가는 직접 짠 코드라 **막혀야 하는 경우를 꼭 테스트**합니다(37~39강).
- `GET /api/v1/members/me`로 앱이 "내가 누구인지" 알 수 있습니다(40강).

### 41~47강 · 로컬 스토리지와 XSS, HttpOnly 쿠키

| | 로컬 스토리지 | 일반 쿠키 | HttpOnly 쿠키 |
| --- | --- | --- | --- |
| 새로고침/재시작 후 유지 | O | O | O |
| 요청에 자동으로 붙음 | X | O | O |
| 서버가 만들 수 있음 | X | O | O (서버만 가능) |
| 자바스크립트로 읽기 (XSS로 털림) | O | O | **X** |

- XSS: 필터링에 허점이 하나만 있어도, 로그인한 채로 그 글을 **보기만** 한 회원들의 apiKey가 해커에게 넘어갑니다(43강).
- 그래서 apiKey는 HttpOnly 쿠키에 둡니다. 앱은 쿠키가 잘 안 되므로 헤더도 계속 받습니다(47강).

### 48~52강 · 로그인 쿠키 발급과 쿠키 인증

```text
POST /api/v1/members/login
  → 응답 헤더 Set-Cookie: apiKey=...; Path=/; HttpOnly   (48~49강)
  → 이후 모든 요청에 브라우저가 Cookie: apiKey=... 자동 첨부  (50강)
  → Rq.getActor(): 헤더 없으면 쿠키에서 apiKey             (51강)
```

- `Path=/`가 없으면 쿠키는 로그인 주소(`/api/v1/members`) 아래로만 따라갑니다.
- 브라우저에서 확인: 로그인 후 `document.cookie`는 `""`인데, 헤더 없이 보낸 내 정보 조회와 글 작성은 유저1로 처리됩니다.
- 52강: `getActor()`에서 `getHeader(name, 기본값)`, `getCookieValue(name, 기본값)`을 분리해 null 체크를 없앴습니다.

## 인증 방식의 변화

```text
user1 하드코딩 (5강)
  → ?username=          사칭 가능 (9강)
  → ?username=&password= 사칭 차단, 하지만 매 요청마다 비밀번호 전송 (10~11강)
  → ?apiKey=            비밀번호 대신 서비스 전용 랜덤 키 (15강)
  → 로그인으로 apiKey 발급 (20강)
  → Authorization: Bearer {apiKey} 헤더 (23강)
  → rq.getActor() 한 곳으로 (33강)
  → 로그인 시 HttpOnly 쿠키 발급, 헤더 또는 쿠키로 인증 (48~51강)
```

## 문제 해결 현황

| 문제 | 상태 |
| --- | --- |
| 사칭이 가능하다 | ✅ 해결 (10강 password → 15강 apiKey) |
| 오류 응답이 통일되지 않는다 | ✅ 해결 (11강 ServiceException) |
| 매 요청마다 username/password를 보내야 한다 | ✅ 해결 (15강 apiKey) |
| 클라이언트에 username/password가 저장된다 | ✅ 해결 (15강 apiKey) |
| apiKey는 외워서 쓰기 어렵다 | ✅ 해결 (20강 로그인) |
| Postman에서 회원을 바꿀 때마다 apiKey를 손으로 복사해야 한다 | ✅ 해결 (22강 Post Response Script) |
| apiKey가 URL에 남는다 | ✅ 해결 (23강 Authorization 헤더) |
| 댓글 작성은 아직 user1로 고정되어 있다 | ✅ 해결 (29강) |
| 수정·삭제에 "본인만 가능" 같은 인가가 없다 | ✅ 해결 (27~30강, 36강 엔티티로) |
| 인증 코드가 컨트롤러마다 복사되어 있다 | ✅ 해결 (33강 Rq) |
| 로컬 스토리지의 apiKey가 XSS로 털린다 | ✅ 해결 (46~51강 HttpOnly 쿠키) |
| 로그아웃(쿠키 삭제)이 없다 | ❌ 미해결 (59강 예정) |
