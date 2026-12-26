package com.nexus.erp.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexus.erp.common.context.DataScopeEnum;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.context.TenantContext;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.security.jwt.JwtProperties;
import com.nexus.erp.security.jwt.JwtTokenProvider;
import com.nexus.erp.system.dto.LoginRequest;
import com.nexus.erp.system.dto.LoginResponse;
import com.nexus.erp.system.dto.TenantOptionVO;
import com.nexus.erp.system.entity.SysRole;
import com.nexus.erp.system.entity.SysTenant;
import com.nexus.erp.system.entity.SysUser;
import com.nexus.erp.system.mapper.SysPermissionMapper;
import com.nexus.erp.system.mapper.SysRoleMapper;
import com.nexus.erp.system.mapper.SysTenantMapper;
import com.nexus.erp.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysTenantMapper tenantMapper;
    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysPermissionMapper permissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final JwtProperties jwtProperties;

    public List<TenantOptionVO> listActiveTenants() {
        List<SysTenant> tenants = tenantMapper.selectList(
                new LambdaQueryWrapper<SysTenant>()
                        .eq(SysTenant::getStatus, "ACTIVE")
                        .orderByAsc(SysTenant::getId)
        );
        return tenants.stream()
                .map(t -> new TenantOptionVO(t.getId(), t.getTenantCode(), t.getTenantName()))
                .toList();
    }

    public LoginResponse login(LoginRequest request) {
        SysTenant tenant = tenantMapper.selectOne(
                new LambdaQueryWrapper<SysTenant>()
                        .eq(SysTenant::getTenantCode, request.getTenantCode())
        );
        if (tenant == null || !"ACTIVE".equalsIgnoreCase(tenant.getStatus())
                || (tenant.getExpiredAt() != null && tenant.getExpiredAt().isBefore(LocalDateTime.now()))) {
            throw new BizException(ErrorCode.TENANT_UNAVAILABLE);
        }

        return TenantContext.runWithTenant(tenant.getId(), () -> {
            SysUser user = userMapper.selectOne(
                    new LambdaQueryWrapper<SysUser>()
                            .eq(SysUser::getUsername, request.getUsername())
            );
            if (user == null || !passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
                throw new BizException(ErrorCode.INVALID_CREDENTIALS);
            }
            if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
                throw new BizException(ErrorCode.FORBIDDEN, "User account is disabled");
            }

            List<SysRole> roles = roleMapper.selectActiveRolesByUserId(user.getId());
            Set<String> roleCodes = new LinkedHashSet<>();
            DataScopeEnum broadestScope = DataScopeEnum.SELF;
            for (SysRole role : roles) {
                roleCodes.add(role.getRoleCode());
                broadestScope = DataScopeEnum.broadest(broadestScope, DataScopeEnum.fromCode(role.getDataScope()));
            }

            Set<String> permissions = TenantContext.runWithoutTenant(
                    () -> permissionMapper.selectPermCodesByUserId(tenant.getId(), user.getId())
            );

            LoginUser loginUser = LoginUser.builder()
                    .userId(user.getId())
                    .tenantId(tenant.getId())
                    .deptId(user.getDeptId())
                    .username(user.getUsername())
                    .realName(user.getRealName())
                    .roles(roleCodes)
                    .permissions(permissions != null ? permissions : Set.of())
                    .dataScope(broadestScope)
                    .build();

            String token = jwtTokenProvider.generateToken(loginUser);
            return LoginResponse.builder()
                    .accessToken(token)
                    .tokenType("Bearer")
                    .expiresIn(jwtProperties.getExpirationSeconds())
                    .user(loginUser)
                    .build();
        });
    }

    public LoginUser currentUser() {
        LoginUser user = UserContext.get();
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return user;
    }

    public void changePassword(String oldPassword, String newPassword) {
        LoginUser current = currentUser();
        SysUser user = userMapper.selectById(current.getUserId());
        if (user == null) {
            throw new BizException(ErrorCode.RESOURCE_NOT_FOUND, "User not found");
        }
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "Old password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }
}
