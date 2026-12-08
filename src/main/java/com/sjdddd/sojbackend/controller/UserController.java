package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.DeleteRequest;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.model.dto.user.*;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.LoginUserVO;
import com.sjdddd.sojbackend.model.vo.PersonalDataVO;
import com.sjdddd.sojbackend.model.vo.UserVO;
import com.sjdddd.sojbackend.service.QuestionSolveService;
import com.sjdddd.sojbackend.service.UserService;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.service.RoleService;
import com.sjdddd.sojbackend.model.entity.PermissionRole;
import com.sjdddd.sojbackend.utils.NetUtils;
import com.sjdddd.sojbackend.utils.AccountCredentials;
import org.springframework.dao.DuplicateKeyException;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户接口
 */
@RestController
@RequestMapping("/user")
@Tag(name = "用户接口")
@Slf4j
public class UserController {

    @Resource
    private UserService userService;

    @Resource
    private QuestionSolveService questionSolveService;

    @Resource
    private PermissionLogService permissionLogService;

    @Resource
    private RoleService roleService;

    // region 登录相关


    /**
     * 邮箱登录
     * @param mailRequest
     * @param request
     * @return
     */
    @PostMapping  ("/loginByMail")
    @Operation(summary = "邮箱登录")
    public BaseResponse<LoginUserVO> loginByMail(@RequestBody UserLoginByMailRequest mailRequest , HttpServletRequest request) {
        return userService.loginByMail(mailRequest,request);
    }

    @PostMapping("/forgetPassword")
    @Operation(summary = "忘记密码")
    public BaseResponse<String> forgetPassword(@RequestBody UserForgetPasswordRequest userForgetPasswordRequest) {
        return userService.forgetPassword(userForgetPasswordRequest);
    }

    /**
     * 发送邮箱验证码
     * @param mail
     * @return
     */
    @GetMapping ("/sendMailCode")
    @Operation(summary = "发送邮箱验证码")
    public BaseResponse<String> sendMailCode(@RequestParam String mail, @RequestParam(defaultValue = "login") String purpose) {
        return userService.sendMailCode(mail, purpose);
    }


