package com.back.domain.member.member.controller;

import com.back.domain.member.member.dto.MemberDto;
import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.service.MemberService;
import com.back.global.exception.ServiceException;
import com.back.global.rq.Rq;
import com.back.global.rsData.RsData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
@Tag(name = "ApiV1MemberController", description = "API 회원 컨트롤러")
@SecurityRequirement(name = "bearerAuth") // 문서의 Authorize 에 넣은 열쇠를 이 컨트롤러의 요청에 붙인다
public class ApiV1MemberController {
    private final MemberService memberService;
    private final Rq rq;

    public record MemberJoinReqBody(
            @NotBlank @Size(min = 2, max = 30) String username,
            @NotBlank @Size(min = 2, max = 30) String password,
            @NotBlank @Size(min = 2, max = 30) String nickname
    ) {
    }

    @PostMapping
    @Transactional
    @Operation(summary = "회원가입")
    public RsData<MemberDto> join(@RequestBody @Valid MemberJoinReqBody reqBody) {
        Member member = memberService.join(reqBody.username(), reqBody.password(), reqBody.nickname());

        return new RsData<>(
                "201-1",
                "%s님 환영합니다. 회원가입이 완료되었습니다.".formatted(member.getName()),
                new MemberDto(member)
        );
    }


    public record MemberLoginReqBody(
            @NotBlank @Size(min = 2, max = 30) String username,
            @NotBlank @Size(min = 2, max = 30) String password
    ) {
    }

    // 로그인 결과 = 회원 정보(item) + 신분증(apiKey) + 임시 출입증(accessToken)
    public record MemberLoginResBody(
            MemberDto item,
            String apiKey,
            String accessToken
    ) {
    }

    @PostMapping("/login")
    @Transactional(readOnly = true)
    @Operation(summary = "로그인")
    public RsData<MemberLoginResBody> login(
            @RequestBody @Valid MemberLoginReqBody reqBody
    ) {
        Member member = memberService.findByUsername(reqBody.username())
                .orElseThrow(() -> new ServiceException("401-1", "존재하지 않는 아이디입니다."));

        if (!member.getPassword().equals(reqBody.password()))
            throw new ServiceException("401-2", "비밀번호가 일치하지 않습니다.");

        // 회원 정보(id, username)가 담긴 엑세스 토큰(JWT)을 만든다
        String accessToken = memberService.genAccessToken(member);

        // 응답 헤더에 "Set-Cookie: apiKey=..." 가 붙는다 → 브라우저가 쿠키로 저장
        rq.setCookie("apiKey", member.getApiKey());
        rq.setCookie("accessToken", accessToken);

        // 사람은 username/password 만 기억하고, 앱은 여기서 받은 apiKey 를 저장해서 이후 요청에 쓴다.
        return new RsData<>(
                "200-1",
                "%s님 환영합니다.".formatted(member.getName()),
                new MemberLoginResBody(new MemberDto(member), member.getApiKey(), accessToken)
        );
    }

    // HttpOnly 쿠키는 자바스크립트가 못 지운다 → 로그아웃(쿠키 삭제)은 서버만 해줄 수 있다.
    @DeleteMapping("/logout")
    @Operation(summary = "로그아웃")
    public RsData<Void> logout() {
        rq.deleteCookie("apiKey");
        rq.deleteCookie("accessToken");

        return new RsData<>(
                "200-1",
                "로그아웃 되었습니다."
        );
    }

    // 열쇠(apiKey)만 있으면 "내가 누구인지" 알 수 있다 → 앱이 화면에 내 이름을 띄울 때 쓴다.
    @GetMapping("/me")
    @Transactional(readOnly = true)
    @Operation(summary = "내 정보")
    public RsData<MemberDto> me() {
        Member actor = rq.getActor();

        return new RsData<>(
                "200-1",
                "%s님의 정보입니다.".formatted(actor.getName()),
                new MemberDto(actor)
        );
    }
}
