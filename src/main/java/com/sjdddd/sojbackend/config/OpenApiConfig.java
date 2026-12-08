package com.sjdddd.sojbackend.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * SpringDoc OpenAPI 3 接口文档配置
 */
@Configuration
@Profile({"dev", "test"})
public class OpenApiConfig {

    @Bean
    public OpenAPI sojOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("SOJ 在线判题系统接口文档")
                        .description("SOJ Backend OpenAPI 3 接口文档")
                        .version("2.0.0"));
    }
}
