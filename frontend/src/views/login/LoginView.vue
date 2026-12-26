<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Lock, OfficeBuilding, User } from '@element-plus/icons-vue'
import { authApi } from '@/api/auth'
import { IS_MOCK_ENABLED } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import type { TenantOption } from '@/types/auth'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const tenants = ref<TenantOption[]>([])

const form = reactive({
  tenantCode: 'DEMO',
  username: 'admin',
  password: ''
})

const rules: FormRules = {
  tenantCode: [{ required: true, message: '请选择所属租户', trigger: 'change' }],
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

function fillSeedAccount() {
  form.tenantCode = tenants.value[0]?.tenantCode || 'DEMO'
  form.username = 'admin'
  form.password = 'Admin@123'
}

async function handleLogin() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const matchedTenant = tenants.value.find((t) => t.tenantCode === form.tenantCode)
    await authStore.login(
      {
        tenantCode: form.tenantCode,
        username: form.username.trim(),
        password: form.password
      },
      matchedTenant
    )
    ElMessage.success('登录成功')
    const redirect = String(route.query.redirect || '/dashboard')
    router.replace(redirect)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  try {
    tenants.value = await authApi.getTenants()
    if (tenants.value.length > 0 && !tenants.value.some((t) => t.tenantCode === form.tenantCode)) {
      form.tenantCode = tenants.value[0].tenantCode
    }
  } catch {
    // handled by interceptor
  }
})
</script>

<template>
  <div class="login-page">
    <div class="login-left">
      <div class="left-inner">
        <div class="hero-badge">Enterprise Digital Ecosystem · Phase 1</div>
        <h1 class="hero-title">Nexus ERP</h1>
        <p class="hero-desc">
          面向现代制造企业的多租户 SaaS 数字化经营中枢。覆盖采购、多层 BOM 生产、精细库存、销售履约与财务核算全链路。
        </p>

        <div class="feature-list">
          <div class="feature-item">
            <span class="dot" />
            <div>
              <div class="f-title">多租户逻辑隔离 + 4 级 Data Scope</div>
              <div class="f-sub">租户级数据隔离，支持全租户 / 本部门及下级 / 仅本部门 / 仅本人</div>
            </div>
          </div>
          <div class="feature-item">
            <span class="dot" />
            <div>
              <div class="f-title">动态 RBAC 路由与按钮级权限</div>
              <div class="f-sub">基于三段式权限码与 ADMIN 角色实时控制菜单可见性与操作按钮</div>
            </div>
          </div>
          <div class="feature-item">
            <span class="dot" />
            <div>
              <div class="f-title">工厂主数据与生态集成底座</div>
              <div class="f-sub">统一管理车间、生产线与设备档案，为 Nexus IoT / AI / Mall 奠定基础</div>
            </div>
          </div>
        </div>
      </div>
    </div>

    <div class="login-right">
      <div class="login-card">
        <div class="card-head">
          <h2>欢迎登录 Nexus ERP</h2>
          <p>请选择企业租户并输入您的账号密码</p>
        </div>

        <el-form
          ref="formRef"
          :model="form"
          :rules="rules"
          label-position="top"
          size="large"
          @keyup.enter="handleLogin"
        >
          <el-form-item label="企业租户" prop="tenantCode">
            <el-select
              v-model="form.tenantCode"
              placeholder="请选择租户"
              filterable
              allow-create
              style="width: 100%"
            >
              <template #prefix>
                <el-icon><OfficeBuilding /></el-icon>
              </template>
              <el-option
                v-for="t in tenants"
                :key="t.tenantCode"
                :label="`${t.tenantName} (${t.tenantCode})`"
                :value="t.tenantCode"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="登录账号" prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              :prefix-icon="User"
              clearable
            />
          </el-form-item>

          <el-form-item label="登录密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入密码"
              :prefix-icon="Lock"
            />
          </el-form-item>

          <el-button
            type="primary"
            :loading="loading"
            class="login-btn"
            @click="handleLogin"
          >
            登录系统
          </el-button>
        </el-form>

        <div class="demo-box">
          <div class="demo-title">
            {{ IS_MOCK_ENABLED ? 'Mock 演示模式' : '后端默认种子账号' }}：
            <span class="mono-text">DEMO / admin / Admin@123</span>
          </div>
          <el-button size="small" plain type="primary" @click="fillSeedAccount">
            一键填充演示账号
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  background: #f8fafc;
}

.login-left {
  background: linear-gradient(145deg, #0f172a 0%, #1e3a8a 60%, #1d4ed8 100%);
  color: #f8fafc;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 48px;
}

.left-inner {
  max-width: 520px;
}

.hero-badge {
  display: inline-block;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
  font-size: 12px;
  letter-spacing: 0.4px;
  margin-bottom: 20px;
}

.hero-title {
  margin: 0;
  font-size: 42px;
  font-weight: 700;
  letter-spacing: -0.5px;
}

.hero-desc {
  margin: 16px 0 36px;
  font-size: 15px;
  line-height: 1.7;
  color: #cbd5e1;
}

.feature-list {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.feature-item {
  display: flex;
  align-items: flex-start;
  gap: 14px;
}

.dot {
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: #60a5fa;
  margin-top: 6px;
  flex-shrink: 0;
}

.f-title {
  font-weight: 600;
  font-size: 14.5px;
}

.f-sub {
  font-size: 13px;
  color: #94a3b8;
  margin-top: 4px;
}

.login-right {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px;
}

.login-card {
  width: 100%;
  max-width: 430px;
  background: #ffffff;
  border: 1px solid var(--nexus-border);
  border-radius: 14px;
  padding: 36px 32px;
  box-shadow: 0 10px 30px rgba(15, 23, 42, 0.06);
}

.card-head h2 {
  margin: 0;
  font-size: 22px;
  color: var(--nexus-text);
}

.card-head p {
  margin: 6px 0 24px;
  font-size: 13.5px;
  color: var(--nexus-text-secondary);
}

.login-btn {
  width: 100%;
  margin-top: 8px;
  height: 44px;
  font-size: 15px;
}

.demo-box {
  margin-top: 22px;
  padding-top: 16px;
  border-top: 1px dashed var(--nexus-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.demo-title {
  font-size: 12px;
  color: var(--nexus-text-secondary);
}

@media (max-width: 900px) {
  .login-page {
    grid-template-columns: 1fr;
  }
  .login-left {
    display: none;
  }
}
</style>
