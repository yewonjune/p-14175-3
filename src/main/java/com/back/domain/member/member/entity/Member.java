package com.back.domain.member.member.entity;

import com.back.global.jpa.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor
public class Member extends BaseEntity {
    @Column(unique = true)
    private String username;
    private String password;
    private String nickname;
    // username/password 대신 쓸 신분증. 추측하기 어려운 랜덤 값(UUID, 36자)
    @Column(unique = true)
    private String apiKey;

    public Member(String username, String password, String nickname) {
        this.username = username;
        this.password = password;
        this.nickname = nickname;
        this.apiKey = UUID.randomUUID().toString();
    }

    // 화면/응답에서 "작성자 이름"으로 쓸 값. 지금은 nickname 을 그대로 쓴다.
    public String getName() {
        return nickname;
    }

    // apiKey 를 원하는 값으로 바꾼다. (샘플 회원의 apiKey 를 외우기 쉽게 만들 때 사용)
    public void modifyApiKey(String apiKey) {
        this.apiKey = apiKey;
    }
}
