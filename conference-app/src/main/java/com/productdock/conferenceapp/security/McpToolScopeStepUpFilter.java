package com.productdock.conferenceapp.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class McpToolScopeStepUpFilter extends OncePerRequestFilter {

    private static final String RESOURCE_METADATA_URL =
            "http://localhost:8080/.well-known/oauth-protected-resource";

    private static final Map<String, String> TOOL_SCOPES = Map.of(
            "list_talks", "schedule:read",
            "get_talk_details", "schedule:read",
            "post_comment", "feedback:write",
            "rate_talk", "feedback:write",
            "get_my_ratings", "feedback:write",
            "delete_my_comment", "feedback:write",
            "delete_any_comment", "admin:moderate"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || !request.getRequestURI().startsWith("/mcp");
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            // Let Spring Security's AuthorizationFilter trigger the 401 discovery challenge
            filterChain.doFilter(request, response);
            return;
        }

        HttpServletRequest effectiveRequest = request;
        String toolName = request.getHeader("Mcp-Name");

        // Fallback for 2025-11-25 clients that don't send Mcp-Name header yet
        if (toolName == null) {
            CachedBodyRequest wrapped = new CachedBodyRequest(request);
            effectiveRequest = wrapped;
            toolName = extractToolNameFromJsonRpc(wrapped.getCachedBody());
        }

        String requiredScope = toolName != null ? TOOL_SCOPES.get(toolName) : null;
        if (requiredScope != null) {
            Set<String> currentScopes = auth.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(Objects::nonNull)
                    .filter(a -> a.startsWith("SCOPE_"))
                    .map(a -> a.substring("SCOPE_".length()))
                    .collect(Collectors.toSet());

            if (!currentScopes.contains(requiredScope)) {
                Set<String> unionScopes = new LinkedHashSet<>();
                unionScopes.add("schedule:read");
                unionScopes.addAll(currentScopes);
                unionScopes.add(requiredScope);

                String challenge = String.format(
                        "Bearer error=\"insufficient_scope\", scope=\"%s\", resource_metadata=\"%s\"",
                        String.join(" ", unionScopes),
                        RESOURCE_METADATA_URL
                );

                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
                return;
            }
        }

        filterChain.doFilter(effectiveRequest, response);
    }

    @SuppressWarnings("unchecked")
    private String extractToolNameFromJsonRpc(byte[] body) {
        if (body == null || body.length == 0) {
            return null;
        }
        try {
            Map<String, Object> payload = JsonParserFactory.getJsonParser()
                    .parseMap(new String(body, StandardCharsets.UTF_8));
            if (!"tools/call".equals(payload.get("method"))) {
                return null;
            }
            Object params = payload.get("params");
            if (params instanceof Map<?, ?> paramsMap) {
                Object name = ((Map<String, Object>) paramsMap).get("name");
                return name != null ? name.toString() : null;
            }
        } catch (Exception ignored) {
            // Let the MCP transport handle malformed JSON-RPC payloads
        }
        return null;
    }

    private static final class CachedBodyRequest extends HttpServletRequestWrapper {
        private final byte[] cachedBody;

        CachedBodyRequest(HttpServletRequest request) throws IOException {
            super(request);
            this.cachedBody = StreamUtils.copyToByteArray(request.getInputStream());
        }

        byte[] getCachedBody() {
            return this.cachedBody;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream bais = new ByteArrayInputStream(this.cachedBody);
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return bais.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                }

                @Override
                public int read() {
                    return bais.read();
                }
            };
        }

        @Override
        public BufferedReader getReader() {
            return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
        }
    }
}