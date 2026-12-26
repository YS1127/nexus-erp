<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter, type RouteRecordRaw } from 'vue-router'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import {
  Expand,
  Fold,
  SwitchButton,
  OfficeBuilding,
  ArrowDown,
  Lock
} from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'
import { useAppStore } from '@/stores/app'
import { menuRoutes } from '@/router/routes'
import { IS_MOCK_ENABLED } from '@/api/http'
import { authApi } from '@/api/auth'
import DataScopeTag from '@/components/DataScopeTag.vue'

interface MenuItem {
  path: string
  title: string
  icon?: string
  children?: MenuItem[]
}

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const appStore = useAppStore()

const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwdFormRef = ref<FormInstance>()
const pwdForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const pwdRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度需在 6 到 64 个字符之间', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== pwdForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

function openChangePassword() {
  pwdForm.oldPassword = ''
  pwdForm.newPassword = ''
  pwdForm.confirmPassword = ''
  pwdVisible.value = true
}

async function handleChangePassword() {
  const valid = await pwdFormRef.value?.validate().catch(() => false)
  if (!valid) return

  pwdLoading.value = true
  try {
    await authApi.changePassword({
      oldPassword: pwdForm.oldPassword,
      newPassword: pwdForm.newPassword
    })
    ElMessage.success('密码修改成功，请使用新密码重新登录')
    pwdVisible.value = false
    await authStore.logout()
    router.replace('/login')
  } finally {
    pwdLoading.value = false
  }
}

function filterMenu(routes: RouteRecordRaw[], parentPath = ''): MenuItem[] {
  const result: MenuItem[] = []
  for (const r of routes) {
    const meta = r.meta || {}
    if (meta.hidden) continue
    if (meta.perm && !authStore.hasPerm(meta.perm)) continue

    const fullPath = parentPath
      ? `${parentPath.replace(/\/$/, '')}/${r.path.replace(/^\//, '')}`
      : `/${r.path.replace(/^\//, '')}`

    if (r.children && r.children.length > 0) {
      const children = filterMenu(r.children, fullPath)
      if (children.length > 0) {
        result.push({
          path: fullPath,
          title: meta.title || r.name?.toString() || fullPath,
          icon: meta.icon,
          children
        })
      }
    } else {
      result.push({
        path: fullPath,
        title: meta.title || r.name?.toString() || fullPath,
        icon: meta.icon
      })
    }
  }
  return result
}

const visibleMenus = computed(() => filterMenu(menuRoutes))
const activeMenu = computed(() => route.path)

const breadcrumbs = computed(() =>
  route.matched
    .filter((m) => m.meta?.title && m.path !== '/')
    .map((m) => ({
      path: m.path,
      title: String(m.meta.title)
    }))
)

