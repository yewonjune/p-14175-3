package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

// Rq = Request 의 줄임말. 여러 컨트롤러에서 똑같이 반복되는 "요청 관련 일"을 모아둔 도우미
// @RequestScope : 요청 1개가 들어올 때마다 새 Rq 가 만들어지고, 응답이 나가면 버려진다.
@Component
@RequestScope
@RequiredArgsConstructor
public class Rq {
    private final MemberService memberService;
    private final HttpServletRequest req; // 지금 들어온 요청 (헤더를 여기서 꺼낸다)

    // 지금 요청을 보낸 회원(actor). 컨트롤러 5곳에 복사돼 있던 열쇠 확인 코드를 여기로 모았다.
    public Member getActor() {
        String headerAuthorization = req.getHeader("Authorization");

        if (headerAuthorization == null || headerAuthorization.isBlank())
            throw new ServiceException("401-1", "Authorization 헤더가 존재하지 않습니다.");

        if (!headerAuthorization.startsWith("Bearer "))
            throw new ServiceException("401-2", "Authorization 헤더가 Bearer 형식이 아닙니다.");

        String apiKey = headerAuthorization.substring("Bearer ".length()).trim();

        return memberService
                .findByApiKey(apiKey)
                .orElseThrow(() -> new ServiceException("401-3", "API 키가 유효하지 않습니다."));
    }
}
