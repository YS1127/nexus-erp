import { request } from './http'
import type {
  ChangePasswordPayload,
  LoginPayload,
  LoginResult,
  TenantOption,
  UserProfile
} from '@/types/auth'

export const authApi = {
  getTenants() {
    return request<TenantOption[]>({
      url: '/auth/tenants',
      method: 'GET'
    })
  },
  login(data: LoginPayload) {
    return request<LoginResult>({
      url: '/auth/login',
      method: 'POST',
      data
    })
  },
  getProfile() {
    return request<UserProfile>({
      url: '/auth/me',
      method: 'GET'
    })
  },
  changePassword(data: ChangePasswordPayload) {
    return request<null>({
      url: '/auth/change-password',
      method: 'PUT',
      data
    })
  },
  logout() {
    return request<null>({
      url: '/auth/logout',
      method: 'POST'
    })
  }
}
