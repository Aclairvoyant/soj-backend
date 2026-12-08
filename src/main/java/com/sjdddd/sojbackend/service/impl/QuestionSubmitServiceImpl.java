package com.sjdddd.sojbackend.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.CommonConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.judge.JudgeService;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBox;
import com.sjdddd.sojbackend.judge.codesandbox.CodeSandBoxFactory;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeRequest;
import com.sjdddd.sojbackend.judge.codesandbox.model.ExecuteCodeResponse;
import com.sjdddd.sojbackend.mapper.QuestionSubmitMapper;
import com.sjdddd.sojbackend.judge.codesandbox.model.JudgeInfo;
import com.sjdddd.sojbackend.model.dto.question.QuestionRunRequest;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitAddRequest;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitAnalysisRequest;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitQueryRequest;
import com.sjdddd.sojbackend.model.entity.Question;
import com.sjdddd.sojbackend.model.entity.QuestionSubmit;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.ExecuteCodeStatusEnum;
import com.sjdddd.sojbackend.model.enums.JudgeInfoMessageEnum;
import com.sjdddd.sojbackend.model.enums.QuestionSubmitLanguageEnum;
import com.sjdddd.sojbackend.model.enums.QuestionSubmitStatusEnum;
import com.sjdddd.sojbackend.model.vo.*;
import com.sjdddd.sojbackend.mq.CodeMqProducer;
import com.sjdddd.sojbackend.service.QuestionService;
import com.sjdddd.sojbackend.service.QuestionSubmitService;
import com.sjdddd.sojbackend.service.UserService;
import com.sjdddd.sojbackend.utils.SqlUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import com.sjdddd.sojbackend.service.PracticeQuestions;
import java.util.Map;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.sjdddd.sojbackend.constant.MqConstant.CODE_EXCHANGE_NAME;
import static com.sjdddd.sojbackend.constant.MqConstant.CODE_ROUTING_KEY;

/**
* @author K
* @description 针对表【question_submit(题目提交)】的数据库操作Service实现
* @createDate 2024-03-03 15:41:23
*/
@Service
@Slf4j
public class QuestionSubmitServiceImpl extends ServiceImpl<QuestionSubmitMapper, QuestionSubmit>
    implements QuestionSubmitService{

    @Value("${codesandbox.type:example}")
    private String type;

    @Value("${distributed.judge.enabled:false}")
    private boolean distributedJudgeEnabled;
    @Resource private com.sjdddd.sojbackend.judge.JudgeTaskLifecycle taskLifecycle;

    @Resource
    private QuestionService questionService;

    @Resource
    private UserService userService;

    @Resource
    @Lazy
    private JudgeService judgeService;

    @Resource
    private CodeMqProducer codeMqProducer;

    @Resource
    private RabbitTemplate rabbitTemplate;

    /**
     * 提交题目
     *
     * @param questionSubmitAddRequest
     * @param loginUser
     * @return
     */
    @Override
    public long doQuestionSubmit(QuestionSubmitAddRequest questionSubmitAddRequest, User loginUser) {
        long questionId = questionSubmitAddRequest.getQuestionId();

        // 判断编程语言是否合法
        String language = questionSubmitAddRequest.getLanguage();
        QuestionSubmitLanguageEnum languageEnum = QuestionSubmitLanguageEnum.getEnumByValue(language);
        if (languageEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "编程语言不合法");
        }

        // 判断实体是否存在，根据类别获取实体
        Question question = questionService.getOne(PracticeQuestions.scope(new QueryWrapper<Question>()).eq("id", questionId));
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR);
        }
        // 是否已提交题目
        long userId = loginUser.getId();

        QuestionSubmit questionSubmit = new QuestionSubmit();
        questionSubmit.setUserId(userId);
        questionSubmit.setQuestionId(questionId);
        questionSubmit.setCode(questionSubmitAddRequest.getCode());
        questionSubmit.setLanguage(questionSubmitAddRequest.getLanguage());
        questionSubmit.setStatus(QuestionSubmitStatusEnum.WAITING.getValue());
        questionSubmit.setJudgeInfo("{}");

        boolean save = this.save(questionSubmit);
        if (!save) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "数据插入失败");
        }

        Long questionSubmitId = questionSubmit.getId();

        // 更新题目提交次数
        questionService.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<Question>()
                .eq("id",questionId).setSql("submitNum = IFNULL(submitNum, 0) + 1"));
        taskLifecycle.enqueue(questionSubmitId, language, false);

        // 执行判题服务
