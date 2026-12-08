package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.PostCommentMapper;
import com.sjdddd.sojbackend.model.entity.Post;
import com.sjdddd.sojbackend.model.entity.PostComment;
import com.sjdddd.sojbackend.model.vo.PostCommentVO;
import com.sjdddd.sojbackend.service.MessageEventPublisher;
import com.sjdddd.sojbackend.service.PostCommentService;
import com.sjdddd.sojbackend.service.PostService;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 针对表【post_comment(帖子评论)】的数据库操作 Service 实现
 */
@Service
@Slf4j
public class PostCommentServiceImpl extends ServiceImpl<PostCommentMapper, PostComment>
        implements PostCommentService {

    @Resource
    private PostCommentMapper postCommentMapper;

    @Resource
    private PostService postService;

    @Resource
    private MessageEventPublisher messageEventPublisher;

    @Override
    public void validComment(PostComment postComment, boolean add) {
        if (postComment == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        String content = postComment.getContent();

        // 创建时，帖子ID和内容不能为空
        if (add) {
            ThrowUtils.throwIf(postComment.getPostId() == null || postComment.getPostId() <= 0,
                    ErrorCode.PARAMS_ERROR, "帖子ID不合法");
            ThrowUtils.throwIf(StringUtils.isBlank(content), ErrorCode.PARAMS_ERROR, "评论内容不能为空");
        }
        // 有参数则校验
        if (StringUtils.isNotBlank(content) && content.length() > 8192) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "内容过长");
        }
        // 统一将 <= 0 的 parentId 归一化为 null（顶级评论）
        if (postComment.getParentId() != null && postComment.getParentId() <= 0) {
            postComment.setParentId(null);
        }
    }

    @Override
    public List<PostComment> getByPostId(long postId) {
        if (postId <= 0) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PostComment> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(PostComment::getPostId, postId)
                .eq(PostComment::getIsDelete, 0)
                .orderByAsc(PostComment::getCreateTime, PostComment::getId);
        return list(queryWrapper);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCommentById(long id) {
        if (id <= 0) {
            return false;
        }
        PostComment target = getById(id);
        if (target == null || Integer.valueOf(1).equals(target.getIsDelete())) {
            return false;
        }

        // 查询该帖子的所有有效评论，通过 BFS 收集当前评论及其任意深度的子孙评论，避免删除父评论后出现孤儿子评论
        List<PostComment> postComments = target.getPostId() != null
                ? getByPostId(target.getPostId())
                : Collections.emptyList();
        Set<Long> idsToDelete = collectSubtreeIds(id, postComments);

        LambdaUpdateWrapper<PostComment> updateWrapper = new LambdaUpdateWrapper<>();
        updateWrapper.in(PostComment::getId, idsToDelete)
                .set(PostComment::getIsDelete, 1);
        return update(updateWrapper);
    }

    /**
     * 以 BFS 方式收集 rootId 及其所有后代评论 ID（带环路保护）
     */
    Set<Long> collectSubtreeIds(long rootId, List<PostComment> postComments) {
        Map<Long, List<Long>> childrenMap = new HashMap<>();
        if (postComments != null) {
            for (PostComment comment : postComments) {
                if (comment == null || comment.getId() == null) {
                    continue;
                }
                if (Integer.valueOf(1).equals(comment.getIsDelete())) {
                    continue;
                }
                Long parentId = comment.getParentId();
                if (parentId != null && parentId > 0) {
                    childrenMap.computeIfAbsent(parentId, k -> new ArrayList<>()).add(comment.getId());
                }
            }
        }

        Set<Long> visited = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        visited.add(rootId);
        queue.add(rootId);

        while (!queue.isEmpty()) {
            Long currentId = queue.poll();
            List<Long> children = childrenMap.get(currentId);
            if (children == null) {
                continue;
            }
            for (Long childId : children) {
                if (visited.add(childId)) {
                    queue.add(childId);
                }
            }
        }
        return visited;
    }

    @Override
    public List<PostCommentVO> getCommentById(long postId) {
        if (postId <= 0) {
            return Collections.emptyList();
        }
        return postCommentMapper.getPostComment(postId);
    }

    @Override
    public boolean save(PostComment postComment) {
        ThrowUtils.throwIf(postComment == null || postComment.getPostId() == null || postComment.getPostId() <= 0,
                ErrorCode.PARAMS_ERROR, "帖子ID不合法");

        // 归一化顶级评论 parentId
        if (postComment.getParentId() != null && postComment.getParentId() <= 0) {
            postComment.setParentId(null);
        }

        // 校验目标帖子存在
        Post post = postService.getById(postComment.getPostId());
        ThrowUtils.throwIf(post == null, ErrorCode.NOT_FOUND_ERROR, "帖子不存在");

        // 校验父评论存在、未删除且属于同一帖子（防止跨帖回复或回复已删评论）
        PostComment parentComment = null;
        Long parentId = postComment.getParentId();
        if (parentId != null) {
            parentComment = getById(parentId);
            ThrowUtils.throwIf(parentComment == null || Integer.valueOf(1).equals(parentComment.getIsDelete()),
                    ErrorCode.NOT_FOUND_ERROR, "回复的评论不存在或已被删除");
            ThrowUtils.throwIf(!Objects.equals(postComment.getPostId(), parentComment.getPostId()),
                    ErrorCode.PARAMS_ERROR, "父评论不属于当前帖子");
        }

        boolean result = super.save(postComment);
        if (result) {
            sendCommentNotificationsSafely(postComment, post, parentComment);
        }
        return result;
    }

    private void sendCommentNotificationsSafely(PostComment postComment, Post post, PostComment parentComment) {
        if (messageEventPublisher == null || post == null) {
            return;
        }
        try {
            Long commentUserId = postComment.getUserId();
            Long postAuthorId = post.getUserId();
            Long parentId = postComment.getParentId();

            if (parentId == null) {
                // 顶级评论，通知帖子作者
                if (commentUserId != null && postAuthorId != null && !Objects.equals(commentUserId, postAuthorId)) {
                    messageEventPublisher.publishPostCommentEvent(
                            commentUserId, postAuthorId, post.getId(), post.getTitle(), postComment.getContent()
                    );
                }
            } else if (parentComment != null) {
                Long parentCommentUserId = parentComment.getUserId();
                // 通知被回复的用户
                if (commentUserId != null && parentCommentUserId != null
                        && !Objects.equals(commentUserId, parentCommentUserId)) {
                    messageEventPublisher.publishCommentReplyEvent(
                            commentUserId, parentCommentUserId, post.getId(), parentId, postComment.getContent()
                    );
                }
                // 子评论时也通知帖子作者（如果不是自己且不是已被通知的被回复用户）
                if (commentUserId != null && postAuthorId != null
                        && !Objects.equals(commentUserId, postAuthorId)
                        && !Objects.equals(postAuthorId, parentCommentUserId)) {
                    messageEventPublisher.publishPostCommentEvent(
                            commentUserId, postAuthorId, post.getId(), post.getTitle(), postComment.getContent()
                    );
                }
            }
        } catch (Exception e) {
            log.warn("发送帖子评论通知失败, postId={}, commentId={}", postComment.getPostId(), postComment.getId(), e);
        }
    }
}




