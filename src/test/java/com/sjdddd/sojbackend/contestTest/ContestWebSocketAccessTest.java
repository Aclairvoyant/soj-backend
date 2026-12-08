package com.sjdddd.sojbackend.contestTest;

import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.exception.BusinessException;
import com.sjdddd.sojbackend.model.entity.*;
import com.sjdddd.sojbackend.service.*;
import com.sjdddd.sojbackend.websocket.*;
import jakarta.websocket.*;
import org.junit.jupiter.api.Test;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ContestWebSocketAccessTest {
    @Test void privateContestRejectsUnauthorizedConnection() throws Exception {
        var handler=new ContestWebSocketHandler();var access=mock(ContestAccessService.class);var users=mock(UserService.class);
        handler.setAccessService(access);handler.setUserService(users);
        var user=new User();user.setId(10L);when(users.getById(10L)).thenReturn(user);
        when(access.requireRead(12345L,user)).thenThrow(new BusinessException(ErrorCode.NO_AUTH_ERROR));
        var session=mock(Session.class);when(session.getUserProperties()).thenReturn(Map.of(WebSocketAuthConfigurator.LOGIN_USER_ID_KEY,10L));when(session.isOpen()).thenReturn(true);
        handler.onOpen(session,"12345","10");verify(session).close(any(CloseReason.class));verify(session,never()).getAsyncRemote();assertEquals(0,ContestWebSocketHandler.getContestConnectionCount(12345L));
    }
    @Test void personalPushClosesConnectionWhenContestAccessIsRevoked() throws Exception {
        var handler=new ContestWebSocketHandler();var access=mock(ContestAccessService.class);var users=mock(UserService.class);
        handler.setAccessService(access);handler.setUserService(users);
        var user=new User();user.setId(10L);when(users.getById(10L)).thenReturn(user);when(access.requireRead(12346L,user)).thenReturn(new Contest());
        var session=mock(Session.class);var remote=mock(RemoteEndpoint.Async.class);when(session.getId()).thenReturn("contest-access-test");when(session.getAsyncRemote()).thenReturn(remote);
        when(session.getUserProperties()).thenReturn(Map.of(WebSocketAuthConfigurator.LOGIN_USER_ID_KEY,10L));when(session.isOpen()).thenReturn(true);
        handler.onOpen(session,"12346","10");clearInvocations(remote);
        assertEquals(java.util.Set.of(10L),ContestWebSocketHandler.getOnlineContestUsers(12346L));
        assertFalse(ContestWebSocketHandler.getOnlineContestUsers(12345L).contains(10L));
        when(access.requireRead(12346L,user)).thenThrow(new BusinessException(ErrorCode.NO_AUTH_ERROR));
        try {ContestWebSocketHandler.sendToUser(12346L,10L,"hidden");verifyNoInteractions(remote);verify(session).close(any(CloseReason.class));}
        finally {handler.onClose(session,"12346","10");}
        assertFalse(ContestWebSocketHandler.getOnlineContestUsers(12346L).contains(10L));
    }
}
