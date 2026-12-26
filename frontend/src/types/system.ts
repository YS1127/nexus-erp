import type { CommonStatus, DataScope, TenantStatus } from './auth'
import type { PageQuery } from './api'

export interface SysTenant {
  id: number
  tenantCode: string
  tenantName: string
  status: TenantStatus
  expiredAt?: string | null
  createdAt?: string
  updatedAt?: string
}

export interface SysTenantPayload {
  id?: number
  tenantCode: string
  tenantName: string
  status: TenantStatus
  expiredAt?: string | null
}

export interface SysTenantQuery extends PageQuery {
  keyword?: string
  status?: TenantStatus | ''
}

export interface SysDept {
  id: number
  parentId: number
  ancestors: string
  deptName: string
  sortOrder: number
  status: CommonStatus
  children?: SysDept[]
}

export interface SysDeptPayload {
  id?: number
  parentId: number
  deptName: string
  sortOrder: number
  status: CommonStatus
}

export interface SysPermission {
  id: number
  permCode: string
  permName: string
  module: string
  type: 'MENU' | 'BUTTON' | 'API'
}

export interface SysRole {
  id: number
  tenantId?: number
  roleCode: string
  roleName: string
  dataScope: DataScope
  status: CommonStatus
  createdAt?: string
  updatedAt?: string
}

export interface SysRolePayload {
  id?: number
  roleCode: string
  roleName: string
  dataScope: DataScope
  status: CommonStatus
  permissionIds: number[]
}

export interface SysUser {
  id: number
  tenantId: number
  deptId: number
  username: string
  realName: string
  phone?: string
  email?: string
  status: CommonStatus
  roleIds: number[]
  createdAt: string
}

export interface SysUserPayload {
  id?: number
  deptId: number | undefined
  username: string
  password?: string
  realName: string
  phone?: string
  email?: string
  status: CommonStatus
  roleIds: number[]
}

export interface SysUserQuery extends PageQuery {
  deptId?: number
  keyword?: string
}

export interface SysOperationLog {
  id: number
  tenantId: number
  userId: number
  deptId: number
  module: string
  action: string
  method: string
  requestParams: string
  status: 'SUCCESS' | 'FAILED'
  errorMsg?: string
  costMs: number
  ip: string
  createdAt: string
}

export interface SysOperationLogQuery extends PageQuery {
  module?: string
  status?: 'SUCCESS' | 'FAILED' | ''
}
