import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse } from '@/types/api'
import { mockAdapter } from '@/mock/handler'

export const IS_MOCK_ENABLED = import.meta.env.VITE_USE_MOCK === 'true'
export const TOKEN_STORAGE_KEY = 'nexus_erp_access_token'

const httpClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api/v1',
  timeout: 15000,
  adapter: IS_MOCK_ENABLED ? mockAdapter : undefined
})

httpClient.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY)
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

httpClient.interceptors.response.use(
  (response) => {
    const payload = response.data as ApiResponse<unknown>
    if (payload && typeof payload.code === 'number') {
      if (payload.code === 0) {
        return payload.data as never
      }
      if (payload.code >= 40100 && payload.code < 40200) {
        localStorage.removeItem(TOKEN_STORAGE_KEY)
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
      }
      ElMessage.error(payload.message || '请求失败')
      return Promise.reject(new Error(payload.message || '请求失败'))
    }
    return response.data as never
  },
  (error) => {
    const status = error?.response?.status
    const msg = error?.response?.data?.message || error?.message || '网络异常，请稍后重试'
    if (status === 401) {
      localStorage.removeItem(TOKEN_STORAGE_KEY)
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export function request<T>(config: AxiosRequestConfig): Promise<T> {
  return httpClient.request(config) as Promise<T>
}
