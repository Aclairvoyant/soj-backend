package com.sjdddd.sojbackend.utils;

import cn.hutool.extra.mail.MailUtil;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.RedisTokenBucket;
import com.sjdddd.sojbackend.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.List;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * @author YukeSeko
 * @Since 2023/9/18 15:33
 */
@Component
@Slf4j
public class MailUtils {

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedisTokenBucket redisTokenBucket;

    @Autowired
    private ThreadPoolExecutor executor;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final DefaultRedisScript<Long> CONSUME = new DefaultRedisScript<>(
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) else return 0 end", Long.class);

    private static String key(String email, String purpose) {
        if (!List.of("login", "register", "reset").contains(purpose)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的验证码用途");
        }
        return "auth:mail:code:" + purpose + ":" + email;
    }

    public void sendAuthCodeEmail(String email, String purpose) {
        String key = key(email, purpose);
        if (!redisTokenBucket.tryAcquire(email)) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "验证码发送太快");
        }
        String code = String.format(java.util.Locale.ROOT, "%06d", RANDOM.nextInt(1000000));
        redisTemplate.opsForValue().set(key, code, 5, TimeUnit.MINUTES);
        String label = switch (purpose) { case "register" -> "注册"; case "reset" -> "重置密码"; default -> "登录"; };
        executor.execute(() -> MailUtil.send(email, "在线判题OJ系统", label + "验证码：" + code + "（5分钟有效）", false));
    }

    public void consume(String email, String purpose, String code) {
        if (code == null || !code.matches("[0-9]{6}") ||
                !Long.valueOf(1).equals(redisTemplate.execute(CONSUME, List.of(key(email, purpose)), code))) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "验证码错误或已过期");
        }
    }
}
