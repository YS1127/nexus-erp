package com.nexus.erp.security.jwt;

import com.nexus.erp.common.context.DataScopeEnum;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private final JwtProperties properties;

    public String generateToken(LoginUser user) {
        Instant now = Instant.now();
        Instant expiry = now.plusSeconds(properties.getExpirationSeconds());

        return Jwts.builder()
                .subject(String.valueOf(user.getUserId()))
                .claim("userId", user.getUserId())
                .claim("tenantId", user.getTenantId())
                .claim("deptId", user.getDeptId())
                .claim("username", user.getUsername())
                .claim("realName", user.getRealName())
                .claim("roles", user.getRoles())
                .claim("dataScope", user.getDataScope() != null ? user.getDataScope().name() : DataScopeEnum.SELF.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .signWith(signingKey())
                .compact();
    }

    public LoginUser parseToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            Long userId = toLong(claims.get("userId"));
            Long tenantId = toLong(claims.get("tenantId"));
            Long deptId = toLong(claims.get("deptId"));
            String username = claims.get("username", String.class);
            String realName = claims.get("realName", String.class);
            String dataScopeStr = claims.get("dataScope", String.class);

            Set<String> roles = new LinkedHashSet<>();
            Object rolesObj = claims.get("roles");
            if (rolesObj instanceof Collection<?> col) {
                for (Object item : col) {
                    if (item != null) {
                        roles.add(item.toString());
                    }
                }
            }

            return LoginUser.builder()
                    .userId(userId)
                    .tenantId(tenantId)
                    .deptId(deptId)
                    .username(username)
                    .realName(realName)
                    .roles(roles)
                    .permissions(Collections.emptySet())
                    .dataScope(DataScopeEnum.fromCode(dataScopeStr))
                    .build();
        } catch (ExpiredJwtException ex) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED, "JWT token has expired", ex);
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BizException(ErrorCode.TOKEN_INVALID, "Invalid JWT token", ex);
        }
    }

    private SecretKey signingKey() {
        byte[] keyBytes = properties.getSecret().getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private Long toLong(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Number num) {
            return num.longValue();
        }
        return Long.parseLong(val.toString());
    }
}
