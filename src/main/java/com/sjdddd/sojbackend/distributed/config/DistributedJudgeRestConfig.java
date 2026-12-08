package com.sjdddd.sojbackend.distributed.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * 分布式判题 RestClient 配置（Spring Boot 4）
 * 始终注册，确保单节点模式下管理端节点健康探测与 RemoteJudgeClientImpl 正常装配
 */
@Configuration
@Slf4j
public class DistributedJudgeRestConfig {

    private final DistributedJudgeProperties properties;

    public DistributedJudgeRestConfig(DistributedJudgeProperties properties) {
        this.properties = properties;
    }

    /**
     * 配置 RestClient 用于与远程判题节点通信
     */
    @Bean("distributedJudgeHealthClient")
    public RestClient healthClient() {
        var factory=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        return RestClient.builder().requestFactory(factory).build();
    }

    @Bean("distributedJudgeRestClient")
    public RestClient distributedJudgeRestClient() {
        long connectTimeoutMs = properties.getConnectionTimeout() > 0 ? properties.getConnectionTimeout() : 10000L;
        long readTimeoutMs = properties.getTimeout() > 0 ? properties.getTimeout() : 300000L;

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));

        return RestClient.builder()
                .requestFactory(requestFactory)
                .requestInterceptor((request, body, execution) -> {
                    log.debug("Distributed judge request to: {}", request.getURI());
                    return execution.execute(request, body);
                })
                .build();
    }
}
