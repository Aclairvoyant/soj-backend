package com.sjdddd.sojbackend.manager;

import com.qcloud.cos.COSClient;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.model.PutObjectResult;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.config.CosClientConfig;
import com.sjdddd.sojbackend.exception.BusinessException;
import java.io.File;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Cos 对象存储操作
 */
@Component
public class CosManager {

    @Resource
    private CosClientConfig cosClientConfig;

    @Autowired(required = false)
    private COSClient cosClient;

    /**
     * 上传对象
     *
     * @param key 唯一键
     * @param localFilePath 本地文件路径
     * @return
     */
    public PutObjectResult putObject(String key, String localFilePath) {
        if (cosClient == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "对象存储（腾讯云 COS）未配置");
        }
        PutObjectRequest putObjectRequest = new PutObjectRequest(cosClientConfig.getBucket(), key,
                new File(localFilePath));
        return cosClient.putObject(putObjectRequest);
    }

    /**
     * 上传对象
     *
     * @param key 唯一键
     * @param file 文件
     * @return
     */
    public PutObjectResult putObject(String key, File file) {
        if (cosClient == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "对象存储（腾讯云 COS）未配置");
        }
        PutObjectRequest putObjectRequest = new PutObjectRequest(cosClientConfig.getBucket(), key,
                file);
        return cosClient.putObject(putObjectRequest);
    }
}
