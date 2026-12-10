package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import org.springframework.stereotype.Service;

import java.util.Map;

// 인증 토큰(엑세스 토큰 = JWT) 을 만들고 검사하는 일을 맡는 서비스
@Service
public class AuthTokenService {
    // 회원 정보(id, username)를 담은 엑세스 토큰을 만든다.
    // 서버는 나중에 이 토큰만 읽고 "누가 보낸 요청인지" 알 수 있다 → 회원 조회(SELECT)가 필요 없다.
    public String genAccessToken(Member member) {
        long id = member.getId();
        String username = member.getUsername();

        // 시크릿 키와 수명(1년)은 일단 여기에 직접 적어 둔다. (73강에서 설정파일로 옮긴다)
        return Ut.jwt.toString(
                "abcdefghijklmnopqrstuvwxyz1234567890abcdefghijklmnopqrstuvwxyz1234567890",
                60 * 60 * 24 * 365,
                Map.of("id", id, "username", username)
        );
    }
}
