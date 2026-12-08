package com.sjdddd.sojbackend.controller;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.sjdddd.sojbackend.model.dto.announcement.AnnouncementQueryRequest;
import com.sjdddd.sojbackend.model.dto.message.AdminSendMessageRequest;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.event.MessageEvent;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.service.impl.AnnouncementServiceImpl;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommunityContractsTest {
    final UnifiedMessageController controller = new UnifiedMessageController();
    final UnifiedMessageService messages = mock(UnifiedMessageService.class);
    final ContestRegistrationService registrations = mock(ContestRegistrationService.class);
    final HttpServletRequest http = mock(HttpServletRequest.class);

    CommunityContractsTest() {
        var users = mock(UserService.class);
        var admin = new User();
        admin.setId(1L);
        when(users.getLoginUser(http)).thenReturn(admin);
        ReflectionTestUtils.setField(controller, "userService", users);
        ReflectionTestUtils.setField(controller, "contestRegistrationService", registrations);
        ReflectionTestUtils.setField(controller, "unifiedMessageService", messages);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "test"), ContestRegistration.class);
    }

    AdminSendMessageRequest contestNotice(String type) {
        var request = new AdminSendMessageRequest();
        request.setContestId(42L);
        request.setSendMode("contest");
        request.setMessageType(type);
        request.setTitle("fixture");
        request.setContent("message");
        request.setRecipientIds(List.of(99L)); // Client-supplied recipients cannot broaden a contest.
        return request;
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    void resolvesApprovedParticipantsOnlyAndSupportsBothNoticeTypes() {
        var registration = new ContestRegistration();
        registration.setUserId(7L);
        when(registrations.list(any(Wrapper.class))).thenAnswer(invocation -> {
            var query = (com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<?>) invocation.getArgument(0);
            String sql = query.getSqlSegment();
            assertTrue(sql.contains("contestId") || sql.contains("contest_id"), sql);
            assertTrue(sql.contains("status"), sql);
            assertTrue(query.getParamNameValuePairs().containsValue(42L));
            assertTrue(query.getParamNameValuePairs().containsValue(1));
            return List.of(registration, registration);
        });
        when(messages.sendBatchMessages(anyList())).thenReturn(true);
        assertTrue(controller.sendContestMessage(contestNotice("CONTEST_ANNOUNCEMENT"), http).getData());
        assertTrue(controller.sendBatchMessage(contestNotice("PROBLEM_UPDATE_NOTICE"), http).getData());
        var events = ArgumentCaptor.forClass(List.class);
        verify(messages, times(2)).sendBatchMessages(events.capture());
        for (var batch : events.getAllValues()) {
            assertEquals(1, batch.size());
            var event = (MessageEvent) batch.get(0);
            assertEquals(7L, event.getRecipientId());
            assertEquals("/contest/42", event.generateUrl());
        }
        verify(messages, never()).sendMessage(any());
    }

    @Test
    void missingContestEmptyRosterAndLookupFailureNeverBroadcast() {
        var request = contestNotice("SYSTEM_ANNOUNCEMENT");
        request.setContestId(null);
        request.setExtraData("{\"contestId\":42}"); // Legacy clients sent only this hint.
        assertThrows(BusinessException.class, () -> controller.sendBatchMessage(request, http));
        request.setContestId(42L);
        when(registrations.list(any(Wrapper.class))).thenReturn(List.of()).thenThrow(new RuntimeException("offline"));
        assertThrows(BusinessException.class, () -> controller.sendContestMessage(request, http));
        assertThrows(RuntimeException.class, () -> controller.sendContestMessage(request, http));
        verifyNoInteractions(messages);
    }

    @Test
    void invalidOrConflictingTargetsNeverDeliver() {
        var req = contestNotice("SYSTEM_ANNOUNCEMENT");
        assertThrows(BusinessException.class, () -> controller.sendPrivateMessage(req, http));
        assertThrows(BusinessException.class, () -> controller.sendBroadcastMessage(req, http));
        req.setContestId(null);
        req.setRecipientIds(List.of());
        req.setSendMode("specific");
        assertThrows(BusinessException.class, () -> controller.sendBatchMessage(req, http));
        req.setSendMode("unknown");
        assertThrows(BusinessException.class, () -> controller.sendBatchMessage(req, http));
        req.setRecipientIds(List.of(7L));
        assertThrows(BusinessException.class, () -> controller.sendBatchMessage(req, http));
        req.setSendMode("broadcast");
        assertThrows(BusinessException.class, () -> controller.sendBatchMessage(req, http));
        verifyNoInteractions(messages);
    }

    @Test
    void legacyBatchInfersScopeWhenModeIsAbsent() {
        var req = contestNotice("SYSTEM_ANNOUNCEMENT");
        req.setContestId(null);
        when(messages.sendBatchMessages(anyList())).thenReturn(true);
        when(messages.sendMessage(any())).thenReturn(true);
        for (String mode : new String[]{null, "immediate"}) {
            req.setSendMode(mode);
            req.setRecipientIds(List.of());
            assertTrue(controller.sendBatchMessage(req, http).getData());
            req.setRecipientIds(List.of(7L));
            assertTrue(controller.sendBatchMessage(req, http).getData());
        }
        verify(messages, times(2)).sendMessage(any());
        verify(messages, times(2)).sendBatchMessages(argThat(events ->
                events.size() == 1 && Long.valueOf(7).equals(events.get(0).getRecipientId())));
    }

    @Test
    void visibilityFilterCannotOverridePublicScopeButWorksForManagement() {
        var service = new AnnouncementServiceImpl();
        var request = new AnnouncementQueryRequest();
        request.setStatus(1);
        var publicQuery = service.getQueryWrapper(request);
        var management = service.getManagementQuery(request);
        assertTrue(publicQuery.getSqlSegment().contains("status"));
        assertTrue(publicQuery.getParamNameValuePairs().containsValue(0));
        assertFalse(publicQuery.getParamNameValuePairs().containsValue(1));
        assertTrue(management.getSqlSegment().contains("status"));
        assertTrue(management.getParamNameValuePairs().containsValue(1));
        request.setStatus(null);
        assertFalse(service.getManagementQuery(request).getSqlSegment().contains("status"));
    }

    @Test
    void unreadMutationUsesAuthenticatedRecipientAndPropagatesFailure() {
        when(messages.markAsUnread(9L, 1L)).thenReturn(true, false);
        assertTrue(controller.markAsUnread(9L, http).getData());
        assertFalse(controller.markAsUnread(9L, http).getData());
    }
}
