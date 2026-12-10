package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.domain.member.member.repository.MemberRepository;
import com.back.global.exception.ServiceException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MemberService {
    private final AuthTokenService authTokenService;
    private final MemberRepository memberRepository;

    public long count() {
        return memberRepository.count();
    }

    public Member join(String username, String password, String nickname) {
        // 중복 체크는 서비스에서: 컨트롤러든 BaseInitData 든 join 을 부르는 모든 곳에 적용된다.
        findByUsername(username)
                .ifPresent(_ -> {
                    throw new ServiceException("409-1", "이미 존재하는 아이디입니다.");
                });

        Member member = new Member(username, password, nickname);

        return memberRepository.save(member);
    }

    public Optional<Member> findByUsername(String username) {
        return memberRepository.findByUsername(username);
    }

    public Optional<Member> findByApiKey(String apiKey) {
        return memberRepository.findByApiKey(apiKey);
    }

    // 엑세스 토큰 만들기. 실제 일은 AuthTokenService 가 하고, 밖에서는 MemberService 를 통해서만 쓴다.
    public String genAccessToken(Member member) {
        return authTokenService.genAccessToken(member);
    }

    // 엑세스 토큰에서 회원 정보(id, username) 꺼내기. 진짜 토큰이 아니면 null
    public Map<String, Object> payload(String accessToken) {
        return authTokenService.payload(accessToken);
    }

    public Optional<Member> findById(int id) {
        return memberRepository.findById(id);
    }
}
