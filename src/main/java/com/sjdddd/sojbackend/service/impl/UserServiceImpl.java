package com.sjdddd.sojbackend.service.impl;

import static com.sjdddd.sojbackend.constant.UserConstant.USER_LOGIN_STATE;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.CommonConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.UserMapper;
import com.sjdddd.sojbackend.model.dto.user.UserForgetPasswordRequest;
import com.sjdddd.sojbackend.model.dto.user.UserLoginByMailRequest;
import com.sjdddd.sojbackend.model.dto.user.UserQueryRequest;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.UserRoleEnum;
import com.sjdddd.sojbackend.model.vo.LoginUserVO;
import com.sjdddd.sojbackend.model.vo.UserVO;
import com.sjdddd.sojbackend.service.UserService;
import com.sjdddd.sojbackend.service.RoleService;
import com.sjdddd.sojbackend.model.entity.PermissionRole;
import com.sjdddd.sojbackend.utils.MailUtils;
import com.sjdddd.sojbackend.utils.AccountCredentials;
import org.springframework.dao.DuplicateKeyException;
import com.sjdddd.sojbackend.utils.SqlUtils;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 用户服务实现
 *

 */
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Autowired
    private MailUtils mailUtils;

    @Resource
    private RoleService roleService;

    @Override
    public long userRegister(String userAccount, String userPassword, String checkPassword, String email, String emailCode) {
        // 1. 校验
        if (StringUtils.isAnyBlank(userAccount, userPassword, checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (userAccount.length() < 4 || userAccount.length() > 256) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号长度应为 4 到 256 位");
        }
        AccountCredentials.validatePassword(userPassword);
        // 密码和校验密码相同
        if (!userPassword.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入的密码不一致");
        }
        email = AccountCredentials.email(email);
        mailUtils.consume(email, "register", emailCode);
        // 账户、邮箱不能重复
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        queryWrapper.or();
        queryWrapper.eq("email", email);
        long count = this.baseMapper.selectCount(queryWrapper);
        if (count > 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或邮箱重复");
        }
        // 2. 加密
        String encryptPassword = AccountCredentials.hash(userPassword);
        // 3. 插入数据
        User user = new User();
        user.setUserAccount(userAccount);
        user.setUserPassword(encryptPassword);
        user.setEmail(email);
        user.setUserName(userAccount);

        // 4. 分配默认角色
        PermissionRole defaultRole = roleService.getRoleByCode("user");
        if (defaultRole == null || !Integer.valueOf(1).equals(defaultRole.getStatus())) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "默认角色不可用");
        }
        user.setRoleId(defaultRole.getId());
        user.setUserRole(defaultRole.getRoleCode());
        user.setPermissionVersion(1);

        boolean saveResult;
        try {
            saveResult = this.save(user);
        } catch (DuplicateKeyException duplicate) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或邮箱重复");
        }
        if (!saveResult) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败，数据库错误");
        }
        return user.getId();
    }

    @Override
    public LoginUserVO userLogin(String userAccount, String userPassword, HttpServletRequest request) {
        // 1. 校验
        if (StringUtils.isAnyBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (userAccount.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号错误");
        }
        AccountCredentials.validatePassword(userPassword);
        // 查询用户是否存在
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("userAccount", userAccount);
        User user = this.baseMapper.selectOne(queryWrapper);
        // 用户不存在
        if (user == null || !AccountCredentials.matches(userPassword, user.getUserPassword())) {
            log.info("user login failed, userAccount cannot match userPassword");
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户不存在或密码错误");
        }
        // 检查用户是否被封号
        if (UserRoleEnum.BAN.getValue().equals(user.getUserRole())) {
            log.info("user login failed, user is banned: {}", userAccount);
            throw new BusinessException(ErrorCode.FORBIDDEN_ERROR, "账号已被封禁，无法登录，请联系管理员!");
        }
        var update = this.lambdaUpdate().eq(User::getId, user.getId())
                .eq(User::getUserPassword, user.getUserPassword())
                .ne(User::getUserRole, UserRoleEnum.BAN.getValue())
                .set(User::getLastLoginTime, new Date());
        if (AccountCredentials.legacy(user.getUserPassword())) {
            update.set(User::getUserPassword, AccountCredentials.hash(userPassword));
        }
        if (!update.update()) throw new BusinessException(ErrorCode.OPERATION_ERROR, "账号已变更，请重新登录");
        startSession(request, user);
        return this.getLoginUserVO(user);
    }

    /**
     * 获取当前登录用户
     *
     * @param request
     * @return
     */
    @Override
    public User getLoginUser(HttpServletRequest request) {
        User currentUser = getLoginUserPermitNull(request);
        if (currentUser == null) throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        return currentUser;
    }

    /**
     * 获取当前登录用户（允许未登录）
     *
     * @param request
     * @return
     */
    @Override
    public User getLoginUserPermitNull(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null || !(session.getAttribute(USER_LOGIN_STATE) instanceof User stored) || stored.getId() == null) return null;
        User user = this.getById(stored.getId());
        if (user == null || UserRoleEnum.BAN.getValue().equals(user.getUserRole())) {
            session.invalidate();
            return null;
        }
        return user;
    }

    /**
     * 是否为管理员
     *
     * @param request
     * @return
     */
    @Override
    public boolean isAdmin(HttpServletRequest request) {
        return isAdmin(getLoginUserPermitNull(request));
    }

    @Override
    public boolean isAdmin(User user) {
        return user != null && UserRoleEnum.hasPermission(user.getUserRole(), UserRoleEnum.ADMIN);
    }

    /**
     * 用户注销
     *
     * @param request
     */
    @Override
    public boolean userLogout(HttpServletRequest request) {
        if (request.getSession().getAttribute(USER_LOGIN_STATE) == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "未登录");
        }
        // 移除登录态
        request.getSession().removeAttribute(USER_LOGIN_STATE);
        return true;
    }

    @Override
    public LoginUserVO getLoginUserVO(User user) {
        if (user == null) {
            return null;
        }
        LoginUserVO loginUserVO = new LoginUserVO();
        BeanUtils.copyProperties(user, loginUserVO);
        return loginUserVO;
    }

    @Override
    public UserVO getUserVO(User user) {
        if (user == null) {
            return null;
        }
        UserVO userVO = new UserVO();
        BeanUtils.copyProperties(user, userVO);
        return userVO;
    }

    @Override
    public List<UserVO> getUserVO(List<User> userList) {
        if (CollectionUtils.isEmpty(userList)) {
            return new ArrayList<>();
        }
        return userList.stream().map(this::getUserVO).collect(Collectors.toList());
    }

    @Override
    public QueryWrapper<User> getQueryWrapper(UserQueryRequest userQueryRequest) {
        if (userQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "请求参数为空");
        }
        Long id = userQueryRequest.getId();
        String userName = userQueryRequest.getUserName();
        String userProfile = userQueryRequest.getUserProfile();
        String userRole = userQueryRequest.getUserRole();
        String sortField = userQueryRequest.getSortField();
        String sortOrder = userQueryRequest.getSortOrder();
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq(id != null, "id", id);
        queryWrapper.eq(StringUtils.isNotBlank(userRole), "userRole", userRole);
        queryWrapper.like(StringUtils.isNotBlank(userProfile), "userProfile", userProfile);
        queryWrapper.like(StringUtils.isNotBlank(userName), "userName", userName);
        queryWrapper.orderBy(SqlUtils.validSortField(sortField), sortOrder.equals(CommonConstant.SORT_ORDER_ASC),
                sortField);
        return queryWrapper;
    }

    /**
     * 发送邮箱验证码
     *
     * @param mail
     * @return
     */
    @Override
    public BaseResponse<String> sendMailCode(String mail, String purpose) {
        mailUtils.sendAuthCodeEmail(AccountCredentials.email(mail), purpose);
        return ResultUtils.success("发送验证码成功");
    }


    /**
     * 通过邮箱进行登录操作
     *
     * @param mailRequest
     * @param request
     * @return
     */
    @Override
    public BaseResponse<LoginUserVO> loginByMail(UserLoginByMailRequest mailRequest, HttpServletRequest request) {
        // 1. 校验
        String email = mailRequest.getEmail();
        String emailCode = mailRequest.getEmailCode();
        if (StringUtils.isAnyBlank(email, emailCode)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        email = AccountCredentials.email(email);
        mailUtils.consume(email, "login", emailCode);
        // 查询数据库
        QueryWrapper<User> queryWrapper = new QueryWrapper<User>().eq("email", email);
        User user = this.baseMapper.selectOne(queryWrapper);
        // 判断用户是否存在
        if (user == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户不存在，请先注册！");
        }
        // 检查用户是否被封号
        if (UserRoleEnum.BAN.getValue().equals(user.getUserRole())) {
            log.info("user login by email failed, user is banned: {}", email);
            throw new BusinessException(ErrorCode.FORBIDDEN_ERROR, "账号已被封禁，无法登录，请联系管理员！");
        }
        this.lambdaUpdate().eq(User::getId, user.getId()).set(User::getLastLoginTime, new Date()).update();
        startSession(request, user);
        return ResultUtils.success(this.getLoginUserVO(user));
    }

    @Override
    public BaseResponse<String> forgetPassword(UserForgetPasswordRequest userForgetPasswordRequest) {
        // 1. 校验
        String email = userForgetPasswordRequest.getEmail();
        String emailCode = userForgetPasswordRequest.getEmailCode();
        String userPassword = userForgetPasswordRequest.getUserPassword();
        String checkPassword = userForgetPasswordRequest.getCheckPassword();
        if (StringUtils.isAnyBlank(email, emailCode, userPassword, checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (!userPassword.equals(checkPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入的密码不一致");
        }
        AccountCredentials.validatePassword(userPassword);
        email = AccountCredentials.email(email);
        mailUtils.consume(email, "reset", emailCode);
        // 查询数据库
        QueryWrapper<User> queryWrapper = new QueryWrapper<User>().eq("email", email);
        User user = this.baseMapper.selectOne(queryWrapper);
        // 判断用户是否存在
        if (user == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户不存在，请先注册！");
        }
        // 2. 加密
        String encryptPassword = AccountCredentials.hash(userPassword);
        // 3. 更新密码
        boolean updateResult = this.lambdaUpdate().eq(User::getId, user.getId())
                .set(User::getUserPassword, encryptPassword).update();
        if (!updateResult) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "修改密码失败");
        }
        return ResultUtils.success("修改密码成功");
    }

    private void startSession(HttpServletRequest request, User user) {
        User identity = new User();
        identity.setId(user.getId());
        identity.setUserRole(user.getUserRole());
        identity.setUserName(user.getUserName());
        request.getSession().setAttribute(USER_LOGIN_STATE, identity);
        request.changeSessionId();
    }
}
