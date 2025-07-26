package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.constant.CommonConstant;
import com.sjdddd.sojbackend.constant.ContestConstant;
import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.exception.ThrowUtils;
import com.sjdddd.sojbackend.mapper.ContestMapper;
import com.sjdddd.sojbackend.model.dto.contest.ContestQueryRequest;
import com.sjdddd.sojbackend.model.entity.Contest;
import com.sjdddd.sojbackend.model.entity.ContestQuestion;
import com.sjdddd.sojbackend.model.entity.ContestRegistration;
import com.sjdddd.sojbackend.model.entity.User;
import com.sjdddd.sojbackend.model.enums.ContestStatusEnum;
import com.sjdddd.sojbackend.model.enums.ContestTypeEnum;
import com.sjdddd.sojbackend.model.vo.contest.ContestQuestionVO;
import com.sjdddd.sojbackend.model.vo.contest.ContestVO;
import com.sjdddd.sojbackend.model.vo.UserVO;
import com.sjdddd.sojbackend.service.ContestQuestionService;
import com.sjdddd.sojbackend.service.ContestRegistrationService;
import com.sjdddd.sojbackend.service.ContestService;
import com.sjdddd.sojbackend.service.UserService;
import com.sjdddd.sojbackend.utils.SqlUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 比赛服务实现
 */
@Service
@Slf4j
public class ContestServiceImpl extends ServiceImpl<ContestMapper, Contest> implements ContestService {

    /**
     * 盐值，混淆密码
     */
    private static final String SALT = "SOJContestSalt";

    @Resource
    private UserService userService;

    @Resource
    private ContestQuestionService contestQuestionService;

    @Resource
    @Lazy
    private ContestRegistrationService contestRegistrationService;

    @Override
    public void validContest(Contest contest, boolean add) {
        if (contest == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR);
        }

        String title = contest.getTitle();
        String description = contest.getDescription();
        Integer contestType = contest.getType();
        Date startTime = contest.getStartTime();
        Date endTime = contest.getEndTime();

        // 创建时，参数不能为空
        if (add) {
            ThrowUtils.throwIf(StringUtils.isAnyBlank(title), ErrorCode.PARAMS_ERROR, "比赛标题不能为空");
            ThrowUtils.throwIf(contestType == null, ErrorCode.PARAMS_ERROR, "比赛类型不能为空");
            ThrowUtils.throwIf(startTime == null, ErrorCode.PARAMS_ERROR, "比赛开始时间不能为空");
            ThrowUtils.throwIf(endTime == null, ErrorCode.PARAMS_ERROR, "比赛结束时间不能为空");
        }

