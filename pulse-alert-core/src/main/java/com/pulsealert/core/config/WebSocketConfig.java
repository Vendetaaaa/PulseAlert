package com.pulsealert.core.config;

import com.pulsealert.core.web.WebSocketAlertHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    public static final String TENANT_SESSION_ATTRIBUTE = "tenantId";
    private static final String TOKEN_QUERY_PARAM = "token";
    private static final String TENANT_CLAIM = "tenant_id";
    private static final Logger log = LoggerFactory.getLogger(WebSocketConfig.class);

    private final WebSocketAlertHandler webSocketAlertHandler;
    private final JwtDecoder jwtDecoder;

    public WebSocketConfig(WebSocketAlertHandler webSocketAlertHandler, JwtDecoder jwtDecoder) {
        this.webSocketAlertHandler = webSocketAlertHandler;
        this.jwtDecoder = jwtDecoder;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(webSocketAlertHandler, "/ws/alerts")
                .addInterceptors(tenantHandshakeInterceptor())
                .setAllowedOriginPatterns("*");
    }

    @Bean
    public HandshakeInterceptor tenantHandshakeInterceptor() {
        return new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                            WebSocketHandler wsHandler, Map<String, Object> attributes) {
                String token = extractTokenQueryParam(request);
                if (token == null || token.isBlank()) {
                    log.warn("Rejected WebSocket handshake with no bearer token");
                    return false;
                }

                String tenantId = validateAndExtractTenant(token);
                if (tenantId == null) {
                    log.warn("Rejected WebSocket handshake with an invalid token or missing tenant claim");
                    return false;
                }

                attributes.put(TENANT_SESSION_ATTRIBUTE, tenantId);
                return true;
            }

            @Override
            public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                        WebSocketHandler wsHandler, Exception exception) {
            }
        };
    }

    private String validateAndExtractTenant(String token) {
        try {
            Jwt jwt = jwtDecoder.decode(token);
            Object claim = jwt.getClaims().get(TENANT_CLAIM);
            return claim != null ? claim.toString() : null;
        } catch (JwtException ex) {
            log.warn("WebSocket handshake token failed validation: {}", ex.getMessage());
            return null;
        }
    }

    private String extractTokenQueryParam(ServerHttpRequest request) {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            return servletRequest.getServletRequest().getParameter(TOKEN_QUERY_PARAM);
        }
        return null;
    }
}
