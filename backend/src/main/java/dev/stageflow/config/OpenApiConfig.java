package dev.stageflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI stageFlowOpenApi() {
        return new OpenAPI().info(new Info()
                .title("StageFlow API")
                .version("v1")
                .description("Internship offers & application tracking platform. Authentication uses HttpOnly cookies "
                        + "(sf_at / sf_rt) and a double-submit CSRF token (XSRF-TOKEN cookie -> X-XSRF-TOKEN header).")
                .license(new License().name("MIT")));
    }
}