async function handleLogout() {
  try {
    await ElMessageBox.confirm('确定要退出当前账号吗？', '退出确认', {
      confirmButtonText: '退出登录',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await authStore.logout()
    router.replace('/login')
  } catch {
    // cancelled
  }
}
</script>

<template>
  <el-container class="layout-root">
    <el-aside
      class="layout-sidebar"
      :width="appStore.sidebarCollapsed ? '64px' : '232px'"
    >
      <div class="sidebar-brand" @click="router.push('/dashboard')">
        <div class="brand-logo">N</div>
        <div v-show="!appStore.sidebarCollapsed" class="brand-text">
          <div class="brand-title">Nexus ERP</div>
          <div class="brand-sub">Enterprise Digital OS</div>
        </div>
      </div>

      <el-scrollbar class="sidebar-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="appStore.sidebarCollapsed"
          :collapse-transition="false"
          router
          background-color="#0f172a"
          text-color="#cbd5e1"
          active-text-color="#ffffff"
          class="sidebar-menu"
        >
          <template v-for="item in visibleMenus" :key="item.path">
            <el-sub-menu v-if="item.children?.length" :index="item.path">
              <template #title>
                <el-icon v-if="item.icon">
                  <component :is="item.icon" />
                </el-icon>
                <span>{{ item.title }}</span>
              </template>
              <el-menu-item
                v-for="child in item.children"
                :key="child.path"
                :index="child.path"
              >
                <el-icon v-if="child.icon">
                  <component :is="child.icon" />
                </el-icon>
                <template #title>{{ child.title }}</template>
              </el-menu-item>
            </el-sub-menu>

            <el-menu-item v-else :index="item.path">
              <el-icon v-if="item.icon">
                <component :is="item.icon" />
              </el-icon>
              <template #title>{{ item.title }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>
    </el-aside>

    <el-container class="layout-main-wrap">
      <el-header class="layout-header">
        <div class="header-left">
          <el-button
            text
            class="collapse-btn"
            @click="appStore.toggleSidebar"
          >
            <el-icon :size="18">
              <Expand v-if="appStore.sidebarCollapsed" />
              <Fold v-else />
            </el-icon>
          </el-button>

          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item v-for="bc in breadcrumbs" :key="bc.path">
              {{ bc.title }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="header-right">
          <el-tag
            v-if="IS_MOCK_ENABLED"
            type="warning"
            effect="light"
            size="small"
            round
          >
            Mock 模式
          </el-tag>

          <div class="tenant-pill" v-if="authStore.tenantName">
            <el-icon><OfficeBuilding /></el-icon>
            <span>{{ authStore.tenantName }}</span>
            <span v-if="authStore.tenantCode" class="tenant-code mono-text">
              {{ authStore.tenantCode }}
            </span>
          </div>

          <DataScopeTag v-if="authStore.user?.dataScope" :scope="authStore.user.dataScope" />

          <el-dropdown trigger="click">
            <div class="user-trigger">
              <el-avatar :size="30" class="user-avatar">
                {{ authStore.user?.realName?.slice(0, 1) || 'U' }}
              </el-avatar>
              <div class="user-meta">
                <span class="user-name">{{ authStore.user?.realName }}</span>
                <span class="user-role">{{ authStore.user?.roles?.[0] || 'USER' }}</span>
              </div>
              <el-icon><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  账号：{{ authStore.user?.username }}
                </el-dropdown-item>
                <el-dropdown-item @click="openChangePassword">
                  <el-icon><Lock /></el-icon>
                  修改密码
                </el-dropdown-item>
                <el-dropdown-item divided @click="handleLogout">
                  <el-icon><SwitchButton /></el-icon>
                  退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>

      <el-main class="layout-content">
        <router-view />
      </el-main>
    </el-container>

    <el-dialog v-model="pwdVisible" title="修改当前账号密码" width="440px" destroy-on-close>
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="88px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6~64位字符" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="handleChangePassword">确认修改</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<style scoped>
.layout-root {
  width: 100%;
  height: 100vh;
  overflow: hidden;
}

.layout-sidebar {
  background: var(--nexus-sidebar-bg);
  transition: width 0.2s ease;
  display: flex;
  flex-direction: column;
  border-right: 1px solid #1e293b;
}

.sidebar-brand {
  height: 60px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 0 16px;
  cursor: pointer;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  flex-shrink: 0;
}

.brand-logo {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  background: linear-gradient(135deg, #3b82f6, #1d4ed8);
  color: #fff;
  font-weight: 700;
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.brand-title {
  color: #f8fafc;
  font-size: 15px;
  font-weight: 600;
  line-height: 1.2;
}

.brand-sub {
  color: #94a3b8;
  font-size: 11px;
  margin-top: 2px;
}

.sidebar-scroll {
  flex: 1;
}

.sidebar-menu {
  border-right: none;
  padding: 8px 0;
}

:deep(.sidebar-menu .el-menu-item.is-active) {
  background-color: var(--nexus-sidebar-active) !important;
  font-weight: 500;
}

:deep(.sidebar-menu .el-menu-item:hover),
:deep(.sidebar-menu .el-sub-menu__title:hover) {
  background-color: var(--nexus-sidebar-hover) !important;
}

.layout-main-wrap {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  background: var(--nexus-bg);
}

.layout-header {
  height: 60px;
  background: var(--nexus-surface);
  border-bottom: 1px solid var(--nexus-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  flex-shrink: 0;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.collapse-btn {
  padding: 6px;
  color: var(--nexus-text-secondary);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.tenant-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 5px 10px;
  border-radius: 999px;
  background: #eff6ff;
  color: #1e40af;
  font-size: 12.5px;
  font-weight: 500;
}

.tenant-code {
  color: #60a5fa;
  font-size: 11.5px;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 8px;
  border-radius: 8px;
  transition: background 0.15s;
}

.user-trigger:hover {
  background: #f8fafc;
}

.user-avatar {
  background: #2563eb;
  color: #fff;
  font-weight: 600;
}

.user-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.user-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--nexus-text);
}

.user-role {
  font-size: 11px;
  color: var(--nexus-text-secondary);
}

.layout-content {
  padding: 20px;
  overflow-y: auto;
}
</style>
