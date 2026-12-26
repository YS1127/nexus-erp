import { request } from './http'
import type { PageResult } from '@/types/api'
import type {
  SysDept,
  SysDeptPayload,
  SysOperationLog,
  SysOperationLogQuery,
  SysPermission,
  SysRole,
  SysRolePayload,
  SysTenant,
  SysTenantPayload,
  SysTenantQuery,
  SysUser,
  SysUserPayload,
  SysUserQuery
} from '@/types/system'

export const systemApi = {
  // 2.1 租户管理
  getTenants(params: SysTenantQuery) {
    return request<PageResult<SysTenant>>({
      url: '/system/tenants',
      method: 'GET',
      params
    })
  },
  createTenant(data: SysTenantPayload) {
    return request<number>({
      url: '/system/tenants',
      method: 'POST',
      data
    })
  },
  updateTenant(id: number, data: SysTenantPayload) {
    return request<null>({
      url: `/system/tenants/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteTenant(id: number) {
    return request<null>({
      url: `/system/tenants/${id}`,
      method: 'DELETE'
    })
  },

  // 2.2 部门管理
  getDeptTree() {
    return request<SysDept[]>({
      url: '/system/depts/tree',
      method: 'GET'
    })
  },
  createDept(data: SysDeptPayload) {
    return request<number>({
      url: '/system/depts',
      method: 'POST',
      data
    })
  },
  updateDept(id: number, data: SysDeptPayload) {
    return request<null>({
      url: `/system/depts/${id}`,
      method: 'PUT',
      data
    })
  },
  deleteDept(id: number) {
    return request<null>({
      url: `/system/depts/${id}`,
      method: 'DELETE'
    })
  },

  // 2.3 用户管理
  getUsers(params: SysUserQuery) {
    return request<PageResult<SysUser>>({
      url: '/system/users',
      method: 'GET',
      params
    })
  },
  createUser(data: SysUserPayload) {
    return request<number>({
      url: '/system/users',
      method: 'POST',
      data
    })
  },
  updateUser(id: number, data: SysUserPayload) {
    return request<null>({
      url: `/system/users/${id}`,
      method: 'PUT',
      data
    })
  },
  resetUserPassword(id: number, newPassword: string) {
    return request<null>({
      url: `/system/users/${id}/reset-password`,
      method: 'PUT',
      data: { newPassword }
    })
  },
  deleteUser(id: number) {
    return request<null>({
      url: `/system/users/${id}`,
      method: 'DELETE'
    })
  },

  // 2.4 角色与权限管理
  getRoles() {
    return request<SysRole[]>({
      url: '/system/roles',
      method: 'GET'
    })
  },
  getRolePermissions(id: number) {
    return request<number[]>({
      url: `/system/roles/${id}/permissions`,
      method: 'GET'
    })
  },
  createRole(data: SysRolePayload) {
    return request<number>({
      url: '/system/roles',
      method: 'POST',
      data
    })
  },
  updateRole(id: number, data: SysRolePayload) {
    return request<null>({
      url: `/system/roles/${id}`,
      method: 'PUT',
      data
    })
  },
  assignRolePermissions(id: number, permissionIds: number[]) {
    return request<null>({
      url: `/system/roles/${id}/permissions`,
      method: 'PUT',
      data: permissionIds
    })
  },
  deleteRole(id: number) {
    return request<null>({
      url: `/system/roles/${id}`,
      method: 'DELETE'
    })
  },
  getPermissions() {
    return request<SysPermission[]>({
      url: '/system/permissions',
      method: 'GET'
    })
  },

  // 2.5 操作审计日志
  getOperationLogs(params: SysOperationLogQuery) {
    return request<PageResult<SysOperationLog>>({
      url: '/system/operation-logs',
      method: 'GET',
      params
    })
  }
}
