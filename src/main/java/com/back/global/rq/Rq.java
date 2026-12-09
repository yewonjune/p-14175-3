package com.back.global.rq;

import com.back.domain.member.member.entity.Member;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

// Rq = Request 의 줄임말. 여러 컨트롤러에서 똑같이 반복되는 "요청 관련 일"을 모아둘 도우미
// @RequestScope : 요청 1개가 들어올 때마다 새 Rq 가 만들어지고, 응답이 나가면 버려진다.
@Component
@RequestScope
public class Rq {
    // 지금 요청을 보낸 회원(actor)을 돌려줄 메서드. 내용은 33강에서 채운다.
    public Member getActor() {
        return null;
    }
}
