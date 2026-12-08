package com.sjdddd.sojbackend.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.sjdddd.sojbackend.job.cycle.ContestNotificationScheduler;
import com.sjdddd.sojbackend.mapper.UnifiedMessageMapper;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.model.enums.*;
import com.sjdddd.sojbackend.model.event.AdminMessageEvent;
import com.sjdddd.sojbackend.service.impl.UnifiedMessageServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MessagingAuditRegressionTest {
    @Test void inboxExcludesRemovedAndBadgeUsesStoredUnreadState() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), UnifiedMessage.class);
        var service = new UnifiedMessageServiceImpl() {
            String filter;
            @Override public <E extends IPage<UnifiedMessage>> E page(E page, Wrapper<UnifiedMessage> query) {
                filter = query.getSqlSegment(); return page;
            }
        };
        service.pageUserMessages(7L, null, null, 1, 10);
        assertTrue(service.filter.contains("status <>"), service.filter);
        var mapper = mock(UnifiedMessageMapper.class);
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        when(mapper.getUserUnreadCountByCategory(7L)).thenReturn(List.of(Map.of("category", "SYSTEM", "count", 3L)), List.of());
        var before = service.getUserUnreadCountByCategory(7L);
        assertEquals(3L, before.get(MessageCategory.SYSTEM));
        assertEquals(0L, before.get(MessageCategory.JUDGE));
        assertEquals(0L, service.getUserUnreadCountByCategory(7L).get(MessageCategory.SYSTEM));
    }

    @Test void directAndBroadcastPersistChosenPriorityAndKeepTypeDefaultWhenAbsent() {
        List<UnifiedMessage> saved = new ArrayList<>();
        var service = new UnifiedMessageServiceImpl() {
            @Override public boolean save(UnifiedMessage msg) { return saved.add(msg); }
            @Override public boolean saveBatch(Collection<UnifiedMessage> msgs) { return saved.addAll(msgs); }
        };
        User a = new User(); a.setId(17L);
        var users = mock(UserService.class);
        when(users.list(any(Wrapper.class))).thenReturn(List.of(a));
        ReflectionTestUtils.setField(service, "userService", users);
        ReflectionTestUtils.setField(service, "eventPublisher", mock(ApplicationEventPublisher.class));
        ReflectionTestUtils.setField(service, "messageTemplateService", mock(MessageTemplateService.class));
        var broadcast = AdminMessageEvent.createBroadcast(MessageType.ADMIN_ANNOUNCEMENT, 1L, "会期", "通知");
        broadcast.setPriority("4");
        assertTrue(service.sendMessage(broadcast));
        var direct = AdminMessageEvent.createPrivate(MessageType.SYSTEM_NOTICE, 1L, 17L, "会期", "通知");
        direct.setPriority("low");
        assertTrue(service.sendBatchMessages(List.of(direct)));
        direct.setPriority(null);
        assertTrue(service.sendMessage(direct));
        assertEquals(List.of(4, 1, MessageType.SYSTEM_NOTICE.getPriority()), saved.stream().map(UnifiedMessage::getPriority).toList());
        assertTrue(saved.stream().allMatch(m -> m.getRecipientId().equals(17L)));
    }

    @Test void startReminderIsValidContestNotificationJson() {
        var contests = mock(ContestService.class);
        var registrations = mock(ContestRegistrationService.class);
        var sockets = mock(WebSocketService.class);
        var contest = new Contest(); contest.setId(4L); contest.setTitle("资格赛");
        contest.setStartTime(new Date(System.currentTimeMillis() + 120000));
        var registration = new ContestRegistration(); registration.setUserId(17L);
        when(contests.list(any(Wrapper.class))).thenReturn(List.of(contest));
        when(registrations.list(any(Wrapper.class))).thenReturn(List.of(registration));
        when(sockets.getOnlineContestUsers(4L)).thenReturn(Set.of(), Set.of(17L, 18L));
        var scheduler = new ContestNotificationScheduler();
        ReflectionTestUtils.setField(scheduler, "contestService", contests);
        ReflectionTestUtils.setField(scheduler, "contestRegistrationService", registrations);
        ReflectionTestUtils.setField(scheduler, "webSocketService", sockets);
        scheduler.sendContestStartReminder();
        scheduler.sendContestStartReminder();
        scheduler.sendContestStartReminder();
        verify(sockets, never()).sendToUser(eq(4L), eq(18L), anyString());
        var payload = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(sockets).sendToUser(eq(4L), eq(17L), payload.capture());
        var envelope = tools.jackson.databind.json.JsonMapper.shared().readTree(payload.getValue());
        assertEquals("contest_notification", envelope.path("type").asString());
        assertEquals("contest_start_reminder", envelope.at("/data/type").asString());
        assertEquals("资格赛", envelope.at("/data/contestTitle").asString());
    }

    @Test void endReminderRunsOncePerScheduleOnEachGateway() {
        var contests = mock(ContestService.class);
        var sockets = mock(WebSocketService.class);
        var contest = new Contest(); contest.setId(4L); contest.setTitle("决赛");
        contest.setEndTime(new Date(System.currentTimeMillis() + 120000));
        when(contests.list(any(Wrapper.class))).thenReturn(List.of(contest));
        var scheduler = new ContestNotificationScheduler();
        ReflectionTestUtils.setField(scheduler, "contestService", contests);
        ReflectionTestUtils.setField(scheduler, "webSocketService", sockets);
        when(sockets.getOnlineContestUsers(4L)).thenReturn(Set.of(17L), Set.of(17L, 18L));
        scheduler.sendContestEndReminder();
        scheduler.sendContestEndReminder();
        verify(sockets).sendToUser(eq(4L), eq(17L), anyString());
        verify(sockets).sendToUser(eq(4L), eq(18L), anyString());
        contest.setEndTime(new Date(contest.getEndTime().getTime() + 60000));
        scheduler.sendContestEndReminder();
        verify(sockets, times(2)).sendToUser(eq(4L), eq(17L), anyString());
        verify(sockets, times(2)).sendToUser(eq(4L), eq(18L), anyString());
    }
}
