package com.back.domain.member.member.service;

import com.back.domain.member.member.entity.Member;
import com.back.global.exception.ServiceException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
public class MemberServiceTest {
    @Autowired
    private MemberService memberService;

    @Test
    @DisplayName("회원가입 하면 apiKey 가 발급된다")
    void t1() {
        Member member = memberService.join("usernew", "1234", "유저new");

        assertThat(member.getApiKey()).isNotBlank();
        assertThat(member.getApiKey()).hasSizeBetween(30, 50);
    }

    @Test
    @DisplayName("샘플 회원들의 apiKey 는 모두 다르다")
    void t2() {
        List<String> usernames = List.of("system", "admin", "user1", "user2", "user3");

        Set<String> apiKeys = usernames.stream()
                .map(username -> memberService.findByUsername(username).get().getApiKey())
                .collect(Collectors.toSet());

        assertThat(apiKeys).hasSize(usernames.size());
    }

    @Test
    @DisplayName("이미 존재하는 username 으로 join 하면 409-1 ServiceException")
    void t3() {
        assertThatThrownBy(() -> memberService.join("user1", "1234", "유저1짝퉁"))
                .isInstanceOf(ServiceException.class)
                .extracting("resultCode")
                .isEqualTo("409-1");
    }
}
