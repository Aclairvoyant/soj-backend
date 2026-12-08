package com.sjdddd.sojbackend.distributed.service;
import com.sjdddd.sojbackend.mapper.DistributedBalanceConfigMapper;
import jakarta.annotation.Resource;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
@Service
public class DistributedConfigReader {
 @Resource private DistributedBalanceConfigMapper mapper;
 @Resource private org.springframework.cache.CacheManager cacheManager;
 @org.springframework.core.annotation.Order(org.springframework.core.Ordered.HIGHEST_PRECEDENCE)
 @org.springframework.transaction.event.TransactionalEventListener(phase=org.springframework.transaction.event.TransactionPhase.AFTER_COMMIT, fallbackExecution=true)
 public void changed(DistributedConfigChanged event) { var cache=cacheManager.getCache("configCache");if(cache!=null)cache.clear(); }

 @Cacheable(value="configCache",key="'value:'+#key",unless="#result == null")
 public String get(String key) { var config=mapper.getByConfigKey(key);return config==null?null:config.getConfigValue(); }
}
