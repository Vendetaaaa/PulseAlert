package com.pulsealert.core.web;

import com.pulsealert.core.config.WebSocketConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

@Component
public class WebSocketAlertHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(WebSocketAlertHandler.class);

    private final ConcurrentHashMap<String, Set<WebSocketSession>> tenantSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String tenantId = resolveTenantId(session);
        if (tenantId == null) {
            closeQuietly(session, CloseStatus.POLICY_VIOLATION);
            return;
        }
        tenantSessions.computeIfAbsent(tenantId, key -> new CopyOnWriteArraySet<>()).add(session);
        log.info("WebSocket session established tenant={} sessionId={}", tenantId, session.getId());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String tenantId = resolveTenantId(session);
        if (tenantId != null) {
            Set<WebSocketSession> sessions = tenantSessions.get(tenantId);
            if (sessions != null) {
                sessions.remove(session);
            }
        }
        log.info("WebSocket session closed tenant={} sessionId={} status={}", tenantId, session.getId(), status);
    }

    public void broadcastToTenant(String tenantId, String payload) {
        Set<WebSocketSession> sessions = tenantSessions.get(tenantId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        TextMessage message = new TextMessage(payload);
        for (WebSocketSession session : sessions) {
            sendQuietly(session, message);
        }
    }

    private void sendQuietly(WebSocketSession session, TextMessage message) {
        try {
            if (session.isOpen()) {
                synchronized (session) {
                    session.sendMessage(message);
                }
            }
        } catch (IOException ex) {
            log.warn("Failed to send WebSocket message sessionId={}", session.getId(), ex);
            removeSession(session);
        }
    }

    private void closeQuietly(WebSocketSession session, CloseStatus status) {
        try {
            session.close(status);
        } catch (IOException ex) {
            log.warn("Failed to close WebSocket session sessionId={}", session.getId(), ex);
        }
    }

    private void removeSession(WebSocketSession session) {
        String tenantId = resolveTenantId(session);
        if (tenantId != null) {
            Set<WebSocketSession> sessions = tenantSessions.get(tenantId);
            if (sessions != null) {
                sessions.remove(session);
            }
        }
    }

    private String resolveTenantId(WebSocketSession session) {
        Object tenantId = session.getAttributes().get(WebSocketConfig.TENANT_SESSION_ATTRIBUTE);
        return tenantId != null ? tenantId.toString() : null;
    }
}
