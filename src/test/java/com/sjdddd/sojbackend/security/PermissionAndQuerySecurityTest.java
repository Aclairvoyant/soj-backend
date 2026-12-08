package com.sjdddd.sojbackend.security;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.sjdddd.sojbackend.manager.PermissionCacheManager;
import com.sjdddd.sojbackend.model.dto.post.PostQueryRequest;
import com.sjdddd.sojbackend.model.entity.Post;
import com.sjdddd.sojbackend.service.impl.PermissionServiceImpl;
import com.sjdddd.sojbackend.service.impl.PostServiceImpl;
import com.sjdddd.sojbackend.utils.RedisKeyScanner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Iterator;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PermissionAndQuerySecurityTest {

    @Mock
    private PermissionCacheManager permissionCacheManager;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private Cursor<String> cursor;

    @Test
    void rolePermissionCheckNeverStripsModulePrefix() {
        PermissionServiceImpl permissionService = new PermissionServiceImpl();
        ReflectionTestUtils.setField(permissionService, "permissionCacheManager", permissionCacheManager);

        when(permissionCacheManager.getRolePermissionFromCache("moderator"))
                .thenReturn(Set.of("post_manage:delete", "question_manage:*"));

        Boolean allowedPostDelete = ReflectionTestUtils.invokeMethod(
                permissionService, "checkRolePermission", "moderator", "post_manage:delete");
        Boolean deniedUserDelete = ReflectionTestUtils.invokeMethod(
                permissionService, "checkRolePermission", "moderator", "user_manage:delete");
        Boolean allowedQuestionEdit = ReflectionTestUtils.invokeMethod(
                permissionService, "checkRolePermission", "moderator", "question_manage:edit");

        assertTrue(Boolean.TRUE.equals(allowedPostDelete));
        assertFalse(Boolean.TRUE.equals(deniedUserDelete),
                "post_manage:delete must NEVER grant user_manage:delete");
        assertTrue(Boolean.TRUE.equals(allowedQuestionEdit),
                "Explicit module wildcard question_manage:* should match question_manage:edit");
    }

    @Test
    void postQueryWrapperGroupsSearchOrClauseInsideAnd() {
        PostServiceImpl postService = new PostServiceImpl();
        PostQueryRequest req = new PostQueryRequest();
        req.setSearchText("dp");

        QueryWrapper<Post> wrapper = postService.getQueryWrapper(req);
        String sqlSegment = wrapper.getSqlSegment();
        assertNotNull(sqlSegment);
        assertTrue(sqlSegment.contains("(") && sqlSegment.contains("OR") && sqlSegment.contains("isDelete"),
                "Expected grouped (title LIKE ? OR content LIKE ?) AND isDelete = ?, got: " + sqlSegment);
    }

    @Test
    void redisKeyScannerUsesScanInsteadOfBlockingKeys() {
        Iterator<String> it = List.of("k:1", "k:2").iterator();
        when(cursor.hasNext()).thenAnswer(inv -> it.hasNext());
        when(cursor.next()).thenAnswer(inv -> it.next());
        when(redisTemplate.scan(any(ScanOptions.class))).thenReturn(cursor);

        RedisKeyScanner scanner = new RedisKeyScanner(redisTemplate);
        Set<String> keys = scanner.scanKeys("k:*");

        assertEquals(Set.of("k:1", "k:2"), keys);
        verify(redisTemplate, never()).keys(any());
        verify(redisTemplate, times(1)).scan(any(ScanOptions.class));
    }
}
