package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;

// Rq = Request 의 줄임말. 여러 컨트롤러에서 똑같이 반복되는 "요청 관련 일"을 모아둔 도우미
// @RequestScope 없이 앱 전체에 1개만 있어도 된다.
// - req 는 스프링이 넣어준 대리 객체라서, 쓸 때마다 "지금 처리 중인 요청"으로 연결된다.
// - Rq 는 요청별 값을 필드에 저장하지 않고 읽기만 한다 → 요청끼리 섞일 일이 없다.
@Component
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req; // 대리 객체: 쓸 때마다 지금 요청으로 연결된다
    private final HttpServletResponse resp; // 대리 객체: 쓸 때마다 지금 응답으로 연결된다

    // 지금 요청을 보낸 회원(actor). 컨트롤러 5곳에 복사돼 있던 열쇠 확인 코드를 여기로 모았다.
    // apiKey 는 필수, accessToken 은 선택. accessToken 이 있고 진짜면 그것을 먼저 쓴다.
    public Member getActor() {
        String apiKey;
        String accessToken;

        String headerAuthorization = getHeader("Authorization", "");

        if (!headerAuthorization.isBlank()) {
            // 1순위: Authorization 헤더 (앱에서 주로 사용)
            // 형식: "Bearer apiKey" 또는 "Bearer apiKey accessToken"
            if (!headerAuthorization.startsWith("Bearer "))
                throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

            // 공백으로 최대 3조각 : ["Bearer", apiKey, accessToken]
            String[] headerAuthorizationBits = headerAuthorization.split(" ", 3);

            apiKey = headerAuthorizationBits[1];
            accessToken = headerAuthorizationBits.length == 3 ? headerAuthorizationBits[2] : "";
        } else {
            // 2순위: 쿠키 (웹에서 주로 사용, 브라우저가 자동으로 붙여 준다)
            apiKey = getCookieValue("apiKey", "");
            accessToken = getCookieValue("accessToken", "");
        }

        // 헤더에도 쿠키에도 열쇠가 없음
        if (apiKey.isBlank())
            throw new ServiceException("401-1", "로그인 후 이용해주세요.");

        Member member = null;

        // 먼저 accessToken 으로 시도 : 토큰이 진짜면 그 안에 적힌 id 가 곧 요청한 회원
        if (!accessToken.isBlank()) {
            Map<String, Object> payload = memberService.payload(accessToken);

            if (payload != null) {
                int id = (int) payload.get("id");
                member = memberService.findById(id) // 임시코드, 추후 DB 조회 없이 회원객체 생성할 예정
                        .orElse(null);
            }
        }

        // accessToken 이 없거나, 가짜거나, 만료됐으면 → 예전처럼 apiKey 로 회원을 찾는다
        if (member == null) {
            member = memberService
                    .findByApiKey(apiKey)
                    .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
        }

        return member;
    }

    // 요청 헤더 name 의 값. 없거나 비어 있으면 defaultValue → 호출하는 쪽에서 null 걱정을 안 해도 된다
    private String getHeader(String name, String defaultValue) {
        return Optional
                .ofNullable(req.getHeader(name))
                .filter(headerValue -> !headerValue.isBlank())
                .orElse(defaultValue);
    }

    // 요청에 붙어 온 쿠키 중 name 인 것의 값. 없거나 비어 있으면 defaultValue
    // 쿠키가 하나도 없으면 getCookies() 는 null → Optional 로 "null 이면 빈 배열" 로 바꿔서 처리
    private String getCookieValue(String name, String defaultValue) {
        return Arrays.stream(Optional.ofNullable(req.getCookies()).orElse(new Cookie[0]))
                .filter(cookie -> name.equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse(defaultValue);
    }

    // 응답에 쿠키를 싣는다 → 응답 헤더 "Set-Cookie: name=value"
    // 값이 비어 있으면(null, "") "그 쿠키를 지워라" 는 뜻으로 처리한다.
    public void setCookie(String name, String value) {
        if (value == null) value = "";

        Cookie cookie = new Cookie(name, value);
        cookie.setPath("/");      // 모든 주소(/api/v1/posts 등)의 요청에 따라가도록. 없으면 쿠키를 만든 주소 아래로만 간다.
        cookie.setHttpOnly(true); // 자바스크립트(document.cookie)로 못 읽게 → XSS 로 열쇠를 훔칠 수 없다

        // 값이 없다 = 삭제. 수명 0초짜리로 덮어쓰면 브라우저가 스스로 지운다.
        // (수명을 안 정하면 세션 쿠키 : 브라우저를 완전히 닫을 때 지워진다)
        if (value.isBlank()) {
            cookie.setMaxAge(0);
        }

        resp.addCookie(cookie);
    }

    // 브라우저의 쿠키를 지운다 → 응답 헤더 "Set-Cookie: name=; Max-Age=0"
    // 쿠키를 만드는 코드(Path, HttpOnly)가 두 군데 있으면 한쪽만 고쳐서 어긋날 수 있다 → setCookie 하나로 모았다.
    public void deleteCookie(String name) {
        setCookie(name, null);
    }
}
