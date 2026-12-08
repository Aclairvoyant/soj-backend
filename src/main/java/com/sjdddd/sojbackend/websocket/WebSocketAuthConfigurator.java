package com.sjdddd.sojbackend.websocket;

import com.sjdddd.sojbackend.constant.UserConstant;
import com.sjdddd.sojbackend.model.entity.User;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;

/**
 * WebSocket 握手鉴权配置器
 * 在 HTTP 升级握手阶段捕获 HttpSession 中的登录态，供 @OnOpen / @OnMessage 校验身份
 */
public class WebSocketAuthConfigurator extends ServerEndpointConfig.Configurator {

    public static final String LOGIN_USER_ID_KEY = "ws.loginUserId";
    public static final String LOGIN_USER_ROLE_KEY = "ws.loginUserRole";

    @Override
    public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
        Object httpSessionObj = request.getHttpSession();
        if (httpSessionObj instanceof HttpSession httpSession) {
            Object userObj = httpSession.getAttribute(UserConstant.USER_LOGIN_STATE);
            if (userObj instanceof User loginUser && loginUser.getId() != null) {
                sec.getUserProperties().put(LOGIN_USER_ID_KEY, loginUser.getId());
                if (loginUser.getUserRole() != null) {
                    sec.getUserProperties().put(LOGIN_USER_ROLE_KEY, loginUser.getUserRole());
                }
            }
        }
        super.modifyHandshake(sec, request, response);
    }
}
