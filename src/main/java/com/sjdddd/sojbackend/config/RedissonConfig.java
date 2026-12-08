package com.sjdddd.sojbackend.config;

import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redisson 配置（绑定 spring.data.redis.*）
 */
@Data
@ConfigurationProperties(prefix = "spring.data.redis")
@Configuration
public class RedissonConfig {

    private Integer database = 0;
    private String host = "localhost";
    private Integer port = 6379;
    private String password;
    private String username;
    private java.time.Duration timeout = java.time.Duration.ofSeconds(10);
    private Ssl ssl = new Ssl();
    @Data public static class Ssl { private boolean enabled; }

    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient() {
        Config config = new Config();
        SingleServerConfig singleServerConfig = config.useSingleServer()
                .setDatabase(database != null ? database : 0)
                .setAddress((ssl.isEnabled() ? "rediss://" : "redis://") + host + ":" + (port != null ? port : 6379))
                .setTimeout(Math.toIntExact(timeout.toMillis()));
        if (StringUtils.isNotBlank(username)) singleServerConfig.setUsername(username);
        if (StringUtils.isNotBlank(password)) {
            singleServerConfig.setPassword(password);
        }
        return Redisson.create(config);
    }
}
