package com.sjdddd.sojbackend.config;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 阿里云文件系统配置（未配置 AK/SK 时自动跳过初始化，不影响核心服务启动）
 */
@Configuration
@ConfigurationProperties(prefix = "aliyun.oss")
@Data
@Slf4j
public class OssConfig {
    private String endpoint;
    private String accessKey;
    private String keySecret;
    private String bucketName;
    private String publicBaseUrl;

    public String objectUrl(String key) {
        if (StringUtils.isNotBlank(publicBaseUrl)) {
            return publicBaseUrl.replaceFirst("/+$", "") + "/" + key;
        }
        java.net.URI uri = java.net.URI.create(endpoint.contains("://") ? endpoint : "https://" + endpoint);
        String host = uri.getHost();
        if (host == null || bucketName == null ||
                !("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))) {
            throw new IllegalStateException("OSS bucket 或 endpoint 无效");
        }
        host = host.replace("-internal.aliyuncs.com", ".aliyuncs.com");
        return uri.getScheme() + "://" + bucketName + "." + host
                + (uri.getPort() < 0 ? "" : ":" + uri.getPort()) + "/" + key;
    }

    @Bean
    @ConditionalOnExpression("!'${aliyun.oss.access-key:}'.isEmpty() && !'${aliyun.oss.key-secret:}'.isEmpty()")
    public OSS ossClient() {
        if (StringUtils.isAnyBlank(endpoint, accessKey, keySecret)) {
            log.warn("阿里云 OSS 配置不完整，跳过创建 OSSClient");
            return null;
        }
        return new OSSClientBuilder().build(endpoint, accessKey, keySecret);
    }
}
