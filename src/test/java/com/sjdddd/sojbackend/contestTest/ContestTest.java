package com.sjdddd.sojbackend.contestTest;

import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.controller.ContestController;
import com.sjdddd.sojbackend.model.dto.contest.ContestAddRequest;
import com.sjdddd.sojbackend.model.dto.contest.ContestQuestionRequest;
import com.sjdddd.sojbackend.model.dto.contest.ContestQueryRequest;
import com.sjdddd.sojbackend.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 比赛测试类
 */
@SpringBootTest
public class ContestTest {

    @Resource
    private ContestController contestController;

    @Mock
    private HttpServletRequest request;

    @Resource
    private UserService userService;

    @BeforeEach
    void setUp() {
        userService.userLogin("1234", "12345678", request);
    }

    @Test
    void testCreateContest() {
        ContestAddRequest addRequest = new ContestAddRequest();
        addRequest.setTitle("测试比赛");
        addRequest.setDescription("这是一个测试比赛");
        addRequest.setType(1); // ACM
        addRequest.setStartTime(Date.from(LocalDateTime.now().plusDays(1).atZone(ZoneId.systemDefault()).toInstant()));
        addRequest.setEndTime(Date.from(LocalDateTime.now().plusDays(1).plusHours(3).atZone(ZoneId.systemDefault()).toInstant()));
        addRequest.setDuration(180); // 3小时
        addRequest.setIsPublic(1);
        addRequest.setAllowVirtual(1);

        ContestQuestionRequest question1 = new ContestQuestionRequest();
        question1.setQuestionId(1L);
        question1.setScore(100);

        ContestQuestionRequest question2 = new ContestQuestionRequest();
        question2.setQuestionId(2L);
        question2.setScore(100);

        addRequest.setQuestions(Arrays.asList(question1, question2));

        assertDoesNotThrow(() -> {
            BaseResponse<Long> response = contestController.addContest(addRequest, request);
            assertNotNull(response);
            assertEquals(200, response.getCode());
            assertNotNull(response.getData());
        });
    }

    @Test
    void testQueryContest() {
        ContestQueryRequest queryRequest = new ContestQueryRequest();
        queryRequest.setCurrent(1);
        queryRequest.setPageSize(10);

        assertDoesNotThrow(() -> {
            BaseResponse<?> response = contestController.listContestByPage(queryRequest, request);
            assertNotNull(response);
            assertEquals(0, response.getCode());
        });
    }

    @Test
    void testGetPublicContests() {
        assertDoesNotThrow(() -> {
            BaseResponse<?> response = contestController.getPublicContests(request);
            assertNotNull(response);
            assertEquals(0, response.getCode());
        });
    }

    @Test
    void testGetRunningContests() {
        assertDoesNotThrow(() -> {
            BaseResponse<?> response = contestController.getRunningContests(request);
            assertNotNull(response);
            assertEquals(0, response.getCode());
        });
    }

    @Test
    void testGetUpcomingContests() {
        assertDoesNotThrow(() -> {
            BaseResponse<?> response = contestController.getUpcomingContests(24, request);
            assertNotNull(response);
            assertEquals(0, response.getCode());
        });
    }

    @Test
    void testContestAccess() {
        Long contestId = 1L;
        String password = "testpassword";

        assertDoesNotThrow(() -> {
            BaseResponse<Boolean> response = contestController.checkContestAccess(contestId, password);
            assertNotNull(response);
        });
    }

    @Test
    void testInvalidContestId() {
        assertThrows(Exception.class, () ->
            contestController.getContestById(-1L, request)
        );
    }

    @Test
    void testNullContestAddRequest() {
        assertThrows(Exception.class, () ->
            contestController.addContest(null, request)
        );
    }
}
