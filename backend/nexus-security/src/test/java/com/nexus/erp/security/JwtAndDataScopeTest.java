package com.nexus.erp.security;

import com.nexus.erp.common.context.DataScopeEnum;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.context.UserContext;
import com.nexus.erp.common.exception.BizException;
import com.nexus.erp.common.exception.ErrorCode;
import com.nexus.erp.security.auth.PermissionService;
import com.nexus.erp.security.datascope.DataScopeHelper;
import com.nexus.erp.security.jwt.JwtProperties;
import com.nexus.erp.security.jwt.JwtTokenProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtAndDataScopeTest {

    @AfterEach
    void cleanup() {
        UserContext.clear();
    }

    @Test
    void jwtGenerateAndParseRoundTrip() {
        JwtProperties props = new JwtProperties();
        props.setSecret("test-secret-key-at-least-32-characters-long-2026");
        props.setExpirationSeconds(3600);
        JwtTokenProvider provider = new JwtTokenProvider(props);

        LoginUser source = LoginUser.builder()
                .userId(100101L)
                .tenantId(1001L)
                .deptId(100102L)
                .username("alice")
                .realName("Alice")
                .roles(Set.of("DEPT_MANAGER"))
                .dataScope(DataScopeEnum.DEPT_AND_SUB)
                .build();

        String token = provider.generateToken(source);
        LoginUser parsed = provider.parseToken(token);

        assertThat(parsed.getUserId()).isEqualTo(100101L);
        assertThat(parsed.getTenantId()).isEqualTo(1001L);
        assertThat(parsed.getDeptId()).isEqualTo(100102L);
        assertThat(parsed.getUsername()).isEqualTo("alice");
        assertThat(parsed.getRoles()).containsExactly("DEPT_MANAGER");
        assertThat(parsed.getDataScope()).isEqualTo(DataScopeEnum.DEPT_AND_SUB);
    }

    @Test
    void invalidJwtShouldThrowTokenInvalid() {
        JwtProperties props = new JwtProperties();
        JwtTokenProvider provider = new JwtTokenProvider(props);

        assertThatThrownBy(() -> provider.parseToken("not.a.valid.jwt"))
                .isInstanceOf(BizException.class)
                .extracting(ex -> ((BizException) ex).getErrorCode())
                .isEqualTo(ErrorCode.TOKEN_INVALID);
    }

    @Test
    void permissionServiceShouldRespectAdminAndExplicitPerms() {
        PermissionService ss = new PermissionService();

        UserContext.set(LoginUser.builder()
                .userId(1L)
                .roles(Set.of("STAFF"))
                .permissions(Set.of("sales:order:view"))
                .build());
        assertThat(ss.hasPerm("sales:order:view")).isTrue();
        assertThat(ss.hasPerm("sales:order:approve")).isFalse();

        UserContext.set(LoginUser.builder()
                .userId(2L)
                .roles(Set.of("ADMIN"))
                .permissions(Set.of())
                .build());
        assertThat(ss.hasPerm("sales:order:approve")).isTrue();
    }

    @Test
    void dataScopeHelperShouldGenerateExpectedSqlForAllFourScopes() {
        LoginUser base = LoginUser.builder()
                .userId(500L)
                .tenantId(1001L)
                .deptId(200L)
                .build();

        base.setDataScope(DataScopeEnum.ALL);
        assertThat(DataScopeHelper.buildCondition(base, "t", "dept_id", "owner_id", "created_by"))
                .isNull();

        base.setDataScope(DataScopeEnum.DEPT_AND_SUB);
        assertThat(DataScopeHelper.buildCondition(base, "t", "dept_id", "owner_id", "created_by"))
                .contains("t.dept_id IN (SELECT id FROM sys_dept WHERE tenant_id = 1001")
                .contains("FIND_IN_SET(200, ancestors) > 0");

        base.setDataScope(DataScopeEnum.DEPT_ONLY);
        assertThat(DataScopeHelper.buildCondition(base, "t", "dept_id", "owner_id", "created_by"))
                .isEqualTo("t.dept_id = 200");

        base.setDataScope(DataScopeEnum.SELF);
        assertThat(DataScopeHelper.buildCondition(base, "t", "dept_id", "owner_id", "created_by"))
                .isEqualTo("(t.owner_id = 500 OR t.created_by = 500)");
    }
}
