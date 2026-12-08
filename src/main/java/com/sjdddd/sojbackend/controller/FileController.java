package com.sjdddd.sojbackend.controller;

import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.service.FileService;
import com.sjdddd.sojbackend.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "文件接口")
@RequestMapping("/file")
public class FileController {

    @Resource
    private FileService fileService;

    @Resource
    private UserService userService;

    @PostMapping("/upload")
    @Operation(summary = "上传文件")
    public BaseResponse<String> upload(@RequestPart MultipartFile file, HttpServletRequest request) {
        userService.getLoginUser(request);
        return ResultUtils.success(fileService.fileUpload(file));
    }

    @PostMapping("/tmp")
    @Operation(summary = "获取临时文件访问链接")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<String> getTempAccess(String key, HttpServletRequest request) {
        userService.getLoginUser(request);
        return ResultUtils.success(fileService.getTmpAccess(key));
    }
}
