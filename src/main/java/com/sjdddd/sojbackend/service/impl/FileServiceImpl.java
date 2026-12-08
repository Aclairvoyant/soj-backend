package com.sjdddd.sojbackend.service.impl;

import com.aliyun.oss.OSS;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.config.OssConfig;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.service.FileService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@Slf4j
public class FileServiceImpl implements FileService {

    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "webp", "gif", "pdf", "md", "txt"
    );
    private static final DateTimeFormatter DATE_PATH_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    @Resource
    private OssConfig ossConfig;

    @Autowired(required = false)
    private OSS ossClient;

    @Override
    public String fileUpload(MultipartFile file) {
        if (ossClient == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "对象存储（阿里云 OSS）未配置，请先在环境变量中配置 ALIYUN_OSS_* 参数");
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "上传文件不能为空");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件大小不能超过 10MB");
        }

        String originalFilename = file.getOriginalFilename();
        String extension = extractSafeExtension(originalFilename);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "不支持的文件类型: " + extension);
        }

        // 仅使用日期目录 + 随机 UUID + 校验后的扩展名，彻底杜绝路径遍历与文件名注入
        String dateDir = LocalDate.now().format(DATE_PATH_FORMATTER);
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String objectKey = dateDir + "/" + uuid + "." + extension;

        String bucketName = ossConfig.getBucketName();
        String url = ossConfig.objectUrl(objectKey);
        try (InputStream inputStream = file.getInputStream()) {
            ossClient.putObject(bucketName, objectKey, inputStream);
            return url;
        } catch (IOException e) {
            log.error("文件上传失败: objectKey={}", objectKey, e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "文件上传失败");
        }
    }

    @Override
    public String getTmpAccess(String key) {
        if (StringUtils.isBlank(key)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件 key 不能为空");
        }
        if (key.contains("..") || key.startsWith("/") || key.contains("\\")) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "非法的文件路径");
        }
        if (key.startsWith("http://") || key.startsWith("https://")) {
            if (ossClient == null) return key;
            String base = ossConfig.objectUrl("");
            if (!key.startsWith(base)) return key; // 已有的外部公开链接
            key = key.substring(base.length());
        }
        if (ossClient == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "对象存储（阿里云 OSS）未配置");
        }
        String bucketName = ossConfig.getBucketName();
        return ossClient.generatePresignedUrl(bucketName, key, new Date(System.currentTimeMillis() + 60 * 1000)).toString();
    }

    private String extractSafeExtension(String originalFilename) {
        if (StringUtils.isBlank(originalFilename)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件名不能为空");
        }
        String sanitized = originalFilename.replace('\\', '/');
        int lastSlash = sanitized.lastIndexOf('/');
        String baseName = lastSlash >= 0 ? sanitized.substring(lastSlash + 1) : sanitized;
        int dotIndex = baseName.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex == baseName.length() - 1) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "文件缺少合法扩展名");
        }
        return baseName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }
}
