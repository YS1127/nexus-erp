package com.nexus.erp.security.datascope;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.nexus.erp.common.context.DataScopeEnum;
import com.nexus.erp.common.context.LoginUser;
import com.nexus.erp.common.context.UserContext;
import org.springframework.util.StringUtils;

/**
 * Generates and applies role-based DataScope SQL predicates:
 * - ALL: no restriction (tenant isolation still applies)
 * - DEPT_AND_SUB: dept_id in current dept or any descendant dept via sys_dept.ancestors
 * - DEPT_ONLY: dept_id = current user's deptId
 * - SELF: owner_id = userId OR created_by = userId
 */
public final class DataScopeHelper {

    private DataScopeHelper() {
    }

    public static <T> void apply(LambdaQueryWrapper<T> wrapper) {
        apply(wrapper, "dept_id", "owner_id", "created_by");
    }

    public static <T> void apply(LambdaQueryWrapper<T> wrapper,
                                 String deptColumn,
                                 String ownerColumn,
                                 String createdByColumn) {
        String condition = buildCondition(UserContext.get(), null, deptColumn, ownerColumn, createdByColumn);
        if (StringUtils.hasText(condition)) {
            wrapper.apply(condition);
        }
    }

    public static <T> void apply(QueryWrapper<T> wrapper,
                                 String deptColumn,
                                 String ownerColumn,
                                 String createdByColumn) {
        String condition = buildCondition(UserContext.get(), null, deptColumn, ownerColumn, createdByColumn);
        if (StringUtils.hasText(condition)) {
            wrapper.apply(condition);
        }
    }

    public static String buildCondition(LoginUser user,
                                        String tableAlias,
                                        String deptColumn,
                                        String ownerColumn,
                                        String createdByColumn) {
        if (user == null) {
            return "1 = 0";
        }
        DataScopeEnum scope = user.getDataScope() != null ? user.getDataScope() : DataScopeEnum.SELF;
        if (scope == DataScopeEnum.ALL) {
            return null;
        }

        String prefix = StringUtils.hasText(tableAlias) ? tableAlias + "." : "";
        Long tenantId = user.getTenantId();
        Long deptId = user.getDeptId();
        Long userId = user.getUserId();

        return switch (scope) {
            case ALL -> null;
            case DEPT_AND_SUB -> {
                if (deptId == null || !StringUtils.hasText(deptColumn)) {
                    yield buildSelfCondition(prefix, ownerColumn, createdByColumn, userId);
                }
                yield String.format(
                        "%s%s IN (SELECT id FROM sys_dept WHERE tenant_id = %d AND deleted = 0 AND (id = %d OR FIND_IN_SET(%d, ancestors) > 0))",
                        prefix, deptColumn, tenantId, deptId, deptId
                );
            }
            case DEPT_ONLY -> {
                if (deptId == null || !StringUtils.hasText(deptColumn)) {
                    yield buildSelfCondition(prefix, ownerColumn, createdByColumn, userId);
                }
                yield String.format("%s%s = %d", prefix, deptColumn, deptId);
            }
            case SELF -> buildSelfCondition(prefix, ownerColumn, createdByColumn, userId);
        };
    }

    private static String buildSelfCondition(String prefix, String ownerColumn, String createdByColumn, Long userId) {
        if (userId == null) {
            return "1 = 0";
        }
        boolean hasOwner = StringUtils.hasText(ownerColumn);
        boolean hasCreator = StringUtils.hasText(createdByColumn);
        if (hasOwner && hasCreator) {
            return String.format("(%s%s = %d OR %s%s = %d)", prefix, ownerColumn, userId, prefix, createdByColumn, userId);
        }
        if (hasOwner) {
            return String.format("%s%s = %d", prefix, ownerColumn, userId);
        }
        if (hasCreator) {
            return String.format("%s%s = %d", prefix, createdByColumn, userId);
        }
        return "1 = 0";
    }
}
