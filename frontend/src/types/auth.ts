export type DataScope = 'ALL' | 'DEPT_AND_SUB' | 'DEPT_ONLY' | 'SELF'

export type CommonStatus = 'ACTIVE' | 'DISABLED'

export type TenantStatus = 'ACTIVE' | 'SUSPENDED'

export type EquipmentStatus = 'RUNNING' | 'IDLE' | 'MAINTENANCE' | 'FAULT'

export interface TenantOption {
  id: number
  tenantCode: string
  tenantName: string
}

export interface LoginPayload {
  tenantCode: string
  username: string
  password: string
}

export interface ChangePasswordPayload {
  oldPassword: string
  newPassword: string
}

export interface UserProfile {
  userId: number
  tenantId: number
  deptId: number
  username: string
  realName: string
  roles: string[]
  permissions: string[]
  dataScope: DataScope
}

export interface LoginResult {
  accessToken: string
  tokenType: string
  expiresIn: number
  user: UserProfile
}