        // 有参数则校验
        if (StringUtils.isNotBlank(title) && title.length() > 100) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "比赛标题过长");
        }
        if (StringUtils.isNotBlank(description) && description.length() > 5000) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "比赛描述过长");
        }
        if (contestType != null && ContestTypeEnum.getByCode(contestType) == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "比赛类型不存在");
        }

        // 校验时间
        if (startTime != null && endTime != null) {
            if (endTime.before(startTime)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "比赛结束时间不能早于开始时间");
            }
            long duration = endTime.getTime() - startTime.getTime();
            long durationMinutes = duration / 60000;
            if (durationMinutes < ContestConstant.MIN_CONTEST_DURATION) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "比赛时长不能少于30分钟");
            }
            if (durationMinutes > ContestConstant.MAX_CONTEST_DURATION) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "比赛时长不能超过300分钟");
            }
        }

        // 校验其他参数
        if (contest.getMaxParticipants() != null && contest.getMaxParticipants() <= 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "最大参赛人数必须大于0");
        }
        if (contest.getPenaltyTime() != null && contest.getPenaltyTime() < 0) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "罚时时间不能为负数");
        }
    }

    @Override
    public QueryWrapper<Contest> getQueryWrapper(ContestQueryRequest contestQueryRequest) {
        QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
        if (contestQueryRequest == null) {
            return queryWrapper;
        }

        String sortField = contestQueryRequest.getSortField();
        String sortOrder = contestQueryRequest.getSortOrder();
        Long id = contestQueryRequest.getId();
        String title = contestQueryRequest.getTitle();
        Integer contestType = contestQueryRequest.getType();
        Integer status = contestQueryRequest.getStatus();
        Integer isPublic = contestQueryRequest.getIsPublic();
        Long creatorId = contestQueryRequest.getCreatorId();
        Date startTimeFrom = contestQueryRequest.getStartTimeFrom();
        Date startTimeTo = contestQueryRequest.getStartTimeTo();
        Integer allowVirtual = contestQueryRequest.getAllowVirtual();

        // 拼接查询条件
        queryWrapper.eq(ObjectUtils.isNotEmpty(id), "id", id);
        queryWrapper.like(StringUtils.isNotBlank(title), "title", title);
        queryWrapper.eq(ObjectUtils.isNotEmpty(contestType), "type", contestType);
        queryWrapper.eq(ObjectUtils.isNotEmpty(status), "status", status);
        queryWrapper.eq(ObjectUtils.isNotEmpty(isPublic), "isPublic", isPublic);
        queryWrapper.eq(ObjectUtils.isNotEmpty(creatorId), "creatorId", creatorId);
        queryWrapper.ge(ObjectUtils.isNotEmpty(startTimeFrom), "startTime", startTimeFrom);
        queryWrapper.le(ObjectUtils.isNotEmpty(startTimeTo), "startTime", startTimeTo);
        queryWrapper.eq(ObjectUtils.isNotEmpty(allowVirtual), "allowVirtual", allowVirtual);
        queryWrapper.eq("isDelete", false);
        queryWrapper.orderBy(SqlUtils.validSortField(sortField), sortOrder.equals(CommonConstant.SORT_ORDER_ASC), sortField);

        return queryWrapper;
    }

    @Override
    public ContestVO getContestVO(Contest contest, HttpServletRequest request) {
        ContestVO contestVO = new ContestVO();
        BeanUtils.copyProperties(contest, contestVO);

        // 手动设置字段名不匹配的属性
        contestVO.setContestType(contest.getType());

        // 1. 关联查询用户信息
        Long creatorId = contest.getCreatorId();
        User creator = null;
        if (creatorId != null && creatorId > 0) {
            creator = userService.getById(creatorId);
        }
        UserVO creatorVO = userService.getUserVO(creator);
        contestVO.setCreator(creatorVO);

        // 2. 设置赛制类型名称
        ContestTypeEnum contestTypeEnum = ContestTypeEnum.getByCode(contest.getType());
        if (contestTypeEnum != null) {
            contestVO.setContestTypeName(contestTypeEnum.getName());
        }

        // 3. 设置比赛状态
        ContestStatusEnum statusEnum = ContestStatusEnum.getStatusByTime(contest.getStartTime(), contest.getEndTime());
        contestVO.setStatus(statusEnum.getCode());
        contestVO.setStatusName(statusEnum.getName());

        // 4. 获取参赛人数
        int participantCount = contestRegistrationService.getParticipantCount(contest.getId());
        contestVO.setParticipantCount(participantCount);

        // 5. 检查当前用户状态
        User loginUser = userService.getLoginUser(request);
        if (loginUser != null) {
            // 检查是否已报名
            boolean isRegistered = contestRegistrationService.isRegistered(contest.getId(), loginUser.getId());
            contestVO.setIsRegistered(isRegistered);

            // 检查是否可以报名
            boolean canRegister = canRegisterContest(contest, loginUser.getId());
            contestVO.setCanRegister(canRegister);

            // 检查是否可以开始虚拟参赛
            boolean canStartVirtual = canStartVirtualContest(contest, loginUser.getId());
            contestVO.setCanStartVirtual(canStartVirtual);
        }

        return contestVO;
    }

    @Override
    public Page<ContestVO> getContestVOPage(Page<Contest> contestPage, HttpServletRequest request) {
        List<Contest> contestList = contestPage.getRecords();
        Page<ContestVO> contestVOPage = new Page<>(contestPage.getCurrent(), contestPage.getSize(), contestPage.getTotal());
        if (contestList.isEmpty()) {
            return contestVOPage;
        }

        // 1. 关联查询用户信息
        List<Long> creatorIdList = contestList.stream()
                .map(Contest::getCreatorId)
                .collect(Collectors.toList());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(creatorIdList).stream()
                .collect(Collectors.groupingBy(User::getId));

        // 2. 关联查询比赛题目信息
        List<Long> contestIdList = contestList.stream()
                .map(Contest::getId)
                .collect(Collectors.toList());
        Map<Long, List<ContestQuestion>> contestQuestionMap = contestQuestionService.getQuestionsByContestIds(contestIdList);

        // 3. 填充信息
        List<ContestVO> contestVOList = contestList.stream().map(contest -> {
            ContestVO contestVO = new ContestVO();
            BeanUtils.copyProperties(contest, contestVO);

            // 手动设置字段名不匹配的属性
            contestVO.setContestType(contest.getType());

            Long creatorId = contest.getCreatorId();
            User creator = null;
            if (userIdUserListMap.containsKey(creatorId)) {
                creator = userIdUserListMap.get(creatorId).get(0);
            }
            contestVO.setCreator(userService.getUserVO(creator));

            // 设置赛制类型名称
            ContestTypeEnum contestTypeEnum = ContestTypeEnum.getByCode(contest.getType());
            if (contestTypeEnum != null) {
                contestVO.setContestTypeName(contestTypeEnum.getName());
            }

            // 设置比赛状态
            ContestStatusEnum statusEnum = ContestStatusEnum.getStatusByTime(contest.getStartTime(), contest.getEndTime());
            contestVO.setStatus(statusEnum.getCode());
            contestVO.setStatusName(statusEnum.getName());

            // 获取参赛人数
            int participantCount = contestRegistrationService.getParticipantCount(contest.getId());
            contestVO.setParticipantCount(participantCount);

            // 设置比赛题目
            List<ContestQuestion> contestQuestions = contestQuestionMap.get(contest.getId());
            if (contestQuestions != null) {
                contestVO.setQuestions(contestQuestionService.getContestQuestionVOList(contestQuestions));
            }

            // 设置用户状态信息
            if (request != null) {
                User loginUser = userService.getLoginUser(request);
                if (loginUser != null) {
                    // 检查是否已报名
                    boolean isRegistered = contestRegistrationService.isRegistered(contest.getId(), loginUser.getId());
                    contestVO.setIsRegistered(isRegistered);

                    // 检查是否可以报名
                    boolean canRegister = canRegisterContest(contest, loginUser.getId());
                    contestVO.setCanRegister(canRegister);

                    // 检查是否可以开始虚拟参赛
                    boolean canStartVirtual = canStartVirtualContest(contest, loginUser.getId());
                    contestVO.setCanStartVirtual(canStartVirtual);
                }
            }

            return contestVO;
        }).collect(Collectors.toList());

        contestVOPage.setRecords(contestVOList);
        return contestVOPage;
    }

    @Override
    public List<ContestVO> getContestVOList(List<Contest> contestList, HttpServletRequest request) {
        if (contestList.isEmpty()) {
            return new ArrayList<>();
        }

        // 1. 关联查询用户信息
        List<Long> creatorIdList = contestList.stream()
                .map(Contest::getCreatorId)
                .collect(Collectors.toList());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(creatorIdList).stream()
                .collect(Collectors.groupingBy(User::getId));

        // 2. 填充信息
        return contestList.stream().map(contest -> {
            ContestVO contestVO = new ContestVO();
            BeanUtils.copyProperties(contest, contestVO);

            // 手动设置字段名不匹配的属性
            contestVO.setContestType(contest.getType());

            Long creatorId = contest.getCreatorId();
            User creator = null;
            if (userIdUserListMap.containsKey(creatorId)) {
                creator = userIdUserListMap.get(creatorId).get(0);
            }
            contestVO.setCreator(userService.getUserVO(creator));

            // 设置赛制类型名称
            ContestTypeEnum contestTypeEnum = ContestTypeEnum.getByCode(contest.getType());
            if (contestTypeEnum != null) {
                contestVO.setContestTypeName(contestTypeEnum.getName());
            }

            // 设置比赛状态
            ContestStatusEnum statusEnum = ContestStatusEnum.getStatusByTime(contest.getStartTime(), contest.getEndTime());
            contestVO.setStatus(statusEnum.getCode());
            contestVO.setStatusName(statusEnum.getName());

            // 获取参赛人数
            int participantCount = contestRegistrationService.getParticipantCount(contest.getId());
            contestVO.setParticipantCount(participantCount);

            // 设置用户状态信息
            if (request != null) {
                User loginUser = userService.getLoginUser(request);
                if (loginUser != null) {
                    // 检查是否已报名
                    boolean isRegistered = contestRegistrationService.isRegistered(contest.getId(), loginUser.getId());
                    contestVO.setIsRegistered(isRegistered);

                    // 检查是否可以报名
                    boolean canRegister = canRegisterContest(contest, loginUser.getId());
                    contestVO.setCanRegister(canRegister);

                    // 检查是否可以开始虚拟参赛
                    boolean canStartVirtual = canStartVirtualContest(contest, loginUser.getId());
                    contestVO.setCanStartVirtual(canStartVirtual);
                }
            }

            return contestVO;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Long createContest(Contest contest, List<Long> questionIds, List<Integer> questionScores) {
        // 1. 校验参数
        ThrowUtils.throwIf(contest == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(questionIds == null || questionIds.isEmpty(), ErrorCode.PARAMS_ERROR, "比赛题目不能为空");

        // 2. 校验比赛信息
        validContest(contest, true);

        // 3. 加密密码（如果是私有比赛且有密码）
        if (contest.getIsPublic() == ContestConstant.CONTEST_PRIVATE && StringUtils.isNotBlank(contest.getPassword())) {
            String encryptPassword = DigestUtils.md5DigestAsHex((SALT + contest.getPassword()).getBytes());
            contest.setPassword(encryptPassword);
        }

        // 4. 设置ACM赛制默认罚时
        if (contest.getType() != null && contest.getType().equals(ContestConstant.TYPE_ACM)) {
            if (contest.getPenaltyTime() == null) {
                // ACM赛制默认20分钟罚时
                contest.setPenaltyTime(ContestConstant.DEFAULT_PENALTY_TIME);
            }
        }

        // 4. 保存比赛
        boolean result = this.save(contest);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "创建比赛失败");

        // 5. 保存比赛题目
        List<ContestQuestion> contestQuestions = new ArrayList<>();
        for (int i = 0; i < questionIds.size(); i++) {
            ContestQuestion contestQuestion = new ContestQuestion();
            contestQuestion.setContestId(contest.getId());
            contestQuestion.setQuestionId(questionIds.get(i));
            contestQuestion.setSortOrder(i + 1);
            if (questionScores != null && i < questionScores.size()) {
                contestQuestion.setScore(questionScores.get(i));
            } else {
                contestQuestion.setScore(ContestConstant.FULL_SCORE);
            }
            contestQuestions.add(contestQuestion);
        }

        boolean saveQuestions = contestQuestionService.saveBatch(contestQuestions);
        ThrowUtils.throwIf(!saveQuestions, ErrorCode.OPERATION_ERROR, "保存比赛题目失败");

        return contest.getId();
    }

    @Override
    @Transactional
    public boolean updateContest(Contest contest, List<Long> questionIds, List<Integer> questionScores) {
        // 1. 校验参数
        ThrowUtils.throwIf(contest == null, ErrorCode.PARAMS_ERROR);
        ThrowUtils.throwIf(contest.getId() == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 2. 校验比赛信息
        validContest(contest, false);

        // 3. 加密密码（如果是私有比赛且有新密码）
        if (contest.getIsPublic() == ContestConstant.CONTEST_PRIVATE && StringUtils.isNotBlank(contest.getPassword())) {
            String encryptPassword = DigestUtils.md5DigestAsHex((SALT + contest.getPassword()).getBytes());
            contest.setPassword(encryptPassword);
        }

        // 4. 设置ACM赛制默认罚时
        if (contest.getType() != null && contest.getType().equals(ContestConstant.TYPE_ACM)) {
            if (contest.getPenaltyTime() == null) {
                // ACM赛制默认20分钟罚时
                contest.setPenaltyTime(ContestConstant.DEFAULT_PENALTY_TIME);
            }
        }

        // 4. 更新比赛
        boolean result = this.updateById(contest);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "更新比赛失败");

        // 5. 更新比赛题目
        if (questionIds != null && !questionIds.isEmpty()) {
            // 删除原有题目
            contestQuestionService.removeByContestId(contest.getId());

            // 添加新题目
            List<ContestQuestion> contestQuestions = new ArrayList<>();
            for (int i = 0; i < questionIds.size(); i++) {
                ContestQuestion contestQuestion = new ContestQuestion();
                contestQuestion.setContestId(contest.getId());
                contestQuestion.setQuestionId(questionIds.get(i));
                contestQuestion.setSortOrder(i + 1);
                if (questionScores != null && i < questionScores.size()) {
                    contestQuestion.setScore(questionScores.get(i));
                } else {
                    contestQuestion.setScore(ContestConstant.FULL_SCORE);
                }
                contestQuestions.add(contestQuestion);
            }

            boolean saveQuestions = contestQuestionService.saveBatch(contestQuestions);
            ThrowUtils.throwIf(!saveQuestions, ErrorCode.OPERATION_ERROR, "保存比赛题目失败");
        }

        return true;
    }

    @Override
    @Transactional
    public boolean deleteContest(Long contestId) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        // 1. 删除比赛
        boolean result = this.removeById(contestId);
        ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "删除比赛失败");

        // 2. 删除比赛题目
        contestQuestionService.removeByContestId(contestId);

        return true;
    }

    @Override
    public ContestVO getContestDetail(Long contestId, HttpServletRequest request) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        Contest contest = this.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        return getContestVO(contest, request);
    }

    @Override
    public List<ContestVO> getPublicContests(HttpServletRequest request) {
        List<Contest> contestList = this.baseMapper.selectPublicContests();
        return getContestVOList(contestList, request);
    }

    @Override
    public List<ContestVO> getRunningContests(HttpServletRequest request) {
        List<Contest> contestList = this.baseMapper.selectRunningContests();
        return getContestVOList(contestList, request);
    }

    @Override
    public List<ContestVO> getUpcomingContests(Integer hours, HttpServletRequest request) {
        List<Contest> contestList = this.baseMapper.selectUpcomingContests(hours);
        return getContestVOList(contestList, request);
    }

    @Override
    public boolean checkContestAccess(Contest contest, String password) {
        if (contest == null) {
            return false;
        }

        // 公开比赛直接允许访问
        if (contest.getIsPublic() == ContestConstant.CONTEST_PUBLIC) {
            return true;
        }

        // 私有比赛需要密码
        if (contest.getIsPublic() == ContestConstant.CONTEST_PRIVATE) {
            if (StringUtils.isBlank(contest.getPassword()) || StringUtils.isBlank(password)) {
                return false;
            }
            // 加密用户输入的密码并与数据库中的密码比较
            String encryptPassword = DigestUtils.md5DigestAsHex((SALT + password).getBytes());
            return contest.getPassword().equals(encryptPassword);
        }

        return false;
    }

    @Override
    public boolean updateContestStatus(Long contestId, Integer status) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");
        ThrowUtils.throwIf(status == null, ErrorCode.PARAMS_ERROR, "状态不能为空");

        // 获取当前比赛信息
        Contest contest = this.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        // 如果是管理员手动开启比赛（从待开始0变为进行中1）
        if (contest.getStatus() == 0 && status == 1) {
            // 更新开始时间为当前时间
            Date now = new Date();
            contest.setStartTime(now);

            // 根据原定时长重新计算结束时间
            Integer duration = contest.getDuration(); // 分钟
            if (duration != null && duration > 0) {
                Calendar calendar = Calendar.getInstance();
                calendar.setTime(now);
                calendar.add(Calendar.MINUTE, duration);
                contest.setEndTime(calendar.getTime());
            }

            // 更新状态
            contest.setStatus(status);

            // 保存更新
            return this.updateById(contest);
        } else {
            // 其他状态变更只更新状态字段
            return this.baseMapper.updateStatus(contestId, status) > 0;
        }
    }

    @Override
    public boolean batchUpdateContestStatus(List<Long> contestIds, Integer status) {
        ThrowUtils.throwIf(contestIds == null || contestIds.isEmpty(), ErrorCode.PARAMS_ERROR, "比赛ID列表不能为空");
        ThrowUtils.throwIf(status == null, ErrorCode.PARAMS_ERROR, "状态不能为空");

        return this.baseMapper.batchUpdateStatus(contestIds, status) > 0;
    }

    @Override
    public List<ContestVO> getUserCreatedContests(Long userId, HttpServletRequest request) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        List<Contest> contestList = this.baseMapper.selectByCreatorId(userId);
        return getContestVOList(contestList, request);
    }

    @Override
    public boolean canManageContest(Contest contest, Long userId) {
        if (contest == null || userId == null) {
            return false;
        }

        // 创建者可以管理
        if (contest.getCreatorId().equals(userId)) {
            return true;
        }

        // 管理员可以管理
        User user = userService.getById(userId);
        return user != null && UserConstant.ADMIN_ROLE.equals(user.getUserRole());
    }

    @Override
    public ContestVO getContestStats(Long contestId, HttpServletRequest request) {
        ThrowUtils.throwIf(contestId == null, ErrorCode.PARAMS_ERROR, "比赛ID不能为空");

        Contest contest = this.getById(contestId);
        ThrowUtils.throwIf(contest == null, ErrorCode.NOT_FOUND_ERROR, "比赛不存在");

        ContestVO contestVO = getContestVO(contest, request);

        // 获取统计信息
        int participantCount = contestRegistrationService.getParticipantCount(contestId);
        contestVO.setParticipantCount(participantCount);

        return contestVO;
    }

    @Override
    public List<ContestVO> getMyRegistrations(Long userId, int page, int size) {
        ThrowUtils.throwIf(userId == null, ErrorCode.PARAMS_ERROR, "用户ID不能为空");

        // 获取用户报名的比赛ID列表
        List<Long> contestIds = contestRegistrationService.getUserRegisteredContestIds(userId);

        if (contestIds.isEmpty()) {
            return new ArrayList<>();
        }

        // 查询比赛信息
        QueryWrapper<Contest> queryWrapper = new QueryWrapper<>();
        queryWrapper.in("id", contestIds)
                .eq("isDelete", 0)
                .orderByDesc("createTime");

        // 分页查询
        Page<Contest> contestPage = new Page<>(page, size);
        Page<Contest> resultPage = this.page(contestPage, queryWrapper);

        // 转换为VO
        return getContestVOList(resultPage.getRecords(), null);
    }

    /**
     * 检查是否可以报名比赛
     */
    private boolean canRegisterContest(Contest contest, Long userId) {
        if (contest == null || userId == null) {
            return false;
        }

        Date now = new Date();

        // 检查比赛是否已开始
        if (now.after(contest.getStartTime())) {
            return false;
        }

        // 检查是否已报名
        if (contestRegistrationService.isRegistered(contest.getId(), userId)) {
            return false;
        }

        // 检查人数限制
        if (contest.getMaxParticipants() != null) {
            int participantCount = contestRegistrationService.getParticipantCount(contest.getId());
            if (participantCount >= contest.getMaxParticipants()) {
                return false;
            }
        }

        return true;
    }

    /**
     * 检查是否可以开始虚拟参赛
     */
    private boolean canStartVirtualContest(Contest contest, Long userId) {
        if (contest == null || userId == null) {
            return false;
        }

        // 检查是否允许虚拟参赛
        if (contest.getAllowVirtual() != ContestConstant.VIRTUAL_ENABLED) {
            return false;
        }

        Date now = new Date();

        // 检查比赛是否已结束
        if (now.before(contest.getEndTime())) {
            return false;
        }

        // 检查是否已正式参赛
        if (contestRegistrationService.isRegistered(contest.getId(), userId)) {
            return false;
        }

        // 检查虚拟参赛时间
        if (contest.getVirtualStartTime() != null && now.before(contest.getVirtualStartTime())) {
            return false;
        }
        if (contest.getVirtualEndTime() != null && now.after(contest.getVirtualEndTime())) {
            return false;
        }

        return true;
    }

    @Override
    public boolean canViewContestQuestions(Contest contest, User user) {
        if (contest == null) {
            return false;
        }

        // 管理员可以查看
        if (user != null && UserConstant.ADMIN_ROLE.equals(user.getUserRole())) {
            return true;
        }

        // 比赛创建者可以查看
        if (user != null && contest.getCreatorId().equals(user.getId())) {
            return true;
        }

        Date now = new Date();

        // 比赛开始后参赛者可以查看
        if (now.after(contest.getStartTime())) {
            return true;
        }

        return false;
    }

    @Override
    public List<ContestQuestionVO> getContestQuestions(Long contestId) {
        return contestQuestionService.getContestQuestionVOList(contestId, false);
    }

    @Override
    public ContestQuestionVO getContestQuestion(Long contestId, Long questionId) {
        return contestQuestionService.getContestQuestionVO(contestId, questionId, false);
    }

    @Override
    public int getContestQuestionCount(Long contestId) {
        return contestQuestionService.getContestQuestionCount(contestId);
    }

    @Override
    public List<ContestQuestionVO> getContestQuestionsForAdmin(Long contestId) {
        return contestQuestionService.getContestQuestionVOList(contestId, true);
    }
}
