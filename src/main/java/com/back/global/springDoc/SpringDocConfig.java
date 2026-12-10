package com.back.global.springDoc;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "API 서버",
                version = "beta",
                description = "API 서버 문서입니다."
        )
)
// 문서 화면 오른쪽 위에 Authorize(자물쇠) 버튼이 생긴다.
// 거기에 열쇠를 넣어두면, 문서에서 보내는 요청에 "Authorization: Bearer 열쇠" 헤더가 붙는다.
@SecurityScheme(
        name = "bearerAuth",        // 이 설정의 이름. 컨트롤러의 @SecurityRequirement 가 이 이름으로 가리킨다
        type = SecuritySchemeType.HTTP,
        bearerFormat = "JWT",
        scheme = "bearer"           // "Bearer " 를 앞에 자동으로 붙여 준다
)
public class SpringDocConfig {
    @Bean
    public GroupedOpenApi groupApiV1() {
        return GroupedOpenApi.builder()
                .group("apiV1")
                .pathsToMatch("/api/v1/**")
                .build();
    }

    @Bean
    public GroupedOpenApi groupController() {
        return GroupedOpenApi.builder()
                .group("home")
                .pathsToExclude("/api/**")
                .build();
    }
}