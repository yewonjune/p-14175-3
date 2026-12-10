package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

// 인증 토큰(엑세스 토큰 = JWT) 을 만들고 검사하는 일을 맡는 서비스
// 메서드에 public 이 없다 → 같은 패키지(MemberService)에서만 부를 수 있다.
// 다른 곳은 AuthTokenService 를 몰라도 되고, 이미 잘 아는 MemberService 만 쓰면 된다.
@Service
public class AuthTokenService {
    // 설정파일(application.yaml)의 custom.accessToken.expirationSeconds 값을 넣어 준다. 엑세스 토큰 수명(초)
    @Value("${custom.accessToken.expirationSeconds}")
    private int expireSeconds;

    // 설정파일의 custom.jwt.secretKey 값을 넣어 준다. 서명에 쓰는 시크릿 키
    @Value("${custom.jwt.secretKey}")
    private String secret;

    // 회원 정보(id, username)를 담은 엑세스 토큰을 만든다.
    // 서버는 나중에 이 토큰만 읽고 "누가 보낸 요청인지" 알 수 있다 → 회원 조회(SELECT)가 필요 없다.
    String genAccessToken(Member member) {
        long id = member.getId();
        String username = member.getUsername();

        return Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("id", id, "username", username)
        );
    }

    // 엑세스 토큰에서 회원 정보(id, username)만 꺼낸다. 진짜 토큰이 아니면 null
    Map<String, Object> payload(String accessToken) {
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

        if (parsedPayload == null) return null;

        // 토큰에는 iat, exp 같은 것도 들어 있다 → 우리가 쓸 것만 골라서 돌려준다
        int id = (int) parsedPayload.get("id");
        String username = (String) parsedPayload.get("username");

        return Map.of("id", id, "username", username);
    }
}
