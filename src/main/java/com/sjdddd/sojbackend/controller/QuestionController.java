package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.annotation.AuthCheck;
import com.sjdddd.sojbackend.annotation.PermissionCheck;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.DeleteRequest;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.manager.RedisLimiterManager;
import com.sjdddd.sojbackend.model.dto.question.*;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitAddRequest;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitQueryRequest;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.*;
import com.sjdddd.sojbackend.service.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.transaction.annotation.Transactional;
import com.sjdddd.sojbackend.mapper.ProblemSetQuestionMapper;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.ObjectMapper;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * 题目接口
 */
@RestController
@RequestMapping("/question")
@Tag(name = "题目接口")
@Slf4j
@CrossOrigin
public class QuestionController {

    @Resource
    private QuestionService questionService;

    @Resource
    private UserService userService;

    @Resource
    private QuestionSubmitService questionSubmitService;

    @Resource
    private QuestionSolveService questionSolveService;

    @Resource
    private QuestionCommentService questionCommentService;

    @Resource
    private RedisLimiterManager redisLimiterManager;

    @Resource
    private RedisTemplate<String, Object> redisObjTemplate;

    @Resource
    private ObjectMapper objectMapper;

    @Resource
    private ProblemSetQuestionMapper problemSetQuestionMapper;

    private Question practiceQuestion(Long id) {
        Question question = questionService.getOne(PracticeQuestions.scope(new QueryWrapper<Question>()).eq("id", id));
        ThrowUtils.throwIf(question == null, ErrorCode.NOT_FOUND_ERROR);
        return question;
    }

    // region 增删改查

