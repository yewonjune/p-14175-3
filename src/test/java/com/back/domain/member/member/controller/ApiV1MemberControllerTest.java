package com.back.domain.member.member.controller;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import jakarta.servlet.http.Cookie;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public class ApiV1MemberControllerTest {
    @Autowired
    private MockMvc mvc;
    @Autowired
    private MemberService memberService;

    private ResultActions join(String username, String password, String nickname) throws Exception {
        return mvc
                .perform(
                        post("/api/v1/members")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "%s",
                                            "password": "%s",
                                            "nickname": "%s"
                                        }
                                        """.formatted(username, password, nickname))
                )
                .andDo(print());
    }

    @Test
    @DisplayName("회원가입")
    void t1() throws Exception {
        ResultActions resultActions = join("usernew", "1234", "무명");

        Member member = memberService.findByUsername("usernew").get();

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("join"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.resultCode").value("201-1"))
                .andExpect(jsonPath("$.msg").value("%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName())))
                .andExpect(jsonPath("$.data.id").value(member.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.name").value("무명"));
    }

    @Test
    @DisplayName("회원가입 응답에는 username, password, apiKey 가 없다 (최소공개원칙)")
    void t2() throws Exception {
        join("usernew", "1234", "무명")
                .andExpect(jsonPath("$.data.username").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.apiKey").doesNotExist());
    }

    @Test
    @DisplayName("회원가입, 이미 존재하는 username")
    void t3() throws Exception {
        join("user1", "1234", "유저1짝퉁")
                .andExpect(handler().methodName("join"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.resultCode").value("409-1"))
                .andExpect(jsonPath("$.msg").value("이미 존재하는 아이디입니다."));
    }

    @Test
    @DisplayName("회원가입, without username")
    void t4() throws Exception {
        join("", "1234", "무명")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.resultCode").value("400-1"));
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc
                .perform(
                        post("/api/v1/members/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "username": "%s",
                                            "password": "%s"
                                        }
                                        """.formatted(username, password))
                )
                .andDo(print());
    }

    @Test
    @DisplayName("로그인")
    void t5() throws Exception {
        ResultActions resultActions = login("user1", "1234");

        Member member = memberService.findByUsername("user1").get();

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("login"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%s님 환영합니다.".formatted(member.getName())))
                .andExpect(jsonPath("$.data.item.id").value(member.getId()))
                .andExpect(jsonPath("$.data.item.createDate").value(Matchers.startsWith(member.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.item.modifyDate").value(Matchers.startsWith(member.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.item.name").value(member.getName()))
                .andExpect(jsonPath("$.data.apiKey").value(member.getApiKey()))
                // 로그인 성공하면 엑세스 토큰(JWT)도 준다. 만들 때마다 값이 달라서 "비어 있지 않다" 만 확인
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                // 로그인 성공하면 서버가 apiKey 쿠키도 만들어 준다 (응답 헤더 Set-Cookie)
                .andExpect(
                        result -> {
                            Cookie apiKeyCookie = result.getResponse().getCookie("apiKey");
                            assertThat(apiKeyCookie).isNotNull();
                            assertThat(apiKeyCookie.getValue()).isEqualTo(member.getApiKey());
                            assertThat(apiKeyCookie.getPath()).isEqualTo("/"); // 모든 주소의 요청에 따라간다
                            assertThat(apiKeyCookie.isHttpOnly()).isTrue();     // 자바스크립트로 못 읽는다 (XSS 방어)

                            // 엑세스 토큰도 쿠키로 만들어 준다
                            Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                            assertThat(accessTokenCookie).isNotNull();
                            assertThat(accessTokenCookie.getValue()).isNotBlank();
                            assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                            assertThat(accessTokenCookie.isHttpOnly()).isTrue();
                        }
                );
    }

    @Test
    @DisplayName("로그인, 존재하지 않는 username")
    void t6() throws Exception {
        login("no-such-user", "1234")
                .andExpect(handler().methodName("login"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("존재하지 않는 아이디입니다."));
    }

    @Test
    @DisplayName("로그인, 틀린 password")
    void t7() throws Exception {
        login("user1", "wrong")
                .andExpect(handler().methodName("login"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-2"))
                .andExpect(jsonPath("$.msg").value("비밀번호가 일치하지 않습니다."));
    }

    @Test
    @DisplayName("내 정보")
    void t8() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String actorApiKey = actor.getApiKey();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + actorApiKey)
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%s님의 정보입니다.".formatted(actor.getName())))
                .andExpect(jsonPath("$.data.id").value(actor.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(actor.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(actor.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.name").value(actor.getName()))
                // 최소공개원칙: 내 정보라도 password, apiKey 는 응답에 없다
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.apiKey").doesNotExist());
    }

    @Test
    @DisplayName("내 정보, without Authorization header → 401-1")
    void t9() throws Exception {
        mvc
                .perform(
                        get("/api/v1/members/me")
                )
                .andDo(print())
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-1"))
                .andExpect(jsonPath("$.msg").value("로그인 후 이용해주세요."));
    }

    @Test
    @DisplayName("내 정보, with apiKey Cookie (Authorization 헤더 없이 쿠키만)")
    void t10() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        ResultActions resultActions = mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("apiKey", actor.getApiKey())) // 브라우저가 자동으로 붙여 주는 그 쿠키
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("%s님의 정보입니다.".formatted(actor.getName())))
                .andExpect(jsonPath("$.data.id").value(actor.getId()))
                .andExpect(jsonPath("$.data.createDate").value(Matchers.startsWith(actor.getCreateDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.modifyDate").value(Matchers.startsWith(actor.getModifyDate().toString().substring(0, 20))))
                .andExpect(jsonPath("$.data.name").value(actor.getName()));
    }

    @Test
    @DisplayName("내 정보, with wrong apiKey Cookie → 401-3")
    void t11() throws Exception {
        mvc
                .perform(
                        get("/api/v1/members/me")
                                .cookie(new Cookie("apiKey", "wrong-api-key"))
                )
                .andDo(print())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.resultCode").value("401-3"))
                .andExpect(jsonPath("$.msg").value("API 키가 유효하지 않습니다."));
    }

    @Test
    @DisplayName("로그아웃 → apiKey 쿠키 삭제 (값 비우고 Max-Age=0)")
    void t12() throws Exception {
        ResultActions resultActions = mvc
                .perform(
                        delete("/api/v1/members/logout")
                )
                .andDo(print());

        resultActions
                .andExpect(handler().handlerType(ApiV1MemberController.class))
                .andExpect(handler().methodName("logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resultCode").value("200-1"))
                .andExpect(jsonPath("$.msg").value("로그아웃 되었습니다."))
                .andExpect(result -> {
                    // 응답 헤더 "Set-Cookie: apiKey=; Max-Age=0; Path=/; HttpOnly" → 브라우저가 쿠키를 지운다
                    Cookie apiKeyCookie = result.getResponse().getCookie("apiKey");
                    assertThat(apiKeyCookie).isNotNull();
                    assertThat(apiKeyCookie.getValue()).isEmpty();
                    assertThat(apiKeyCookie.getMaxAge()).isEqualTo(0);
                    assertThat(apiKeyCookie.getPath()).isEqualTo("/");
                    assertThat(apiKeyCookie.isHttpOnly()).isTrue();

                    // 로그아웃하면 엑세스 토큰 쿠키도 같이 지운다
                    Cookie accessTokenCookie = result.getResponse().getCookie("accessToken");
                    assertThat(accessTokenCookie).isNotNull();
                    assertThat(accessTokenCookie.getValue()).isEmpty();
                    assertThat(accessTokenCookie.getMaxAge()).isEqualTo(0);
                    assertThat(accessTokenCookie.getPath()).isEqualTo("/");
                    assertThat(accessTokenCookie.isHttpOnly()).isTrue();
                });
    }

    @Test
    @DisplayName("내 정보, 올바른 accessToken 이 있으면 apiKey 가 틀려도 통과 (accessToken 우선)")
    void t13() throws Exception {
        Member actor = memberService.findByUsername("user1").get();
        String actorAccessToken = memberService.genAccessToken(actor);

        mvc
                .perform(
                        get("/api/v1/members/me")
                                // 형식: Bearer apiKey accessToken
                                .header("Authorization", "Bearer wrong-api-key " + actorAccessToken)
                )
                .andDo(print())
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.msg").value("%s님의 정보입니다.".formatted(actor.getName())))
                .andExpect(jsonPath("$.data.id").value(actor.getId()));
    }

    @Test
    @DisplayName("내 정보, accessToken 이 가짜여도 apiKey 가 올바르면 통과 (apiKey 로 대신 확인)")
    void t14() throws Exception {
        Member actor = memberService.findByUsername("user1").get();

        mvc
                .perform(
                        get("/api/v1/members/me")
                                .header("Authorization", "Bearer " + actor.getApiKey() + " wrong-access-token")
                )
                .andDo(print())
                .andExpect(handler().methodName("me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.msg").value("%s님의 정보입니다.".formatted(actor.getName())))
                .andExpect(jsonPath("$.data.id").value(actor.getId()));
    }
}