//        CompletableFuture.runAsync(() -> judgeService.doJudge(questionSubmitId));

        // 生产者发送消息
        try {codeMqProducer.sendMessage(CODE_EXCHANGE_NAME, CODE_ROUTING_KEY, String.valueOf(questionSubmitId));}
        catch (RuntimeException e) {
            this.update(new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<QuestionSubmit>().eq("id",questionSubmitId)
                    .set("status",3).set("judgeInfo","{\"message\":\"System Error\"}"));
            taskLifecycle.failQueued(questionSubmitId, "判题消息发布失败");
            throw e;
        }

        // ========== 新增：发送代码分析消息到推荐服务 ==========
        QuestionSubmitAnalysisRequest analysisMessage = new QuestionSubmitAnalysisRequest(
                questionSubmitId,
                userId,
                questionId,
                questionSubmitAddRequest.getCode(),
                questionSubmitAddRequest.getLanguage()
        );

        try { rabbitTemplate.convertAndSend(
                "recommendExchange",  // 推荐服务交换机名称
                "analysis.task",
                analysisMessage
        ); } catch (Exception e) {log.warn("代码分析消息投递失败: {}",questionSubmitId,e);}

        return questionSubmitId;
    }

    @Override
    public BaseResponse<PersonalDataVO> getPersonalData(User loginUser) {
        return null;
    }

    /**
     * 获取查询包装类
     *
     * @param questionSubmitQueryRequest
     * @return
     */
    @Override
    public QueryWrapper<QuestionSubmit> getQueryWrapper(QuestionSubmitQueryRequest questionSubmitQueryRequest) {
        QueryWrapper<QuestionSubmit> queryWrapper = new QueryWrapper<>();
        queryWrapper.inSql("questionId", PracticeQuestions.IDS);
        if (questionSubmitQueryRequest == null) {
            return queryWrapper;
        }

        String language = questionSubmitQueryRequest.getLanguage();
        Integer status = questionSubmitQueryRequest.getStatus();
        Long questionId = questionSubmitQueryRequest.getQuestionId();
        Long userId = questionSubmitQueryRequest.getUserId();

        // 拼接查询语句
        if (StringUtils.isNotBlank(language)) {
            queryWrapper.eq("language", language.trim().toLowerCase(Locale.ROOT));
        }
        queryWrapper.eq(userId != null, "userId", userId);
        queryWrapper.eq(questionId != null, "questionId", questionId);
        queryWrapper.eq(questionSubmitQueryRequest.getId() != null, "id", questionSubmitQueryRequest.getId());
        if (StringUtils.isNotBlank(questionSubmitQueryRequest.getQuestionTitle())) {
            queryWrapper.apply("questionId IN (SELECT id FROM question WHERE title LIKE {0})",
                    "%" + questionSubmitQueryRequest.getQuestionTitle().trim() + "%");
        }
        queryWrapper.eq(status != null, "status", status);

        String sortField = questionSubmitQueryRequest.getSortField();
        String sortOrder = questionSubmitQueryRequest.getSortOrder();

        queryWrapper.orderBy(SqlUtils.validSortField(sortField), CommonConstant.SORT_ORDER_ASC.equals(sortOrder),
                sortField);
        return queryWrapper;
    }

    @Override
    public QuestionSubmitVO getQuestionSubmitVO(QuestionSubmit questionSubmit, User loginUser) {
        QuestionSubmitVO questionSubmitVO = QuestionSubmitVO.objToVo(questionSubmit);

        // 获取当前登录用户
        Long userId = loginUser.getId();

        // 非本人提交的代码 或者 也不是管理员
        if (!Objects.equals(userId, questionSubmit.getUserId()) && !userService.isAdmin(loginUser)) {
//            log.error("非本人提交的代码 或者 也不是管理员" + "loginUser:" + userId + " " + "提交的：" + questionSubmit.getUserId());
            questionSubmitVO.setCode("非本人提交的代码,无法查看");
        }
        return questionSubmitVO;
    }

    @Override
    public Page<QuestionSubmitVO> getQuestionSubmitVOPage(Page<QuestionSubmit> questionSubmitPage, User loginUser) {
        Page<QuestionSubmitVO> result = new Page<>(questionSubmitPage.getCurrent(), questionSubmitPage.getSize(), questionSubmitPage.getTotal());
        List<QuestionSubmit> rows = questionSubmitPage.getRecords();
        if (rows.isEmpty()) return result;
        Map<Long, User> authors = userService.listByIds(rows.stream().map(QuestionSubmit::getUserId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(User::getId, u -> u));
        Map<Long, Question> questions = questionService.list(PracticeQuestions.scope(new QueryWrapper<Question>())
                        .in("id", rows.stream().map(QuestionSubmit::getQuestionId).collect(Collectors.toSet())))
                .stream().collect(Collectors.toMap(Question::getId, q -> q));
        result.setRecords(rows.stream().map(row -> {
            QuestionSubmitVO vo = getQuestionSubmitVO(row, loginUser);
            vo.setUserVO(userService.getUserVO(authors.get(row.getUserId())));
            vo.setQuestionVO(QuestionVO.objToVo(questions.get(row.getQuestionId())));
            return vo;
        }).toList());
        return result;
    }

    @Override
    public QuestionRunResultVO runQuestionSubmit(QuestionRunRequest questionRunRequest, User loginUser) {
        if (questionRunRequest == null || StringUtils.isBlank(questionRunRequest.getCode()) ||
                QuestionSubmitLanguageEnum.getEnumByValue(questionRunRequest.getLanguage()) == null)
            throw new BusinessException(ErrorCode.PARAMS_ERROR,"代码或语言不合法");
        String code = questionRunRequest.getCode();
        String language = questionRunRequest.getLanguage();
        List<String> inputList = Collections.singletonList(questionRunRequest.getInput());
        List<String> outputList = Collections.singletonList(questionRunRequest.getOutput());

        CodeSandBox codeSandbox = CodeSandBoxFactory.newInstance(distributedJudgeEnabled ? ("distributed-pure".equals(type) ? type : "distributed") : type);
        ExecuteCodeRequest executeCodeRequest = ExecuteCodeRequest.builder()
                .code(code)
                .language(language)
                .inputList(inputList)
                .build();
        ExecuteCodeResponse response = codeSandbox.executeCode(executeCodeRequest);

        List<String> output = null;
        QuestionRunResultVO questionRunResultVO = new QuestionRunResultVO();
        if (response != null && QuestionSubmitStatusEnum.SUCCESS.getValue().equals(response.getStatus())) {
            output = response.getOutputList() == null ? Collections.emptyList() : response.getOutputList();
            questionRunResultVO.setMessage(JudgeInfoMessageEnum.SUCCESS.getText());
            questionRunResultVO.setOutput(JSONUtil.toJsonStr(output));
        } else {
            questionRunResultVO.setMessage(response == null ? "沙箱返回空结果" : response.getMessage());
        }

        return questionRunResultVO;
    }

}




