package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import org.springframework.stereotype.Service;

import java.util.Map;

// 인증 토큰(엑세스 토큰 = JWT) 을 만들고 검사하는 일을 맡는 서비스
@Service
public class AuthTokenService {
    // 만들 때와 꺼낼 때 같은 값을 써야 해서 필드로 올렸다. (73강에서 설정파일로 옮긴다)
    private final int expireSeconds = 60 * 60 * 24 * 365;
    private final String secret = "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890";

    // 회원 정보(id, username)를 담은 엑세스 토큰을 만든다.
    // 서버는 나중에 이 토큰만 읽고 "누가 보낸 요청인지" 알 수 있다 → 회원 조회(SELECT)가 필요 없다.
    public String genAccessToken(Member member) {
        long id = member.getId();
        String username = member.getUsername();

        return Ut.jwt.toString(
                secret,
                expireSeconds,
                Map.of("id", id, "username", username)
        );
    }

    // 엑세스 토큰에서 회원 정보(id, username)만 꺼낸다. 진짜 토큰이 아니면 null
    public Map<String, Object> payload(String accessToken) {
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, accessToken);

        if (parsedPayload == null) return null;

        // 토큰에는 iat, exp 같은 것도 들어 있다 → 우리가 쓸 것만 골라서 돌려준다
        int id = (int) parsedPayload.get("id");
        String username = (String) parsedPayload.get("username");

        return Map.of("id", id, "username", username);
    }
}
