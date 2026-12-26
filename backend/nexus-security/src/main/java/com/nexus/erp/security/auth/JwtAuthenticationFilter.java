package com.nexus.erp.security.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexus.erp.common.api.R;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.security.jwt.JwtTokenProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;
    private final ObjectProvider<UserPermissionLoader> permissionLoaderProvider;
    private final ObjectMapper objectMapper;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider,
                                   ObjectProvider<UserPermissionLoader> permissionLoaderProvider,
                                   ObjectMapper objectMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.permissionLoaderProvider = permissionLoaderProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String authHeader = request.getHeader("Authorization");
            if (StringUtils.hasText(authHeader) && authHeader.startsWith(BEARER_PREFIX)) {
                String token = authHeader.substring(BEARER_PREFIX.length()).trim();
                LoginUser loginUser = jwtTokenProvider.parseToken(token);

                TenantContext.setTenantId(loginUser.getTenantId());

                UserPermissionLoader loader = permissionLoaderProvider.getIfAvailable();
                if (loader != null && loginUser.getTenantId() != null && loginUser.getUserId() != null) {
                    Set<String> perms = loader.loadPermissions(loginUser.getTenantId(), loginUser.getUserId());
                    loginUser.setPermissions(perms);
                }

                UserContext.set(loginUser);

                List<SimpleGrantedAuthority> authorities = new ArrayList<>();
                if (loginUser.getRoles() != null) {
                    loginUser.getRoles().forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
                }
                if (loginUser.getPermissions() != null) {
                    loginUser.getPermissions().forEach(p -> authorities.add(new SimpleGrantedAuthority(p)));
                }

                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(loginUser, null, authorities);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }

            filterChain.doFilter(request, response);
        } catch (BizException ex) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write(objectMapper.writeValueAsString(R.fail(ex.getErrorCode(), ex.getMessage())));
        } finally {
            SecurityContextHolder.clearContext();
            UserContext.clear();
            TenantContext.clear();
        }
    }
}
