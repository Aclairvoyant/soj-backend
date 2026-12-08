package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.mapper.ProblemSetQuestionMapper;
import com.sjdddd.sojbackend.model.dto.problemset.*;
import com.sjdddd.sojbackend.model.dto.questionsubmit.QuestionSubmitQueryRequest;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.vo.UserVO;
import com.sjdddd.sojbackend.service.impl.ProblemSetServiceImpl;
import com.sjdddd.sojbackend.service.impl.QuestionSubmitServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;
import java.io.Serializable;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PracticeCatalogueRegressionTest {
    private final MockHttpServletRequest http = new MockHttpServletRequest();
    private final UserService users = mock(UserService.class);
    private final User viewer = user(7);
    private static User user(long id) {
        User user = new User();
        user.setId(id);
        user.setUserRole("user");
        return user;
    }

    @Test void submissionFiltersAreExactAndRequireAPracticeQuestion() {
        var query = new QuestionSubmitQueryRequest();
        query.setUserId(12L);
        query.setQuestionId(23L);
        query.setLanguage(" C ");
        var wrapper = new QuestionSubmitServiceImpl().getQueryWrapper(query);
        assertFalse(wrapper.getSqlSegment().contains("LIKE"));
        assertTrue(wrapper.getSqlSegment().contains(PracticeQuestions.IDS));
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of(12L, 23L, "c")));
    }

    @Test void titleAndLongSubmissionIdAreBoundWithinPracticeScope() {
        var query = new QuestionSubmitQueryRequest();
        query.setQuestionTitle("  A + B  ");
        query.setId(9007199254740993L);
        query.setUserId(12L);
        var wrapper = new QuestionSubmitServiceImpl().getQueryWrapper(query);
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains(PracticeQuestions.IDS));
        assertTrue(sql.contains("title LIKE"));
        assertFalse(sql.contains("A + B"));
        assertTrue(wrapper.getParamNameValuePairs().values().containsAll(List.of("%A + B%", 9007199254740993L, 12L)));
    }

    @Test void submissionAuthorComesFromTheRowWhileCodeAccessDependsOnViewer() {
        var service = new QuestionSubmitServiceImpl();
        User author = user(12);
        when(users.listByIds(Set.of(12L))).thenReturn(List.of(author));
        UserVO authorVO = new UserVO(); authorVO.setId(author.getId());
        when(users.getUserVO(author)).thenReturn(authorVO);
        ReflectionTestUtils.setField(service, "userService", users);
        ReflectionTestUtils.setField(service, "questionService", mock(QuestionService.class));
        var row = new QuestionSubmit();
        row.setUserId(12L); row.setQuestionId(23L); row.setCode("own code"); row.setJudgeInfo("{}");
        var page = new Page<QuestionSubmit>(1, 10, 1);
        page.setRecords(List.of(row));
        var other = service.getQuestionSubmitVOPage(page, viewer).getRecords().getFirst();
        assertEquals(12L, other.getUserVO().getId());
        assertNotEquals(row.getCode(), other.getCode());
        assertEquals(row.getCode(), service.getQuestionSubmitVO(row, author).getCode());
    }

    static class Sets extends ProblemSetServiceImpl {
        ProblemSet set;
        QueryWrapper<ProblemSet> directory;
        @Override public long count(Wrapper<ProblemSet> ignored) { return 0; }
        @Override public boolean save(ProblemSet value) { set = value; set.setId(3L); return true; }
        @Override public ProblemSet getById(Serializable ignored) { return set; }
        @Override public boolean updateById(ProblemSet value) { set = value; return true; }
        @Override public List<ProblemSet> list(Wrapper<ProblemSet> ignored) { return List.of(set); }
        @Override public <P extends IPage<ProblemSet>> P page(P page, Wrapper<ProblemSet> where) {
            directory = (QueryWrapper<ProblemSet>) where;
            return page;
        }
    }

    private Sets setup() {
        var sets = new Sets();
        ReflectionTestUtils.setField(sets, "userService", users);
        ReflectionTestUtils.setField(sets, "problemSetQuestionMapper", mock(ProblemSetQuestionMapper.class));
        when(users.getLoginUser(http)).thenReturn(viewer);
        return sets;
    }

    @Test void visibilityIsTakenFromJsonAndOnlyDefaultsWhenAbsent() {
        var sets = setup();
        var data = new ProblemSetAddRequest();
        data.setIsPublic(1);
        sets.addProblemSet(data, http);
        assertEquals(1, sets.set.getIsPublic());
        data.setIsPublic(null);
        sets.addProblemSet(data, http);
        assertEquals(0, sets.set.getIsPublic());
        data.setIsPublic(2);
        assertThrows(BusinessException.class, () -> sets.addProblemSet(data, http));
    }

    @Test void ownerCannotPromoteSetAndPrivateSetRequiresAuthorization() {
        var sets = setup();
        sets.addProblemSet(new ProblemSetAddRequest(), http);
        var edit = new ProblemSetUpdateRequest(); edit.setId(3L); edit.setIsOfficial(1);
        assertThrows(BusinessException.class, () -> sets.updateProblemSet(edit, http));
        assertEquals(0, sets.set.getIsOfficial());
        assertThrows(BusinessException.class, () -> sets.requireReadable(3L, user(9)));
        assertSame(sets.set, sets.requireReadable(3L, viewer));
    }

    @Test void renameDoesNotTouchMembersAndDeltaPreservesUnseenOrConcurrentRows() {
        var sets = setup();
        sets.addProblemSet(new ProblemSetAddRequest(), http);
        var members = mock(ProblemSetQuestionMapper.class);
        ReflectionTestUtils.setField(sets, "problemSetQuestionMapper", members);
        var edit = new ProblemSetUpdateRequest(); edit.setId(3L); edit.setName("new");
        sets.updateProblemSet(edit,http);
        verifyNoInteractions(members);
        var hidden = new ProblemSetQuestion(); hidden.setQuestionId(700L); hidden.setSortOrder(5);
        var concurrent = new ProblemSetQuestion(); concurrent.setQuestionId(900L); concurrent.setSortOrder(10);
        when(members.selectList(any())).thenReturn(List.of(hidden, concurrent));
        edit.setRemoveQuestionIds(List.of(41L));
        edit.setAddQuestionIds(List.of(900L, 91L));
        sets.updateProblemSet(edit,http);
        verify(members).delete(org.mockito.ArgumentMatchers.<Wrapper<ProblemSetQuestion>>argThat(w -> {
            var q = (QueryWrapper<ProblemSetQuestion>) w;
            return q.getSqlSegment().contains("questionId IN") &&
                    Set.copyOf(q.getParamNameValuePairs().values()).equals(Set.of(3L,41L));
        }));
        verify(members).insert(org.mockito.ArgumentMatchers.<ProblemSetQuestion>argThat(r -> r.getQuestionId()==91L && r.getSortOrder()==11));
        verify(members).selectList(any());
        verifyNoMoreInteractions(members);
        edit.setQuestionIdList(List.of());
        assertThrows(BusinessException.class, () -> sets.updateProblemSet(edit,http));
        edit.setAddQuestionIds(null); edit.setRemoveQuestionIds(null);
        sets.updateProblemSet(edit,http);
        verify(members).delete(org.mockito.ArgumentMatchers.<Wrapper<ProblemSetQuestion>>argThat(w -> !w.getSqlSegment().contains("questionId")));
    }

    @Test void directoryVisibilityIsGroupedBeforeApplyingCreatorFilter() {
        var sets = setup();
        var query = new ProblemSetQueryRequest(); query.setUserId(8L);
        sets.listProblemSetVOByPage(query, http);
        String sql = sets.directory.getSqlSegment();
        assertTrue(sql.matches("(?s).*\\(isPublic = .* OR userId = .*?\\) AND userId = .*"), sql);
        assertTrue(sets.directory.getParamNameValuePairs().values().containsAll(List.of(1, 7L, 8L)));
    }

    @Test void adminListAssemblesNonemptyPrivateSetsWithoutANullRequest() {
        var sets = setup();
        when(users.isAdmin(viewer)).thenReturn(true);
        sets.addProblemSet(new ProblemSetAddRequest(), http);
        assertEquals(1, sets.set.getIsOfficial());
        var result = sets.listAllProblemSetVO(new ProblemSetQueryRequest(), http);
        assertEquals(3L, result.getFirst().getId());
        assertEquals(0, result.getFirst().getIsPublic());
    }
}
