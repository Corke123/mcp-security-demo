package com.productdock.conferenceapp.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Step-up authorization: when a tool call needs a scope the access token lacks, answer with
 * HTTP 403 and an {@code insufficient_scope} challenge, so the MCP client asks the user to
 * authorize the extra scope and retries.
 * <p>
 * The {@code @PreAuthorize} on each tool stays the real guard. It would also reject the call,
 * but only as a JSON-RPC error inside a 200 response, which clients do not treat as a reason
 * to re-authorize.
 */
class StepUpAuthorizationFilter extends OncePerRequestFilter {

    private static final String SCOPE_AUTHORITY_PREFIX = "SCOPE_";
    private static final String BASELINE_SCOPE = "schedule:read";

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
        return !HttpMethod.POST.matches(request.getMethod()) || !request.getRequestURI().startsWith("/mcp");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        // MCP clients name the called tool in this header. The MCP transport rejects a tool call
        // whose header is missing or does not match the JSON-RPC body.
        String toolName = request.getHeader("Mcp-Name");
        String requiredScope = toolName != null ? TOOL_SCOPES.get(toolName) : null;
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // Without a token, Spring Security answers with the 401 discovery challenge instead
        if (requiredScope == null || authentication == null || !authentication.isAuthenticated()) {
            chain.doFilter(request, response);
            return;
        }

        Set<String> grantedScopes = grantedScopes(authentication);
        if (!grantedScopes.contains(requiredScope)) {
            sendInsufficientScope(request, response, grantedScopes, requiredScope);
            return;
        }
        chain.doFilter(request, response);
    }

    private static Set<String> grantedScopes(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority != null && authority.startsWith(SCOPE_AUTHORITY_PREFIX))
                .map(authority -> authority.substring(SCOPE_AUTHORITY_PREFIX.length()))
                .collect(Collectors.toSet());
    }

    private static void sendInsufficientScope(
            HttpServletRequest request, HttpServletResponse response, Set<String> grantedScopes, String missingScope) {

        // Ask for the new scope on top of the current ones, so the new token can do everything the old one could
        Set<String> scopes = new LinkedHashSet<>();
        scopes.add(BASELINE_SCOPE);
        scopes.addAll(grantedScopes);
        scopes.add(missingScope);

        String resourceMetadata = ServletUriComponentsBuilder.fromContextPath(request)
                .path("/.well-known/oauth-protected-resource/mcp")
                .toUriString();

        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE,
                "Bearer error=\"insufficient_scope\", scope=\"%s\", resource_metadata=\"%s\""
                        .formatted(String.join(" ", scopes), resourceMetadata));
    }
}
