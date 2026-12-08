package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sjdddd.sojbackend.common.DeleteRequest;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.controller.PostController;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.PostCommentMapper;
import com.sjdddd.sojbackend.model.entity.Post;
import com.sjdddd.sojbackend.model.entity.PostComment;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.vo.PostCommentVO;
import com.sjdddd.sojbackend.service.MessageEventPublisher;
import com.sjdddd.sojbackend.service.PostCommentService;
import com.sjdddd.sojbackend.service.PostService;
import com.sjdddd.sojbackend.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("帖子评论与子评论后端逻辑测试（Mock 数据）")
class PostCommentServiceTest {

    private static final long POST_ID = 1843928174928371713L;
    private static final long OTHER_POST_ID = 1843928174928379999L;
    private static final long POST_AUTHOR_ID = 1001L;
    private static final long USER_A_ID = 1002L;
    private static final long USER_B_ID = 1003L;
    private static final long ADMIN_ID = 9001L;

    @Mock
    private PostCommentMapper postCommentMapper;

    @Mock
    private PostService postService;

    @Mock
    private MessageEventPublisher messageEventPublisher;

    @InjectMocks
    private PostCommentServiceImpl postCommentService;

    @BeforeAll
    static void initMyBatisPlusTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(false);
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, PostComment.class);
    }

    @BeforeEach
    void wireBaseMapper() {
        ReflectionTestUtils.setField(postCommentService, "baseMapper", postCommentMapper);
        ReflectionTestUtils.setField(postCommentService, "postCommentMapper", postCommentMapper);
    }

    private Post mockPost(long id, long authorId) {
        Post post = new Post();
        post.setId(id);
        post.setUserId(authorId);
        post.setTitle("二分答案与单调队列优化总结");
        post.setIsDelete(0);
        return post;
    }

    private PostComment mockComment(long id, long postId, long userId, Long parentId, String content, int isDelete) {
        PostComment c = new PostComment();
        c.setId(id);
        c.setPostId(postId);
        c.setUserId(userId);
        c.setParentId(parentId);
        c.setContent(content);
        c.setIsDelete(isDelete);
        c.setCreateTime(new Date());
        return c;
    }

    @Test
    @DisplayName("校验评论参数：拦截空内容/非法帖子ID/超长内容，并归一化 parentId<=0 为 null")
    void validComment_checksRequiredFieldsAndNormalizesParentId() {
        // 空对象
        assertThrows(BusinessException.class, () -> postCommentService.validComment(null, true));

        // 缺少 postId
        PostComment noPost = mockComment(1L, 0L, USER_A_ID, null, "正常内容", 0);
        assertThrows(BusinessException.class, () -> postCommentService.validComment(noPost, true));

        // 空白内容
        PostComment blank = mockComment(1L, POST_ID, USER_A_ID, null, "   ", 0);
        assertThrows(BusinessException.class, () -> postCommentService.validComment(blank, true));

        // 超过 8192 字符
        PostComment tooLong = mockComment(1L, POST_ID, USER_A_ID, null, "a".repeat(8193), 0);
        BusinessException ex = assertThrows(BusinessException.class, () -> postCommentService.validComment(tooLong, true));
        assertEquals(ErrorCode.PARAMS_ERROR.getCode(), ex.getCode());

        // parentId = 0 或负数归一化为 null
        PostComment rootZero = mockComment(1L, POST_ID, USER_A_ID, 0L, "顶级评论", 0);
        postCommentService.validComment(rootZero, true);
        assertNull(rootZero.getParentId());

        PostComment rootNeg = mockComment(2L, POST_ID, USER_A_ID, -10L, "顶级评论", 0);
        postCommentService.validComment(rootNeg, true);
        assertNull(rootNeg.getParentId());
    }

    @Test
    @DisplayName("新增顶级评论：parentId=0 自动归一化为 null 并通知帖子作者")
    void save_rootComment_normalizesZeroParentIdAndNotifiesAuthor() {
        Post post = mockPost(POST_ID, POST_AUTHOR_ID);
        when(postService.getById(POST_ID)).thenReturn(post);
        when(postCommentMapper.insert(any(PostComment.class))).thenReturn(1);

        PostComment comment = mockComment(3001L, POST_ID, USER_A_ID, 0L, "写得很清晰！", 0);
        boolean saved = postCommentService.save(comment);

        assertTrue(saved);
        assertNull(comment.getParentId(), "parentId=0 必须归一化为 null");
        verify(messageEventPublisher).publishPostCommentEvent(
                USER_A_ID, POST_AUTHOR_ID, POST_ID, post.getTitle(), "写得很清晰！"
        );
        verify(messageEventPublisher, never()).publishCommentReplyEvent(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("新增多级子评论：同时通知被回复者与帖子作者（不重复通知）")
    void save_nestedReply_notifiesParentAuthorAndPostAuthorWithoutDuplicates() {
        Post post = mockPost(POST_ID, POST_AUTHOR_ID);
        PostComment parent = mockComment(3001L, POST_ID, USER_A_ID, null, "一级评论", 0);
        when(postService.getById(POST_ID)).thenReturn(post);
        when(postCommentMapper.selectById(3001L)).thenReturn(parent);
        when(postCommentMapper.insert(any(PostComment.class))).thenReturn(1);

        // 用户 B 回复用户 A 的评论 -> 通知 A（回复事件）+ 通知帖子作者（评论事件）
        PostComment reply = mockComment(3002L, POST_ID, USER_B_ID, 3001L, "同意你的分析", 0);
        assertTrue(postCommentService.save(reply));

        verify(messageEventPublisher).publishCommentReplyEvent(USER_B_ID, USER_A_ID, POST_ID, 3001L, "同意你的分析");
        verify(messageEventPublisher).publishPostCommentEvent(USER_B_ID, POST_AUTHOR_ID, POST_ID, post.getTitle(), "同意你的分析");

        // 用户 B 回复帖子作者的评论 -> 只发回复通知，不重复发送帖子评论通知
        reset(messageEventPublisher);
        PostComment authorComment = mockComment(3003L, POST_ID, POST_AUTHOR_ID, 3001L, "作者补充说明", 0);
        when(postCommentMapper.selectById(3003L)).thenReturn(authorComment);

        PostComment replyToAuthor = mockComment(3004L, POST_ID, USER_B_ID, 3003L, "感谢作者解答", 0);
        assertTrue(postCommentService.save(replyToAuthor));

        verify(messageEventPublisher).publishCommentReplyEvent(USER_B_ID, POST_AUTHOR_ID, POST_ID, 3003L, "感谢作者解答");
        verify(messageEventPublisher, never()).publishPostCommentEvent(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("新增子评论完整性校验：拦截不存在帖子、已删父评论与跨帖父评论劫持")
    void save_rejectsInvalidPostDeletedParentAndCrossPostParent() {
        // 1. 帖子不存在
        when(postService.getById(POST_ID)).thenReturn(null);
        PostComment c1 = mockComment(4001L, POST_ID, USER_A_ID, null, "评论", 0);
        BusinessException ex1 = assertThrows(BusinessException.class, () -> postCommentService.save(c1));
        assertEquals(ErrorCode.NOT_FOUND_ERROR.getCode(), ex1.getCode());

        // 2. 父评论已软删除
        when(postService.getById(POST_ID)).thenReturn(mockPost(POST_ID, POST_AUTHOR_ID));
        PostComment deletedParent = mockComment(4002L, POST_ID, USER_A_ID, null, "已删除", 1);
        when(postCommentMapper.selectById(4002L)).thenReturn(deletedParent);
        PostComment c2 = mockComment(4003L, POST_ID, USER_B_ID, 4002L, "回复已删评论", 0);
        BusinessException ex2 = assertThrows(BusinessException.class, () -> postCommentService.save(c2));
        assertEquals(ErrorCode.NOT_FOUND_ERROR.getCode(), ex2.getCode());

        // 3. 父评论属于另一篇帖子（跨帖劫持）
        PostComment otherPostParent = mockComment(4004L, OTHER_POST_ID, USER_A_ID, null, "其他帖子评论", 0);
        when(postCommentMapper.selectById(4004L)).thenReturn(otherPostParent);
        PostComment c3 = mockComment(4005L, POST_ID, USER_B_ID, 4004L, "跨帖回复", 0);
        BusinessException ex3 = assertThrows(BusinessException.class, () -> postCommentService.save(c3));
        assertEquals(ErrorCode.PARAMS_ERROR.getCode(), ex3.getCode());

        verify(postCommentMapper, never()).insert(any(PostComment.class));
    }

    @Test
    @DisplayName("消息通知异常隔离：消息推送失败不影响评论保存成功")
    void save_notificationExceptionIsIsolated() {
        when(postService.getById(POST_ID)).thenReturn(mockPost(POST_ID, POST_AUTHOR_ID));
        when(postCommentMapper.insert(any(PostComment.class))).thenReturn(1);
        doThrow(new RuntimeException("Redis/WS 连接超时"))
                .when(messageEventPublisher).publishPostCommentEvent(any(), any(), any(), any(), any());

        PostComment comment = mockComment(5001L, POST_ID, USER_A_ID, null, "测试异常隔离", 0);
        assertTrue(postCommentService.save(comment));
    }

    @Test
    @DisplayName("多级嵌套评论级联删除：删除任意层级父评论时递归软删全部后代，不留孤儿节点")
    void deleteCommentById_cascadesArbitraryDepthAndHandlesCycles() {
        // 构造 4 层深度嵌套树：
        // Thread 1: 3001 -> 3002 -> 3003 -> 3004，以及同级分支 3001 -> 3005
        // Thread 2: 3006 -> 3007（不应受影响）
        PostComment c3001 = mockComment(3001L, POST_ID, USER_A_ID, null, "根评论 A", 0);
        PostComment c3002 = mockComment(3002L, POST_ID, USER_B_ID, 3001L, "二级回复 B", 0);
        PostComment c3003 = mockComment(3003L, POST_ID, USER_A_ID, 3002L, "三级回复 C", 0);
        PostComment c3004 = mockComment(3004L, POST_ID, POST_AUTHOR_ID, 3003L, "四级回复 D", 0);
        PostComment c3005 = mockComment(3005L, POST_ID, USER_B_ID, 3001L, "同级分支 E", 0);
        PostComment c3006 = mockComment(3006L, POST_ID, USER_A_ID, null, "根评论 F", 0);
        PostComment c3007 = mockComment(3007L, POST_ID, USER_B_ID, 3006L, "回复 G", 0);
        List<PostComment> allComments = Arrays.asList(c3001, c3002, c3003, c3004, c3005, c3006, c3007);

        // 1) 删除中间节点 3002 -> 应精确收集 {3002, 3003, 3004}
        Set<Long> subTreeFromB = postCommentService.collectSubtreeIds(3002L, allComments);
        assertEquals(Set.of(3002L, 3003L, 3004L), subTreeFromB);

        // 2) 删除根评论 3001 -> 应收集整棵子树 {3001, 3002, 3003, 3004, 3005}，保留 {3006, 3007}
        when(postCommentMapper.selectById(3001L)).thenReturn(c3001);
        when(postCommentMapper.selectList(any(Wrapper.class))).thenReturn(allComments);
        when(postCommentMapper.update(isNull(), any(Wrapper.class))).thenReturn(5);

        assertTrue(postCommentService.deleteCommentById(3001L));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<PostComment>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(postCommentMapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<PostComment> executedWrapper = captor.getValue();
        // 触发 MyBatis-Plus 延迟生成的 IN 片段 SQL，填充参数表
        String sqlSegment = executedWrapper.getSqlSegment();
        String sqlSet = executedWrapper.getSqlSet();
        Map<String, Object> params = executedWrapper.getParamNameValuePairs();
        assertTrue(sqlSet.contains("isDelete"), "SET 子句应更新 isDelete");
        assertTrue(sqlSegment.contains("IN"), "WHERE 子句应批量 IN 删除子树");
        // 确认包含整数 1（修复原先传 Boolean true 的 Bug）和全部 5 个待删 ID
        assertTrue(params.containsValue(1), "isDelete 必须更新为整数 1");
        assertTrue(params.values().containsAll(List.of(3001L, 3002L, 3003L, 3004L, 3005L)),
                "必须级联软删除整棵子树，不留孤儿孙评论，实际参数=" + params);
        assertFalse(params.containsValue(3006L), "不应误删其他顶级评论");
        assertFalse(params.containsValue(3007L), "不应误删其他线程子评论");

        // 3) 删除不存在或已软删评论 -> 返回 false 且不触发 update
        reset(postCommentMapper);
        when(postCommentMapper.selectById(9999L)).thenReturn(null);
        assertFalse(postCommentService.deleteCommentById(9999L));
        verify(postCommentMapper, never()).update(any(), any());

        // 4) 环路脏数据保护（X -> Y -> X）-> 正常终止，不死循环
        PostComment cycleX = mockComment(8001L, POST_ID, USER_A_ID, 8002L, "X", 0);
        PostComment cycleY = mockComment(8002L, POST_ID, USER_B_ID, 8001L, "Y", 0);
        Set<Long> cycleIds = postCommentService.collectSubtreeIds(8001L, List.of(cycleX, cycleY));
        assertEquals(Set.of(8001L, 8002L), cycleIds);
    }

    @Test
    @DisplayName("获取评论列表：非法 postId 返回空列表，合法 postId 委托 Mapper 查询")
    void getCommentById_validatesPostId() {
        assertEquals(Collections.emptyList(), postCommentService.getCommentById(0L));
        assertEquals(Collections.emptyList(), postCommentService.getCommentById(-1L));
        verify(postCommentMapper, never()).getPostComment(anyLong());

        PostCommentVO vo = new PostCommentVO();
        vo.setId(3001L);
        vo.setPostId(POST_ID);
        vo.setUserId(USER_A_ID);
        vo.setUserName("Alice");
        vo.setReplyToUserName("PostAuthor");
        when(postCommentMapper.getPostComment(POST_ID)).thenReturn(List.of(vo));

        List<PostCommentVO> result = postCommentService.getCommentById(POST_ID);
        assertEquals(1, result.size());
        assertEquals(USER_A_ID, result.get(0).getUserId());
        assertEquals("PostAuthor", result.get(0).getReplyToUserName());
    }

    @Test
    @DisplayName("Controller 删除权限与参数校验：评论作者/帖子作者/管理员可删，无权用户拒绝，空ID不报NPE")
    void postController_deleteCommentAuthAndNullSafety() {
        PostController controller = new PostController();
        PostCommentService mockCommentService = mock(PostCommentService.class);
        PostService mockPostService = mock(PostService.class);
        UserService mockUserService = mock(UserService.class);
        HttpServletRequest mockRequest = mock(HttpServletRequest.class);

        ReflectionTestUtils.setField(controller, "postCommentService", mockCommentService);
        ReflectionTestUtils.setField(controller, "postService", mockPostService);
        ReflectionTestUtils.setField(controller, "userService", mockUserService);

        // 1. DeleteRequest.id 为 null 时抛出 PARAMS_ERROR 而非 NPE
        DeleteRequest nullIdReq = new DeleteRequest();
        BusinessException nullEx = assertThrows(BusinessException.class,
                () -> controller.deleteComment(nullIdReq, mockRequest));
        assertEquals(ErrorCode.PARAMS_ERROR.getCode(), nullEx.getCode());

        // 2. 帖子作者可以删除自己帖子下的他人评论
        PostComment otherComment = mockComment(6001L, POST_ID, USER_A_ID, null, "他人评论", 0);
        Post post = mockPost(POST_ID, POST_AUTHOR_ID);
        User postAuthor = new User();
        postAuthor.setId(POST_AUTHOR_ID);

        when(mockUserService.getLoginUser(mockRequest)).thenReturn(postAuthor);
        when(mockCommentService.getById(6001L)).thenReturn(otherComment);
        when(mockPostService.getById(POST_ID)).thenReturn(post);
        when(mockCommentService.deleteCommentById(6001L)).thenReturn(true);

        DeleteRequest validReq = new DeleteRequest();
        validReq.setId(6001L);
        assertTrue(controller.deleteComment(validReq, mockRequest).getData());

        // 3. 无关普通用户无权删除 -> NO_AUTH_ERROR
        User stranger = new User();
        stranger.setId(USER_B_ID);
        when(mockUserService.getLoginUser(mockRequest)).thenReturn(stranger);
        when(mockUserService.isAdmin(stranger)).thenReturn(false);

        BusinessException noAuthEx = assertThrows(BusinessException.class,
                () -> controller.deleteComment(validReq, mockRequest));
        assertEquals(ErrorCode.NO_AUTH_ERROR.getCode(), noAuthEx.getCode());

        // 4. 管理员有权删除
        User admin = new User();
        admin.setId(ADMIN_ID);
        when(mockUserService.getLoginUser(mockRequest)).thenReturn(admin);
        when(mockUserService.isAdmin(admin)).thenReturn(true);
        assertTrue(controller.deleteComment(validReq, mockRequest).getData());
    }
}
