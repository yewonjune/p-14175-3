package com.back.global.app;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

// "지금 어떤 모드로 실행 중인지" 를 어디서든 AppConfig.isDev() 처럼 물어볼 수 있게 해준다.
@Configuration
public class AppConfig {
    // static 필드는 롬복(@RequiredArgsConstructor)으로 주입받을 수 없어서 직접 넣어준다.
    private static Environment environment;

    // 세터 주입 : 스프링이 AppConfig 를 만들면서 이 메서드를 불러 environment 를 넣어준다.
    // (메서드 자체에는 static 을 붙이면 안 된다. 스프링은 static 메서드에는 주입해주지 않는다.)
    @Autowired
    public void setEnvironment(Environment environment) {
        AppConfig.environment = environment;
    }

    // 개발 모드
    public static boolean isDev() {
        return environment.matchesProfiles("dev");
    }

    // 테스트 모드
    public static boolean isTest() {
        return environment.matchesProfiles("test");
    }

    // 운영 모드 (실제 서비스)
    public static boolean isProd() {
        return environment.matchesProfiles("prod");
    }

    public static boolean isNotProd() {
        return !isProd();
    }
}
