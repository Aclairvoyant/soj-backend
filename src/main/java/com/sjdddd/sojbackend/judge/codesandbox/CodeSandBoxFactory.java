package com.sjdddd.sojbackend.judge.codesandbox;

import com.sjdddd.sojbackend.judge.codesandbox.Impl.DistributedSandBoxImpl;
import com.sjdddd.sojbackend.judge.codesandbox.Impl.ExampleSandBoxImpl;
import com.sjdddd.sojbackend.judge.codesandbox.Impl.FallbackSandBoxImpl;
import com.sjdddd.sojbackend.judge.codesandbox.Impl.RemoteSandBoxImpl;
import com.sjdddd.sojbackend.judge.codesandbox.Impl.ThirdPartySandBoxImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 代码沙箱工厂模式（优先通过 Spring 容器解析 Bean，避免 @Value / @Resource 注入失效）
 */
@Component
@Slf4j
public class CodeSandBoxFactory {

    private static volatile ApplicationContext applicationContext;

    @Autowired
    public void setApplicationContext(ApplicationContext context) {
        CodeSandBoxFactory.applicationContext = context;
    }

    /**
     * 获取代码沙箱实例
     */
    public static CodeSandBox newInstance(String type) {
        if (type == null) {
            return new ExampleSandBoxImpl();
        }
        switch (type) {
            case "distributed":
                return getBeanOrFallback(FallbackSandBoxImpl.class, CodeSandBoxFactory::resolveRemoteSandBox);
            case "distributed-pure":
                return getBeanOrFallback(DistributedSandBoxImpl.class, CodeSandBoxFactory::resolveRemoteSandBox);
            case "remote":
                return resolveRemoteSandBox();
            case "thirdParty":
                return new ThirdPartySandBoxImpl();
            case "example":
            default:
                return new ExampleSandBoxImpl();
        }
    }

    private static CodeSandBox resolveRemoteSandBox() {
        ApplicationContext ctx = applicationContext;
        if (ctx == null) throw new IllegalStateException("远程沙箱必须由 Spring 容器配置");
        return ctx.getBean(RemoteSandBoxImpl.class);
    }

    private static <T extends CodeSandBox> CodeSandBox getBeanOrFallback(Class<T> beanClass,
                                                                         java.util.function.Supplier<CodeSandBox> fallback) {
        ApplicationContext ctx = applicationContext;
        if (ctx != null) {
            try {
                return ctx.getBean(beanClass);
            } catch (Exception e) {
                log.warn("从 Spring 容器获取 {} Bean 失败，使用降级实例: {}", beanClass.getSimpleName(), e.getMessage());
            }
        }
        return fallback.get();
    }
}
