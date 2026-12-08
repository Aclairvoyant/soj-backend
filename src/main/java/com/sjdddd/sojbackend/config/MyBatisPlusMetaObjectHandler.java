package com.sjdddd.sojbackend.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * MyBatis Plus字段自动填充处理器
 */
@Component
@Slf4j
public class MyBatisPlusMetaObjectHandler implements MetaObjectHandler {

    @Override
    public void insertFill(MetaObject metaObject) {
        log.debug("开始执行插入字段自动填充...");
        
        // 自动填充创建时间（如果字段存在且为空）
        this.fillStrategy(metaObject, "createTime", new Date());
        
        // 自动填充更新时间（如果字段存在且为空）
        this.fillStrategy(metaObject, "updateTime", new Date());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        log.debug("开始执行更新字段自动填充...");
        
        // 自动填充更新时间（如果字段存在）
        this.setFieldValByName("updateTime", new Date(), metaObject);
    }
}