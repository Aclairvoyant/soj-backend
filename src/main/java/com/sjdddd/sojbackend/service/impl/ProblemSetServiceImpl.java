package com.sjdddd.sojbackend.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.*;
import com.sjdddd.sojbackend.model.dto.problemset.ProblemSetAddRequest;
import com.sjdddd.sojbackend.model.dto.problemset.ProblemSetQueryRequest;
import com.sjdddd.sojbackend.model.dto.problemset.ProblemSetUpdateRequest;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.ProblemSetVO;
import com.sjdddd.sojbackend.model.vo.QuestionVO;
import com.sjdddd.sojbackend.model.vo.UserVO;
import com.sjdddd.sojbackend.service.ProblemSetService;
import com.sjdddd.sojbackend.service.QuestionService;
import com.sjdddd.sojbackend.service.UserService;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProblemSetServiceImpl extends ServiceImpl<ProblemSetMapper, ProblemSet> implements ProblemSetService {
    @Resource
    private ProblemSetQuestionMapper problemSetQuestionMapper;
    @Resource
    private QuestionService questionService;
    @Resource
    private UserService userService;

    private void checkPermission(ProblemSet problemSet, User user) {
        if (problemSet.getIsOfficial() == 1) {
            // 官方题单仅管理员可管理
            if (!userService.isAdmin(user)) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限操作官方题单");
            }
        } else {
            // 用户题单仅创建者或管理员可管理
            if (!Objects.equals(problemSet.getUserId(), user.getId()) && !userService.isAdmin(user)) {
                throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限操作该题单");
            }
        }
    }

    @Override
    @Transactional
    public Long addProblemSet(ProblemSetAddRequest addRequest, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        ProblemSet problemSet = new ProblemSet();
        BeanUtils.copyProperties(addRequest, problemSet);
        problemSet.setUserId(loginUser.getId());
        problemSet.setIsDelete(0);
        boolean admin = userService.isAdmin(loginUser);

        // 普通用户最多创建3个题单
        if (!admin) {
            QueryWrapper<ProblemSet> qw = new QueryWrapper<>();
            qw.eq("userId", loginUser.getId()).eq("isDelete", 0);
            int count = Math.toIntExact(this.count(qw));
            if (count >= 3) {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "普通用户最多只能创建3个题单");
            }
        }

        problemSet.setIsOfficial(admin ? 1 : 0);
        problemSet.setIsPublic(visibility(addRequest.getIsPublic(), 0));
        this.save(problemSet);

        // 题目关联
        if (addRequest.getQuestionIdList() != null && !addRequest.getQuestionIdList().isEmpty()) {
            int order = 0;
            for (Long qid : addRequest.getQuestionIdList()) {
                ProblemSetQuestion rel = new ProblemSetQuestion();
                rel.setProblemSetId(problemSet.getId());
                rel.setQuestionId(qid);
                rel.setSortOrder(order++);
                rel.setIsDelete(0);
                problemSetQuestionMapper.insert(rel);
            }
        }
        return problemSet.getId();
    }

    @Override
    @Transactional
    public Boolean deleteProblemSet(Long id, HttpServletRequest request) {
        ProblemSet problemSet = this.getById(id);
        if (problemSet == null || problemSet.getIsDelete() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题单不存在");
        }
        User loginUser = userService.getLoginUser(request);
        checkPermission(problemSet, loginUser);
        this.removeById(id);
        // 逻辑删除关联题目
        QueryWrapper<ProblemSetQuestion> qw = new QueryWrapper<>();
        qw.eq("problemSetId", id);
        List<ProblemSetQuestion> rels = problemSetQuestionMapper.selectList(qw);
        for (ProblemSetQuestion rel : rels) {
            rel.setIsDelete(1);
            problemSetQuestionMapper.updateById(rel);
        }
        return true;
    }

    @Override
    @Transactional
    public Boolean updateProblemSet(ProblemSetUpdateRequest updateRequest, HttpServletRequest request) {
        boolean delta = updateRequest.getAddQuestionIds() != null || updateRequest.getRemoveQuestionIds() != null;
        if (delta && updateRequest.getQuestionIdList() != null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "不能同时替换题单与增删题目");
        }
        ProblemSet problemSet = this.getById(updateRequest.getId());
        if (problemSet == null || problemSet.getIsDelete() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题单不存在");
        }
        User loginUser = userService.getLoginUser(request);
        checkPermission(problemSet, loginUser);
        if (updateRequest.getIsOfficial() != null && !Objects.equals(updateRequest.getIsOfficial(), problemSet.getIsOfficial())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "不能通过编辑题单修改官方标识");
        }
        problemSet.setIsPublic(visibility(updateRequest.getIsPublic(), problemSet.getIsPublic()));
        if (updateRequest.getName() != null) problemSet.setName(updateRequest.getName());
        if (updateRequest.getDescription() != null) problemSet.setDescription(updateRequest.getDescription());
        this.updateById(problemSet);
        if (delta) applyMemberDelta(problemSet.getId(), updateRequest);
        // 题目关联更新（全量覆盖）
        if (updateRequest.getQuestionIdList() != null) {
            QueryWrapper<ProblemSetQuestion> qw = new QueryWrapper<>();
            qw.eq("problemSetId", problemSet.getId());
            problemSetQuestionMapper.delete(qw);
            int order = 0;
            for (Long qid : updateRequest.getQuestionIdList()) {
                ProblemSetQuestion rel = new ProblemSetQuestion();
                rel.setProblemSetId(problemSet.getId());
                rel.setQuestionId(qid);
                rel.setSortOrder(order++);
                rel.setIsDelete(0);
                problemSetQuestionMapper.insert(rel);
            }
        }
        return true;
    }

    private void applyMemberDelta(Long setId, ProblemSetUpdateRequest request) {
        Set<Long> added = new LinkedHashSet<>(Objects.requireNonNullElse(request.getAddQuestionIds(), List.of()));
        Set<Long> removed = new HashSet<>(Objects.requireNonNullElse(request.getRemoveQuestionIds(), List.of()));
        if (added.contains(null) || removed.contains(null) || !Collections.disjoint(added, removed)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "无效的题目变更");
        }
        if (!removed.isEmpty()) {
            problemSetQuestionMapper.delete(new QueryWrapper<ProblemSetQuestion>().eq("problemSetId", setId).in("questionId", removed));
        }
        if (added.isEmpty()) return;
        // The parent update serializes edit transactions. Use a current read for
        // duplicate detection and append order, including hidden members.
        var members = problemSetQuestionMapper.selectList(new QueryWrapper<ProblemSetQuestion>()
                .eq("problemSetId", setId).last("FOR UPDATE"));
        int order = members.stream().map(ProblemSetQuestion::getSortOrder).filter(Objects::nonNull).max(Integer::compareTo).orElse(-1);
        members.forEach(member -> added.remove(member.getQuestionId()));
        for (Long id : added) {
            ProblemSetQuestion member = new ProblemSetQuestion();
            member.setProblemSetId(setId);
            member.setQuestionId(id);
            member.setSortOrder(++order);
            member.setIsDelete(0);
            problemSetQuestionMapper.insert(member);
        }
    }

    @Override
    public ProblemSetVO getProblemSetVO(Long id, HttpServletRequest request) {
        return toVO(requireReadable(id, userService.getLoginUserPermitNull(request)), request);
    }

    private static int visibility(Integer requested, int fallback) {
        if (requested == null) return fallback;
        if (requested != 0 && requested != 1) throw new BusinessException(ErrorCode.PARAMS_ERROR, "公开状态必须为 0 或 1");
        return requested;
    }

    @Override
    public ProblemSet requireReadable(Long id, User viewer) {
        ProblemSet set = getById(id);
        if (set == null || !Integer.valueOf(0).equals(set.getIsDelete()))
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题单不存在");
        if (!Integer.valueOf(1).equals(set.getIsPublic()) && (viewer == null ||
                (!Objects.equals(viewer.getId(), set.getUserId()) && !userService.isAdmin(viewer))))
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "无权限查看该题单");
        return set;
    }

    private List<QuestionVO> practiceQuestions(Long id, HttpServletRequest request) {
        return problemSetQuestionMapper.practiceQuestions(id).stream()
                .map(q -> questionService.getQuestionVO(q, request)).toList();
    }

    private ProblemSetVO toVO(ProblemSet problemSet, HttpServletRequest request) {
        ProblemSetVO vo = new ProblemSetVO();
        BeanUtils.copyProperties(problemSet, vo);
        vo.setQuestionVOList(practiceQuestions(problemSet.getId(), request));
        // 创建者信息
        User user = userService.getById(problemSet.getUserId());
        vo.setUserVO(userService.getUserVO(user));
        return vo;
    }

    @Override
    public Page<ProblemSetVO> listProblemSetVOByPage(ProblemSetQueryRequest queryRequest, HttpServletRequest request) {
        User loginUser = userService.getLoginUser(request);
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "请先登录");
        }
        QueryWrapper<ProblemSet> qw = new QueryWrapper<>();

        if (!userService.isAdmin(loginUser)) {
            qw.and(w -> w.eq("isPublic", 1).or().eq("userId", loginUser.getId()));
        }
        if (queryRequest.getUserId() != null) qw.eq("userId", queryRequest.getUserId());

        // 查询条件
        if (queryRequest.getId() != null) qw.eq("id", queryRequest.getId());
        if (queryRequest.getName() != null) qw.like("name", queryRequest.getName());
        if (queryRequest.getIsPublic() != null) qw.eq("isPublic", queryRequest.getIsPublic());
        if (queryRequest.getIsOfficial() != null) qw.eq("isOfficial", queryRequest.getIsOfficial());
        qw.eq("isDelete", false).orderByDesc("id");
        Page<ProblemSet> page = this.page(new Page<>(queryRequest.getCurrent(), queryRequest.getPageSize()), qw);
        Page<ProblemSetVO> voPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        List<ProblemSetVO> voList = page.getRecords().stream().map(qs -> toVO(qs, request)).collect(Collectors.toList());
        voPage.setRecords(voList);
        return voPage;
    }

    @Override
    public List<ProblemSetVO> listAllProblemSetVO(ProblemSetQueryRequest queryRequest, HttpServletRequest request) {
        QueryWrapper<ProblemSet> qw = new QueryWrapper<>();
        if (queryRequest.getId() != null) qw.eq("id", queryRequest.getId());
        if (queryRequest.getName() != null) qw.like("name", queryRequest.getName());
        if (queryRequest.getIsPublic() != null) qw.eq("isPublic", queryRequest.getIsPublic());
        if (queryRequest.getIsOfficial() != null) qw.eq("isOfficial", queryRequest.getIsOfficial());
        if (queryRequest.getUserId() != null) qw.eq("userId", queryRequest.getUserId());
        qw.eq("isDelete", 0);
        List<ProblemSet> list = this.list(qw);
        return list.stream().map(qs -> toVO(qs, request)).collect(Collectors.toList());
    }

    // 题单题目管理接口（增删题目、调整顺序）
    @Override
    @Transactional
    public Boolean addQuestionToSet(Long setId, Long questionId, Integer sortOrder, HttpServletRequest request) {
        ProblemSet problemSet = this.getById(setId);
        if (problemSet == null || problemSet.getIsDelete() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题单不存在");
        }
        User loginUser = userService.getLoginUser(request);
        checkPermission(problemSet, loginUser);
        // 检查题目是否已存在
        QueryWrapper<ProblemSetQuestion> qw = new QueryWrapper<>();
        qw.eq("problemSetId", setId).eq("questionId", questionId).eq("isDelete", 0);
        if (problemSetQuestionMapper.selectCount(qw) > 0) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "题目已在题单中");
        }
        ProblemSetQuestion rel = new ProblemSetQuestion();
        rel.setProblemSetId(setId);
        rel.setQuestionId(questionId);
        rel.setSortOrder(sortOrder);
        rel.setIsDelete(0);
        problemSetQuestionMapper.insert(rel);
        return true;
    }

    @Override
    @Transactional
    public Boolean removeQuestionFromSet(Long setId, Long questionId, HttpServletRequest request) {
        ProblemSet problemSet = this.getById(setId);
        if (problemSet == null || problemSet.getIsDelete() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题单不存在");
        }
        User loginUser = userService.getLoginUser(request);
        checkPermission(problemSet, loginUser);
        QueryWrapper<ProblemSetQuestion> qw = new QueryWrapper<>();
        qw.eq("problemSetId", setId).eq("questionId", questionId).eq("isDelete", 0);
        ProblemSetQuestion rel = problemSetQuestionMapper.selectOne(qw);
        if (rel == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题目未在题单中");
        }
        rel.setIsDelete(1);
        problemSetQuestionMapper.updateById(rel);
        return true;
    }

    @Override
    @Transactional
    public Boolean updateQuestionOrder(Long setId, Long questionId, Integer newOrder, HttpServletRequest request) {
        ProblemSet problemSet = this.getById(setId);
        if (problemSet == null || problemSet.getIsDelete() == 1) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题单不存在");
        }
        User loginUser = userService.getLoginUser(request);
        checkPermission(problemSet, loginUser);
        QueryWrapper<ProblemSetQuestion> qw = new QueryWrapper<>();
        qw.eq("problemSetId", setId).eq("questionId", questionId).eq("isDelete", 0);
        ProblemSetQuestion rel = problemSetQuestionMapper.selectOne(qw);
        if (rel == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "题目未在题单中");
        }
        rel.setSortOrder(newOrder);
        problemSetQuestionMapper.updateById(rel);
        return true;
    }

    // 题单做题入口：返回题单题目VO列表（已排序）
    @Override
    public List<QuestionVO> getQuestionListForPractice(Long setId, HttpServletRequest request) {
        requireReadable(setId, userService.getLoginUserPermitNull(request));
        return practiceQuestions(setId, request);
    }
}
