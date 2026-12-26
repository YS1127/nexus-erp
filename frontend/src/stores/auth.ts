import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { authApi } from '@/api/auth'
import { TOKEN_STORAGE_KEY } from '@/api/http'
import type { LoginPayload, TenantOption, UserProfile } from '@/types/auth'

const TENANT_STORAGE_KEY = 'nexus_erp_tenant_info'

function loadCachedTenant(): TenantOption | null {
  try {
    const raw = localStorage.getItem(TENANT_STORAGE_KEY)
    return raw ? (JSON.parse(raw) as TenantOption) : null
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref<string>(localStorage.getItem(TOKEN_STORAGE_KEY) || '')
  const user = ref<UserProfile | null>(null)
  const currentTenant = ref<TenantOption | null>(loadCachedTenant())
  const profileLoaded = ref(false)

  const isAuthenticated = computed(() => Boolean(token.value))
  const isAdmin = computed(() => Boolean(user.value?.roles?.includes('ADMIN')))
  const permissions = computed(() => user.value?.permissions || [])
  const tenantName = computed(() => currentTenant.value?.tenantName || (user.value ? `租户 #${user.value.tenantId}` : ''))
  const tenantCode = computed(() => currentTenant.value?.tenantCode || '')

  function hasPerm(required?: string | string[]): boolean {
    if (!required || (Array.isArray(required) && required.length === 0)) {
      return true
    }
    if (isAdmin.value) {
      return true
    }
    const list = Array.isArray(required) ? required : [required]
    return list.some((code) => permissions.value.includes(code))
  }

  function setTenantInfo(tenant: TenantOption | null) {
    currentTenant.value = tenant
    if (tenant) {
      localStorage.setItem(TENANT_STORAGE_KEY, JSON.stringify(tenant))
    } else {
      localStorage.removeItem(TENANT_STORAGE_KEY)
    }
  }

  async function resolveTenantById(tenantId: number) {
    if (currentTenant.value && currentTenant.value.id === tenantId) return
    try {
      const list = await authApi.getTenants()
      const matched = list.find((t) => t.id === tenantId) || null
      if (matched) setTenantInfo(matched)
    } catch {
      // ignore
    }
  }

  async function login(payload: LoginPayload, tenantOption?: TenantOption) {
    const res = await authApi.login(payload)
    token.value = res.accessToken
    user.value = res.user
    profileLoaded.value = true
    localStorage.setItem(TOKEN_STORAGE_KEY, res.accessToken)
    if (tenantOption) {
      setTenantInfo(tenantOption)
    } else {
      await resolveTenantById(res.user.tenantId)
    }
    return res
  }

  async function fetchProfile() {
    if (!token.value) return null
    const profile = await authApi.getProfile()
    user.value = profile
    profileLoaded.value = true
    await resolveTenantById(profile.tenantId)
    return profile
  }

  async function logout() {
    try {
      if (token.value) {
        await authApi.logout()
      }
    } finally {
      resetSession()
    }
  }

  function resetSession() {
    token.value = ''
    user.value = null
    profileLoaded.value = false
    localStorage.removeItem(TOKEN_STORAGE_KEY)
    setTenantInfo(null)
  }

  return {
    token,
    user,
    currentTenant,
    profileLoaded,
    isAuthenticated,
    isAdmin,
    permissions,
    tenantName,
    tenantCode,
    hasPerm,
    login,
    fetchProfile,
    logout,
    resetSession
  }
})
