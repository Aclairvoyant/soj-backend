package com.sjdddd.sojbackend.service.impl;

import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.UserMapper;
import com.sjdddd.sojbackend.mapper.PermissionRoleMapper;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.entity.PermissionRole;
import com.sjdddd.sojbackend.model.dto.user.UserForgetPasswordRequest;
import com.sjdddd.sojbackend.manager.PermissionCacheManager;
import com.sjdddd.sojbackend.service.PermissionLogService;
import com.sjdddd.sojbackend.utils.AccountCredentials;
import com.sjdddd.sojbackend.utils.MailUtils;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.List;
import static com.sjdddd.sojbackend.constant.UserConstant.USER_LOGIN_STATE;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountSecurityTest {
    @Test void samePasswordHasDifferentHashesAndOldPasswordsRemainUsable() {
        String fixture = "sample-only!";
        String first = AccountCredentials.hash(fixture);
        assertNotEquals(first, AccountCredentials.hash(fixture));
        assertTrue(AccountCredentials.matches(fixture, first));
        assertFalse(AccountCredentials.matches("incorrect!", first));
        String old = org.springframework.util.DigestUtils.md5DigestAsHex(("sjdddd" + fixture).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertTrue(AccountCredentials.legacy(old));
        assertTrue(AccountCredentials.matches(fixture, old));
        assertFalse(AccountCredentials.matches(fixture, "pbkdf2-sha256$600000$invalid"));
    }

    @Test void shortResetRejectedBeforeConsumingMailCode() {
        var users = new UserServiceImpl();
        var mail = mock(MailUtils.class);
        ReflectionTestUtils.setField(users, "mailUtils", mail);
        var request = new UserForgetPasswordRequest();
        request.setEmail("user@example.invalid");
        request.setEmailCode("123456");
        request.setUserPassword("short");
        request.setCheckPassword("short");
        assertThrows(BusinessException.class, () -> users.forgetPassword(request));
        verifyNoInteractions(mail);
    }

    @Test void bannedSessionIsInvalidatedAndAdminIncludesSuperAdmin() {
        UserServiceImpl users = spy(new UserServiceImpl());
        var request = new MockHttpServletRequest();
        var session = request.getSession();
        session.setAttribute(USER_LOGIN_STATE, user(1, "admin"));
        doReturn(user(1, "ban")).when(users).getById(1L);
        assertThrows(BusinessException.class, () -> users.getLoginUser(request));
        assertThrows(IllegalStateException.class, () -> session.getAttribute(USER_LOGIN_STATE));
        assertTrue(users.isAdmin(user(2, "super_admin")));
        assertTrue(users.isAdmin(user(2, "admin")));
        assertFalse(users.isAdmin(user(2, "user")));
        assertFalse(users.isAdmin(user(2, "ban")));
    }

    @Test void roleGrantChecksDestinationAndPersistsEnabledCustomRole() {
        var service = new PermissionServiceImpl();
        var users = mock(UserMapper.class);
        var roles = mock(PermissionRoleMapper.class);
        var cache = mock(PermissionCacheManager.class);
        var log = mock(PermissionLogService.class);
        ReflectionTestUtils.setField(service, "userMapper", users);
        ReflectionTestUtils.setField(service, "permissionRoleMapper", roles);
        ReflectionTestUtils.setField(service, "permissionCacheManager", cache);
        ReflectionTestUtils.setField(service, "permissionLogService", log);
        when(users.selectList(any())).thenReturn(List.of(user(1, "admin"), user(2, "user")));
        when(roles.selectByRoleCode("admin")).thenReturn(role("admin", 3, 1));
        when(roles.selectByRoleCode("user")).thenReturn(role("user", 2, 1));
        when(roles.selectByRoleCode("custom")).thenReturn(role("custom", 2, 1));
        when(roles.selectByRoleCode("disabled")).thenReturn(role("disabled", 2, 0));
        when(cache.getRolePermissionFromCache("admin")).thenReturn(java.util.Set.of("user_manage:edit"));
        assertThrows(BusinessException.class, () -> service.changeUserRole(2L, "admin", 1L, "test"));
        assertThrows(BusinessException.class, () -> service.changeUserRole(2L, "disabled", 1L, "test"));
        when(users.updateById(any(User.class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertTrue(service.changeUserRole(2L, "custom", 1L, "test"));
            verify(users).updateById(argThat((User u) -> "custom".equals(u.getUserRole()) && Long.valueOf(5).equals(u.getRoleId()) && u.getPermissionVersion() == 1));
            verify(cache, never()).clearAllUserRelatedCache(2L);
            TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
            verify(cache).clearAllUserRelatedCache(2L);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test void bulkRoleResultIncludesFailureIdsAlongsideActualSuccesses() {
        var service = spy(new PermissionServiceImpl());
        var template = new org.springframework.transaction.support.TransactionTemplate(
                mock(org.springframework.transaction.PlatformTransactionManager.class));
        ReflectionTestUtils.setField(service, "transactionTemplate", template);
        doReturn(true).when(service).changeUserRole(7L, "user", 1L, "audit");
        doThrow(new BusinessException(com.sjdddd.sojbackend.common.ErrorCode.NO_AUTH_ERROR, "无权变更"))
                .when(service).changeUserRole(8L, "user", 1L, "audit");
        doReturn(false).when(service).changeUserRole(9L, "user", 1L, "audit");
        var result = service.batchUpdateUserRoles(List.of(7L, 8L, 9L), "user", 1L, "audit");
        assertEquals(List.of("7"), result.succeeded());
        assertEquals(List.of("8", "9"), result.failed().stream().map(f -> f.userId()).toList());
        assertEquals("无权变更", result.failed().get(0).reason());
    }

    private User user(long id, String code) { var user = new User(); user.setId(id); user.setUserRole(code); return user; }
    private PermissionRole role(String code, int level, int status) {
        var role = new PermissionRole(); role.setId(5L); role.setRoleCode(code); role.setRoleLevel(level); role.setStatus(status); return role;
    }
}