    @Operation(summary = "获取题目答案")
    @GetMapping("/getQuestionAnswer")
    public BaseResponse<String> getQuestionAnswer(Long questionId, HttpServletRequest request) {
        // 如果通过该题目后，才可获取题目答案
        Question question = practiceQuestion(questionId);
        // 以已持久化的 AC 为准，不信任历史手工写入的解题标记。
        long count = questionSubmitService.count(new QueryWrapper<QuestionSubmit>()
                .eq("questionId", questionId).eq("status", 2)
                .eq("userId", userService.getLoginUser(request).getId())
                .apply("JSON_UNQUOTE(JSON_EXTRACT(IF(JSON_VALID(judgeInfo), judgeInfo, '{}'), '$.message')) = {0}", "Accepted"));
        if (count <= 0) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无法查看答案，请先尝试解决该题目");
        }
        return ResultUtils.success(question.getAnswer());
    }

    /**
     * 创建（仅管理员）
     *
     * @param questionAddRequest
     * @param request
     * @return
     */
    @PostMapping("/add")
    @Operation(summary = "新增题目")
    @PermissionCheck(permissions = "question_manage:create", mustRole = UserConstant.ADMIN_ROLE)
    @CacheEvict(value = "questionPage", allEntries = true)
    public BaseResponse<Long> addQuestion(@RequestBody QuestionAddRequest questionAddRequest, HttpServletRequest request) {
        if (questionAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Question question = new Question();
        BeanUtils.copyProperties(questionAddRequest, question);
        List<String> tags = questionAddRequest.getTags();
        if (tags != null) {
            question.setTags(objectMapper.writeValueAsString(tags));
        }
        List<JudgeCase> judgeCase = questionAddRequest.getJudgeCase();
        if (judgeCase != null) {
            question.setJudgeCase(objectMapper.writeValueAsString(judgeCase));
        }

        JudgeConfig judgeConfig = questionAddRequest.getJudgeConfig();
        if (judgeConfig != null) {
            question.setJudgeConfig(objectMapper.writeValueAsString(judgeConfig));
        }

        questionService.validQuestion(question, true);
        User loginUser = userService.getLoginUser(request);
        question.setUserId(loginUser.getId());
        question.setFavourNum(0);
        question.setThumbNum(0);
        boolean result = questionService.save(question);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        long newQuestionId = question.getId();
        // 保存成功后，主动缓存进去（附带 30 分钟 TTL 防止内存泄漏）
        redisObjTemplate.opsForValue().set("question::" + newQuestionId, question, java.time.Duration.ofMinutes(30));
        return ResultUtils.success(newQuestionId);
    }

    /**
     * 删除（仅管理员）
     *
     * @param deleteRequest
     * @param request
     * @return
     */
    @PostMapping("/delete")
    @Operation(summary = "删除题目")
    @PermissionCheck(permissions = "question_manage:delete", mustRole = UserConstant.ADMIN_ROLE)
    @CacheEvict(value = {"question", "questionPage"}, allEntries = true)
    @Transactional
    public BaseResponse<Boolean> deleteQuestion(@RequestBody DeleteRequest deleteRequest, HttpServletRequest request) {
        if (deleteRequest == null || deleteRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User user = userService.getLoginUser(request);
        long id = deleteRequest.getId();
        // 判断是否存在
        Question oldQuestion = questionService.getById(id);
        ThrowUtils.throwIf(oldQuestion == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可删除
        if (!oldQuestion.getUserId().equals(user.getId()) && !userService.isAdmin(request)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        boolean b = questionService.removeById(id);
        ThrowUtils.throwIf(!b, ErrorCode.OPERATION_ERROR);
        // 清理关联提交记录与评论（当记录为 0 条时 remove 返回 false 属于正常情况，不应影响删除结果）
        questionSubmitService.remove(new QueryWrapper<QuestionSubmit>().eq("questionId", id));
        questionCommentService.remove(new QueryWrapper<QuestionComment>().eq("questionId", id));
        questionSolveService.remove(new QueryWrapper<QuestionSolve>().eq("questionId", id));
        problemSetQuestionMapper.delete(new QueryWrapper<ProblemSetQuestion>().eq("questionId", id));
        redisObjTemplate.delete("question::" + id);
        return ResultUtils.success(true);
    }

    /**
     * 更新（仅管理员）
     *
     * @param questionUpdateRequest
     * @return
     */
    @PostMapping("/update")
    @Operation(summary = "更新题目")
    @PermissionCheck(permissions = "question_manage:edit", mustRole = UserConstant.ADMIN_ROLE)
    @CacheEvict(value = {"question", "questionPage"}, allEntries = true)
    public BaseResponse<Boolean> updateQuestion(@RequestBody QuestionUpdateRequest questionUpdateRequest) {
        if (questionUpdateRequest == null || questionUpdateRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Question question = new Question();
        BeanUtils.copyProperties(questionUpdateRequest, question);
        List<String> tags = questionUpdateRequest.getTags();
        if (tags != null) {
            question.setTags(objectMapper.writeValueAsString(tags));
        }
        List<JudgeCase> judgeCase = questionUpdateRequest.getJudgeCase();
        if (judgeCase != null) {
            question.setJudgeCase(objectMapper.writeValueAsString(judgeCase));
        }

        JudgeConfig judgeConfig = questionUpdateRequest.getJudgeConfig();
        if (judgeConfig != null) {
            question.setJudgeConfig(objectMapper.writeValueAsString(judgeConfig));
        }
        // 参数校验
        questionService.validQuestion(question, false);
        long id = questionUpdateRequest.getId();
        // 判断是否存在
        Question oldQuestion = questionService.getById(id);
        ThrowUtils.throwIf(oldQuestion == null, ErrorCode.NOT_FOUND_ERROR);
        boolean result = questionService.updateById(question);
        if(result) {
            // 更新成功后，主动缓存进去（附带 30 分钟 TTL）
            redisObjTemplate.opsForValue().set("question::" + id, question, java.time.Duration.ofMinutes(30));
        } else {
            throw new BusinessException(ErrorCode.OPERATION_ERROR);
        }
        return ResultUtils.success(result);
    }

    /**
     * 根据 id 获取 脱敏
     *
     * @param id
     * @return
     */
    @GetMapping("/get/vo")
    @Operation(summary = "根据id获取题目详情(脱敏)")
    public BaseResponse<QuestionVO> getQuestionVOById(long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        return ResultUtils.success(questionService.getQuestionVO(practiceQuestion(id), request));
    }

    /**
     * 根据 id 获取
     *
     * @param id
     * @return
     */
    @GetMapping("/get")
    @Operation(summary = "根据id获取题目详情")
    @PermissionCheck(permissions = "question_manage:view")
    public BaseResponse<Question> getQuestionById(long id, HttpServletRequest request) {
        if (id <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Question question = questionService.getById(id);
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        // 仅本人或管理员可查看
        if (!question.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        return ResultUtils.success(question);
    }

    /**
     * 分页获取列表（封装类）
     *
     * @param questionQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/list/page/vo")
    @Operation(summary = "分页获取题目列表")
    public BaseResponse<Page<QuestionVO>> listQuestionVOByPage(@RequestBody QuestionQueryRequest questionQueryRequest,
                                                               HttpServletRequest request) {
        long current = questionQueryRequest.getCurrent();
        long size = questionQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        // Public clients cannot change visibility or search hidden answers.
        questionQueryRequest.setIsPublic(1);
        questionQueryRequest.setContestOnly(0);
        questionQueryRequest.setAnswer(null);
        Page<QuestionVO> voPage = questionService.getQuestionVOPage(current, size,
                PracticeQuestions.scope(questionService.getQueryWrapper(questionQueryRequest)), request);
        return ResultUtils.success(voPage);
    }



    /**
     * 获取所有题目（仅管理员）
     */
    @GetMapping("/getAll")
    @Operation(summary = "获取所有题目")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<List<Question>> getAll() {
        return ResultUtils.success(questionService.list());
    }

    /**
     * 根据标题或者题目内容模糊查询（仅管理员）
     */
    @GetMapping("/getByTitleOrContent")
    @Operation(summary = "根据标题或者题目内容模糊查询")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<List<Question>> getByTitleOrContent(String titleOrContent) {
        return ResultUtils.success(questionService.getByTitleOrContent(titleOrContent));
    }

    /**
     * 分页获取当前用户创建的资源列表
     *
     * @param questionQueryRequest
     * @param request
     * @return
     */
    @PostMapping("/my/list/page/vo")
    @Operation(summary = "获取当前用户题目列表")
    public BaseResponse<Page<QuestionVO>> listMyQuestionVOByPage(@RequestBody QuestionQueryRequest questionQueryRequest,
                                                                 HttpServletRequest request) {
        if (questionQueryRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        User loginUser = userService.getLoginUser(request);
        questionQueryRequest.setUserId(loginUser.getId());
        long current = questionQueryRequest.getCurrent();
        long size = questionQueryRequest.getPageSize();
        // 限制爬虫
        ThrowUtils.throwIf(size > 20, ErrorCode.PARAMS_ERROR);
        Page<Question> questionPage = questionService.page(new Page<>(current, size),
                questionService.getQueryWrapper(questionQueryRequest));
        return ResultUtils.success(questionService.getQuestionVOPage(questionPage, request));
    }

    @Operation(summary = "分页获取题目列表（仅管理员）")
    @PostMapping("/list/page")
    @PermissionCheck(permissions = "question_manage:view", mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<Question>> listQuestionByPage(@RequestBody QuestionQueryRequest questionQueryRequest,
                                                           HttpServletRequest request) {
        long current = questionQueryRequest.getCurrent();
        long size = questionQueryRequest.getPageSize();
        Page<Question> questionPage = questionService.page(new Page<>(current, size),
                questionService.getQueryWrapper(questionQueryRequest));
        return ResultUtils.success(questionPage);
    }

    // endregion

    /**
     * 编辑（用户）
     *
     * @param questionEditRequest
     * @param request
     * @return
     */
    @Deprecated
    @PostMapping("/edit")
    @Operation(summary = "编辑题目（用户）")
    public BaseResponse<Boolean> editQuestion(@RequestBody QuestionEditRequest questionEditRequest, HttpServletRequest request) {
        if (questionEditRequest == null || questionEditRequest.getId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        Question question = new Question();
        BeanUtils.copyProperties(questionEditRequest, question);
        List<String> tags = questionEditRequest.getTags();
        if (tags != null) {
            question.setTags(objectMapper.writeValueAsString(tags));
        }
        List<JudgeCase> judgeCase = questionEditRequest.getJudgeCase();
        if (judgeCase != null) {
            question.setJudgeCase(objectMapper.writeValueAsString(judgeCase));
        }

        JudgeConfig judgeConfig = questionEditRequest.getJudgeConfig();
        if (judgeConfig != null) {
            question.setJudgeConfig(objectMapper.writeValueAsString(judgeConfig));
        }

        // 参数校验
        questionService.validQuestion(question, false);
        User loginUser = userService.getLoginUser(request);
        long id = questionEditRequest.getId();
        // 判断是否存在
        Question oldQuestion = questionService.getById(id);
        ThrowUtils.throwIf(oldQuestion == null, ErrorCode.NOT_FOUND_ERROR);
        // 仅本人或管理员可编辑
        if (!oldQuestion.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
        boolean result = questionService.updateById(question);
        return ResultUtils.success(result);
    }

    /**
     * 提交题目
     *
     * @param questionSubmitAddRequest
     * @param request
     * @return 提交记录id
     */
    @PostMapping("/question_submit/do")
    @Operation(summary = "提交题目")
    public BaseResponse doQuestionSubmit(@RequestBody QuestionSubmitAddRequest questionSubmitAddRequest,
                                         HttpServletRequest request) {
        if (questionSubmitAddRequest == null || questionSubmitAddRequest.getQuestionId() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        // 登录才能提交
        final User loginUser = userService.getLoginUser(request);
        // 限流
        boolean rateLimit = redisLimiterManager.doRateLimit(loginUser.getId().toString());
        if (!rateLimit) {
            return ResultUtils.error(ErrorCode.TOO_MANY_REQUEST, "提交过于频繁,请稍后重试");
        }
        long questionSubmitId = questionSubmitService.doQuestionSubmit(questionSubmitAddRequest, loginUser);
        return ResultUtils.success(questionSubmitId);
    }


    /**
     * 分页获取题目提交列表
     *
     * @param questionSubmitQueryRequest
     * @return
     */
    @PostMapping("/question_submit/list/page")
    @Operation(summary = "分页获取题目提交列表")
    public BaseResponse<Page<QuestionSubmitVO>> listQuestionSubmitByPage(@RequestBody QuestionSubmitQueryRequest questionSubmitQueryRequest,
                                                                         HttpServletRequest request) {
        long current = questionSubmitQueryRequest.getCurrent();
        long size = questionSubmitQueryRequest.getPageSize();

        // 原始信息
        Page<QuestionSubmit> questionSum = questionSubmitService.page(new Page<>(current, size),
                questionSubmitService.getQueryWrapper(questionSubmitQueryRequest));
        final User loginUser = userService.getLoginUser(request);
        // 返回脱敏信息
        return ResultUtils.success(questionSubmitService.getQuestionSubmitVOPage(questionSum, loginUser));
    }

    /**
     * 获取用户已经解决的题目
     */
    @GetMapping("/getQuestionSolve")
    @Operation(summary = "获取用户已经解决的题目")
    public BaseResponse<List<QuestionSolve>> getQuestionSolve(HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR);
        }
        List<QuestionSolve> questionSolves = questionSolveService.list(new QueryWrapper<QuestionSolve>().eq("userId", loginUser.getId())
                .inSql("questionId", PracticeQuestions.IDS));
        return ResultUtils.success(questionSolves);
    }

    /**
     * 自测题目
     *
     * @param questionRunRequest
     * @param request
     * @return 提交记录id
     */
    @PostMapping("/question_submit/run")
    @Operation(summary = "运行题目自测")
    public BaseResponse<QuestionRunResultVO> runQuestionSubmit(@RequestBody QuestionRunRequest questionRunRequest,
                                                               HttpServletRequest request) {
        if (questionRunRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        // 登录才能提交
        final User loginUser = userService.getLoginUser(request);
        QuestionRunResultVO questionRunResultVO = questionSubmitService.runQuestionSubmit(questionRunRequest, loginUser);
        return ResultUtils.success(questionRunResultVO);
    }


    /**
     * 获取题目评论
     */
    @GetMapping("/getQuestionComment")
    @Operation(summary = "获取题目评论")
    public BaseResponse<List<QuestionCommentVO>> getQuestionComment(Long questionId) {
        practiceQuestion(questionId);
        return ResultUtils.success(questionService.getQuestionComment(questionId));
    }

    /**
     * 新增题目评论
     */
    @PostMapping("/addQuestionComment")
    @Operation(summary = "新增题目评论")
    public BaseResponse<Long> addQuestionComment(@RequestBody QuestionCommentAddRequest questionCommentAddRequest, HttpServletRequest request) {
        if (questionCommentAddRequest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }
        QuestionComment questionComment = new QuestionComment();
        BeanUtils.copyProperties(questionCommentAddRequest, questionComment);

        practiceQuestion(questionComment.getQuestionId());
        questionCommentService.validComment(questionComment, true);
        User loginUser = userService.getLoginUser(request);
        questionComment.setUserId(loginUser.getId());

        boolean result = questionCommentService.save(questionComment);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR);
        long newCommentId = questionComment.getId();
        return ResultUtils.success(newCommentId);
    }

}