    /**
     * 用户注册
     *
     * @param userRegisterRequest
     * @return
     */
    @PostMapping("/register")
    @Operation(summary = "用户注册")
    public BaseResponse<Long> userRegister(@RequestBody UserRegisterRequest userRegisterRequest,
                                         HttpServletRequest request) {
        if (userRegisterRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        String userAccount = userRegisterRequest.getUserAccount();
        String userPassword = userRegisterRequest.getUserPassword();
        String checkPassword = userRegisterRequest.getCheckPassword();
        String email = userRegisterRequest.getEmail();
        String emailCode = userRegisterRequest.getEmailCode();
        if (StringUtils.isAnyBlank(userAccount, userPassword, checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }

        String clientIp = NetUtils.getIpAddress(request);
        String userAgent = request.getHeader("User-Agent");

        try {
            long result = userService.userRegister(userAccount, userPassword, checkPassword, email, emailCode);

            // 记录用户注册日志 - 系统操作日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("userAccount", userAccount);
            operationDetails.put("email", email);
            operationDetails.put("registrationSource", "SELF_REGISTER");

            permissionLogService.recordOperationLogAsync(
                null, // 用户自注册，没有操作人
                "SYSTEM",
                "USER_REGISTER",
                "USER",
                result,
                userAccount,
                operationDetails,
                true,
                null,
                clientIp,
                userAgent
            );

            log.info("用户注册成功，用户ID: {}, 用户账号: {}, IP: {}", result, userAccount, clientIp);

            return ResultUtils.success(result);
        } catch (Exception e) {
            // 记录失败的注册日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("userAccount", userAccount);
            operationDetails.put("email", email);
            operationDetails.put("registrationSource", "SELF_REGISTER");

            permissionLogService.recordOperationLogAsync(
                null,
                "SYSTEM",
                "USER_REGISTER",
                "USER",
                null,
                userAccount,
                operationDetails,
                false,
                e.getMessage(),
                clientIp,
                userAgent
            );

            log.error("用户注册失败，用户账号: {}, IP: {}, 错误: {}", userAccount, clientIp, e.getMessage());

            throw e;
        }
    }

    /**
     * 用户登录
     *
     * @param userLoginRequest
     * @param request
     * @return
     */
    @PostMapping("/login")
    @Operation(summary = "用户登录")
    public BaseResponse<LoginUserVO> userLogin(@RequestBody UserLoginRequest userLoginRequest, HttpServletRequest request) {
        if (userLoginRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        String userAccount = userLoginRequest.getUserAccount();
        String userPassword = userLoginRequest.getUserPassword();
        if (StringUtils.isAnyBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        LoginUserVO loginUserVO = userService.userLogin(userAccount, userPassword, request);
        return ResultUtils.success(loginUserVO);
    }

    /**
     * 用户注销
     *
     * @param request
     * @return
     */
    @PostMapping("/logout")
    @Operation(summary = "用户注销")
    public BaseResponse<Boolean> userLogout(HttpServletRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        boolean result = userService.userLogout(request);
        return ResultUtils.success(result);
    }

    /**
     * 获取当前登录用户
     *
     * @param request
     * @return
     */
    @GetMapping("/get/login")
    @Operation(summary = "获取当前登录用户")
    public BaseResponse<LoginUserVO> getLoginUser(HttpServletRequest request) {
        User user = userService.getLoginUser(request);
        return ResultUtils.success(userService.getLoginUserVO(user));
    }

    // endregion

    // region 增删改查

    /**
     * 创建用户
     *
     * @param userAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    @Operation(summary = "创建用户 (仅管理员)")
    @PermissionCheck(permissions = "user_manage:create", mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> addUser(@RequestBody UserAddRequest userAddRequest, HttpServletRequest request) {
        if (userAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        String clientIp = NetUtils.getIpAddress(request);
        String userAgent = request.getHeader("User-Agent");

        User user = new User();
        ThrowUtils.throwIf(StringUtils.isBlank(userAddRequest.getUserAccount()) ||
                userAddRequest.getUserAccount().length() < 4 || userAddRequest.getUserAccount().length() > 256,
                ErrorCode.PARAMS_ERROR, "账号长度应为 4 到 256 位");
        ThrowUtils.throwIf(StringUtils.isNotBlank(userAddRequest.getUserRole()) && !"user".equals(userAddRequest.getUserRole()),
                ErrorCode.PARAMS_ERROR, "创建后请使用角色变更接口分配角色");
        BeanUtils.copyProperties(userAddRequest, user, "userPassword", "email", "userRole");
        user.setEmail(AccountCredentials.email(userAddRequest.getEmail()));
        user.setUserPassword(AccountCredentials.hash(userAddRequest.getUserPassword()));
        PermissionRole role = roleService.getRoleByCode("user");
        ThrowUtils.throwIf(role == null || !Integer.valueOf(1).equals(role.getStatus()), ErrorCode.OPERATION_ERROR, "默认角色不可用");
        user.setRoleId(role.getId());
        user.setUserRole(role.getRoleCode());
        user.setPermissionVersion(1);

        try {
            boolean result = userService.save(user);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);

            // 记录权限操作日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("userAccount", user.getUserAccount());
            operationDetails.put("userName", user.getUserName());
            operationDetails.put("userRole", user.getUserRole());
            operationDetails.put("roleId", user.getRoleId());
            operationDetails.put("userEmail", user.getEmail());

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                "CREATE_USER",
                "USER",
                user.getId(),
                user.getUserAccount(),
                operationDetails,
                true,
                null,
                clientIp,
                userAgent
            );

            log.info("管理员 {} 创建用户成功，用户ID: {}, 用户账号: {}",
                    loginUser.getUserAccount(), user.getId(), user.getUserAccount());

            return ResultUtils.success(user.getId());
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或邮箱重复");
        } catch (Exception e) {
            // 记录失败的操作日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("userAccount", userAddRequest.getUserAccount());
            operationDetails.put("userName", userAddRequest.getUserName());

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                "CREATE_USER",
                "USER",
                null,
                userAddRequest.getUserAccount(),
                operationDetails,
                false,
                e.getMessage(),
                clientIp,
                userAgent
            );

            log.error("管理员 {} 创建用户失败，用户账号: {}, 错误: {}",
                    loginUser.getUserAccount(), userAddRequest.getUserAccount(), e.getMessage());

            throw e;
        }
    }

    /**
     * 删除用户
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    @Operation(summary = "删除用户 (仅管理员)")
    @PermissionCheck(permissions = "user_manage:delete", mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> deleteUser(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        String clientIp = NetUtils.getIpAddress(request);
        String userAgent = request.getHeader("User-Agent");

        // 获取要删除的用户信息用于记录日志
        User targetUser = userService.getById(deleteRequest.getId());

        try {
            boolean result = userService.removeById(deleteRequest.getId());

            // 记录权限操作日志
            Map<String, Object> operationDetails = new HashMap<>();
            if (targetUser != null) {
                operationDetails.put("userAccount", targetUser.getUserAccount());
                operationDetails.put("userName", targetUser.getUserName());
                operationDetails.put("userRole", targetUser.getUserRole());
                operationDetails.put("deletedUserId", targetUser.getId());
            }

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                "DELETE_USER",
                "USER",
                deleteRequest.getId(),
                targetUser != null ? targetUser.getUserAccount() : "未知用户",
                operationDetails,
                result,
                result ? null : "删除用户失败",
                clientIp,
                userAgent
            );

            if (result) {
                log.info("管理员 {} 删除用户成功，用户ID: {}, 用户账号: {}",
                        loginUser.getUserAccount(), deleteRequest.getId(),
                        targetUser != null ? targetUser.getUserAccount() : "未知");
            } else {
                log.warn("管理员 {} 删除用户失败，用户ID: {}",
                        loginUser.getUserAccount(), deleteRequest.getId());
            }

            return ResultUtils.success(result);
        } catch (Exception e) {
            // 记录失败的操作日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("targetUserId", deleteRequest.getId());
            if (targetUser != null) {
                operationDetails.put("userAccount", targetUser.getUserAccount());
            }

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                "DELETE_USER",
                "USER",
                deleteRequest.getId(),
                targetUser != null ? targetUser.getUserAccount() : "未知用户",
                operationDetails,
                false,
                e.getMessage(),
                clientIp,
                userAgent
            );

            log.error("管理员 {} 删除用户失败，用户ID: {}, 错误: {}",
                    loginUser.getUserAccount(), deleteRequest.getId(), e.getMessage());

            throw e;
        }
    }

    /**
     * 更新用户
     *
     * @param userUpdateRequest
     * @param request
     * @return
     */
    @PostMapping("/update")
    @Operation(summary = "更新用户 (仅管理员)")
    @PermissionCheck(permissions = "user_manage:edit", mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> updateUser(@RequestBody UserUpdateRequest userUpdateRequest,
            HttpServletRequest request) {
        if (userUpdateRequest == null || userUpdateRequest.getId() == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = new User();
        ThrowUtils.throwIf(userUpdateRequest.getUserRole() != null, ErrorCode.PARAMS_ERROR, "请使用角色变更接口分配角色");
        BeanUtils.copyProperties(userUpdateRequest, user, "userRole");
        boolean result = userService.updateById(user);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        return ResultUtils.success(true);
    }

    /**
     * 根据 id 获取用户（仅管理员）
     *
     * @param id
     * @param request
     * @return
     */
    @GetMapping("/get")
    @Operation(summary = "根据 id 获取用户(仅管理员)")
    @PermissionCheck(permissions = "user_manage:view", mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<User> getUserById(long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getById(id);
        ThrowUtils.throwIf(user == null, ErrorCode.NOT_FOUND_ERROR);
        user.setUserPassword(null);
        return ResultUtils.success(user);
    }

    /**
     * 根据 id 获取包装类
     *
     * @param id
     * @param request
     * @return
     */
    @GetMapping("/get/vo")
    @Operation(summary = "根据 id 获取用户(脱敏)")
    public BaseResponse<UserVO> getUserVOById(long id, HttpServletRequest request) {
        BaseResponse<User> response = getUserById(id, request);
        User user = response.getData();
        return ResultUtils.success(userService.getUserVO(user));
    }

    /**
     * 分页获取用户列表（仅管理员）
     *
     * @param userQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page")
    @Operation(summary = "分页获取用户列表(仅管理员)")
    @PermissionCheck(permissions = "user_manage:view", mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<User>> listUserByPage(@RequestBody UserQueryRequest userQueryRequest,
            HttpServletRequest request) {
        long current = userQueryRequest.getCurrent();
        long size = userQueryRequest.getPageSize();
        Page<User> userPage = userService.page(new Page<>(current, size),
                userService.getQueryWrapper(userQueryRequest));
        if (userPage.getRecords() != null) {
            userPage.getRecords().forEach(u -> u.setUserPassword(null));
        }
        return ResultUtils.success(userPage);
    }

    /**
     * 分页获取用户封装列表
     *
     * @param userQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo")
    @Operation(summary = "分页获取用户列表(脱敏)")
    public BaseResponse<Page<UserVO>> listUserVOByPage(@RequestBody UserQueryRequest userQueryRequest,
            HttpServletRequest request) {
        if (userQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        long current = userQueryRequest.getCurrent();
        long size = userQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        Page<User> userPage = userService.page(new Page<>(current, size),
                userService.getQueryWrapper(userQueryRequest));
        Page<UserVO> userVOPage = new Page<>(current, size, userPage.getTotal());
        List<UserVO> userVO = userService.getUserVO(userPage.getRecords());
        userVOPage.setRecords(userVO);
        return ResultUtils.success(userVOPage);
    }

    // endregion

    /**
     * 更新个人信息
     *
     * @param userUpdateMyRequest
     * @param request
     * @return
     */
    @PostMapping("/update/my")
    @Operation(summary = "更新个人信息")
    public BaseResponse<Boolean> updateMyUser(@RequestBody UserUpdateMyRequest userUpdateMyRequest,
            HttpServletRequest request) {
        if (userUpdateMyRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        User loginUser = userService.getLoginUser(request);
        String clientIp = NetUtils.getIpAddress(request);
        String userAgent = request.getHeader("User-Agent");

        // 获取更新前的用户信息用于记录日志
        User originalUser = userService.getById(loginUser.getId());

        User user = new User();
        BeanUtils.copyProperties(userUpdateMyRequest, user);
        user.setId(loginUser.getId());

        try {
            boolean result = userService.updateById(user);
            ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);

            // 记录用户自更新个人信息日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("userId", loginUser.getId());
            if (originalUser != null) {
                // 记录具体变更字段（排除敏感信息）
                Map<String, Object> changes = new HashMap<>();
                if (userUpdateMyRequest.getUserName() != null &&
                    !userUpdateMyRequest.getUserName().equals(originalUser.getUserName())) {
                    HashMap<Object, Object> map = new HashMap<>();
                    map.put("from", originalUser.getUserName());
                    map.put("to", userUpdateMyRequest.getUserName());
                    changes.put("userName", map);
                }
                if (userUpdateMyRequest.getUserProfile() != null &&
                    !userUpdateMyRequest.getUserProfile().equals(originalUser.getUserProfile())) {
                    changes.put("userProfile", "用户简介已更新");
                }
                if (userUpdateMyRequest.getUserAvatar() != null &&
                    !userUpdateMyRequest.getUserAvatar().equals(originalUser.getUserAvatar())) {
                    changes.put("userAvatar", "用户头像已更新");
                }

                operationDetails.put("changes", changes);
            }

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                "UPDATE_SELF_INFO",
                "USER",
                loginUser.getId(),
                loginUser.getUserAccount(),
                operationDetails,
                result,
                result ? null : "更新个人信息失败",
                clientIp,
                userAgent
            );

            log.info("用户 {} 更新个人信息成功", loginUser.getUserAccount());

            return ResultUtils.success(true);
        } catch (Exception e) {
            // 记录失败的操作日志
            Map<String, Object> operationDetails = new HashMap<>();
            operationDetails.put("userId", loginUser.getId());
            operationDetails.put("userAccount", loginUser.getUserAccount());

            permissionLogService.recordOperationLogAsync(
                loginUser.getId(),
                loginUser.getUserName(),
                "UPDATE_SELF_INFO",
                "USER",
                loginUser.getId(),
                loginUser.getUserAccount(),
                operationDetails,
                false,
                e.getMessage(),
                clientIp,
                userAgent
            );

            log.error("用户 {} 更新个人信息失败，错误: {}", loginUser.getUserAccount(), e.getMessage());

            throw e;
        }
    }

    /**
     * 获取个人数据
     */
    @GetMapping("/getPersonalData")
    @Operation(summary = "获取个人数据")
    public BaseResponse<PersonalDataVO> getPersonalData(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        return ResultUtils.success(questionSolveService.getPersonalData(loginUser));
    }
}
