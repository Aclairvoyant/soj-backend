package com.sjdddd.sojbackend.config;

import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.naming.NamingService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

/**
 * Nacos 配置类（仅在启用服务发现时装配）
 */
@Configuration
@ConditionalOnProperty(name = "spring.cloud.nacos.discovery.enabled", havingValue = "true")
public class NacosConfig {

    @Value("${spring.cloud.nacos.discovery.server-addr:127.0.0.1:8848}")
    private String serverAddr;

    @Value("${spring.cloud.nacos.discovery.namespace:}")
    private String namespace;

    @Value("${spring.cloud.nacos.discovery.username:}") private String username;
    @Value("${spring.cloud.nacos.discovery.password:}") private String password;
    @Bean(destroyMethod="shutDown")
    public NamingService namingService() throws Exception {
        Properties properties = new Properties();
        properties.setProperty("serverAddr", serverAddr);
        if(!namespace.isBlank() && !"public".equals(namespace))properties.setProperty("namespace",namespace);
        if(!username.isBlank()){properties.setProperty("username",username);properties.setProperty("password",password);}
        return NacosFactory.createNamingService(properties);
    }
}
