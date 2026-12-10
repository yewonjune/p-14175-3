package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.standard.util.Ut;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
public class AuthTokenServiceTest {
    @Autowired
    private MemberService memberService;

    @Autowired
    private AuthTokenService authTokenService;

    // 테스트도 설정파일의 값을 그대로 쓴다
    @Value("${custom.accessToken.expirationSeconds}")
    private int expireSeconds;

    @Value("${custom.jwt.secretKey}")
    private String secret;

    @Test
    @DisplayName("authTokenService 서비스가 존재한다.")
    void t1() {
        assertThat(authTokenService).isNotNull();
    }

    @Test
    @DisplayName("jjwt 최신 방식으로 JWT 생성, {name=\"Paul\", age=23}, 그리고 payload 추출")
    void t2() {
        // 토큰 만료기간: 설정파일의 값(20분)
        long expireMillis = 1000L * expireSeconds;

        // 시크릿 키 : 서버만 아는 비밀 글자. 이걸로 서명(도장)을 찍는다. 충분히 길어야 한다.
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        SecretKey secretKey = Keys.hmacShaKeyFor(keyBytes);

        // 발행 시간과 만료 시간 설정
        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + expireMillis);

        // payload = JWT 에 담을 내용
        Map<String, Object> payload = Map.of(
                "name", "Paul",
                "age", 23
        );

        String jwt = Jwts.builder()
                .claims(payload) // 내용
                .issuedAt(issuedAt) // 생성날짜
                .expiration(expiration) // 만료날짜
                .signWith(secretKey) // 키 서명
                .compact();

        assertThat(jwt).isNotBlank();

        // 키가 유효한지 테스트
        // 시크릿 키로 서명을 확인하면서 내용을 꺼낸다. 위조됐거나 만료됐으면 여기서 예외가 터진다.
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(jwt)
                .getPayload();

        Map<String, Object> parsedPayload = new LinkedHashMap<>(claims);

        // 꺼낸 내용에 넣었던 내용이 그대로 들어 있다 (iat, exp 가 더 들어 있어서 "포함" 으로 비교)
        assertThat(parsedPayload)
                .containsAllEntriesOf(payload);
    }

    @Test
    @DisplayName("Ut.jwt.toString 를 통해서 JWT 생성, {name=\"Paul\", age=23}, 그리고 jwt 유효성 체크, 그리고 payload 추출")
    void t3() {
        Map<String, Object> payload = Map.of("name", "Paul", "age", 23);

        // t2 의 긴 코드가 함수 호출 한 번으로 줄었다
        String jwt = Ut.jwt.toString(
                secret,
                expireSeconds,
                payload
        );

        assertThat(jwt).isNotBlank();

        assertThat(
                Ut.jwt.isValid(secret, jwt)
        )
                .isTrue();

        // 한 글자라도 바뀌면(위조) 가짜로 판정된다
        assertThat(
                Ut.jwt.isValid(secret, jwt + "x")
        )
                .isFalse();

        // 꺼낸 내용에 넣었던 내용이 그대로 들어 있다
        Map<String, Object> parsedPayload = Ut.jwt.payload(secret, jwt);

        assertThat(parsedPayload).containsAllEntriesOf(payload);
    }

    @Test
    @DisplayName("authTokenService.genAccessToken(member); authTokenService.payload(accessToken);")
    void t4() {
        Member memberUser1 = memberService.findByUsername("user1").get();

        String accessToken = authTokenService.genAccessToken(memberUser1);

        assertThat(accessToken).isNotBlank();

        System.out.println("accessToken = " + accessToken);

        // 토큰에서 꺼낸 회원 정보가 user1 의 것과 같다 → DB 를 안 보고도 누구인지 알 수 있다
        Map<String, Object> parsedPayload = authTokenService.payload(accessToken);

        assertThat(parsedPayload)
                .containsAllEntriesOf(
                        Map.of(
                                "id", memberUser1.getId(),
                                "username", memberUser1.getUsername()
                        )
                );
    }
}
