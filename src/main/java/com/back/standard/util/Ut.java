package com.back.standard.util;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ClaimsBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.security.Key;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

// Ut = Util 의 줄임말. 어디서든 쓸 수 있는 도우미 함수 모음
public class Ut {
    // JWT 관련 도우미. Ut.jwt.toString(...) 처럼 쓴다.
    // jjwt 라이브러리를 직접 다루는 코드는 여기에만 둔다 → 다른 곳은 jjwt 를 몰라도 된다.
    public static class jwt {
        // 시크릿 키(secret), 수명(초), 담을 내용(body) 을 주면 JWT 문자열을 만들어 준다.
        public static String toString(String secret, int expireSeconds, Map<String, Object> body) {
            // 담을 내용(body) 을 JWT 의 내용물(claims) 로 옮겨 담는다
            ClaimsBuilder claimsBuilder = Jwts.claims();

            for (Map.Entry<String, Object> entry : body.entrySet()) {
                claimsBuilder.add(entry.getKey(), entry.getValue());
            }

            Claims claims = claimsBuilder.build();

            Date issuedAt = new Date(); // 만든 시각
            Date expiration = new Date(issuedAt.getTime() + 1000L * expireSeconds); // 만료 시각

            Key secretKey = Keys.hmacShaKeyFor(secret.getBytes());

            String jwt = Jwts.builder()
                    .claims(claims)
                    .issuedAt(issuedAt)
                    .expiration(expiration)
                    .signWith(secretKey) // 시크릿 키로 서명(도장)
                    .compact();

            return jwt;
        }

        // JWT 가 진짜인지(이 시크릿 키로 서명됐고, 만료되지 않았는지) 확인한다.
        public static boolean isValid(String secret, String jwtStr) {
            SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes());

            try {
                // 위조됐거나, 만료됐거나, 형식이 틀리면 여기서 예외가 터진다
                Jwts.parser()
                        .verifyWith(secretKey)
                        .build()
                        .parseSignedClaims(jwtStr);
            } catch (Exception e) {
                return false;
            }

            return true;
        }

        // JWT 에 담긴 내용(payload)을 꺼낸다. 진짜가 아니면(위조, 만료, 형식 오류) null
        public static Map<String, Object> payload(String secret, String jwtStr) {
            SecretKey secretKey = Keys.hmacShaKeyFor(secret.getBytes());

            try {
                // 꺼낸 내용을 흔한 Map 으로 바꿔서 돌려준다 → 받는 쪽은 jjwt 의 Claims 를 몰라도 된다
                return new LinkedHashMap<>(
                        Jwts.parser()
                                .verifyWith(secretKey)
                                .build()
                                .parseSignedClaims(jwtStr)
                                .getPayload()
                );
            } catch (Exception e) {
                return null;
            }
        }
    }
}
