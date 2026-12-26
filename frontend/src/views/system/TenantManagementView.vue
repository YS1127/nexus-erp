<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { systemApi } from '@/api/system'
import type { TenantStatus } from '@/types/auth'
import type { SysTenant, SysTenantPayload } from '@/types/system'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<SysTenant[]>([])
const total = ref(0)

const query = reactive<{
  keyword: string
  status: TenantStatus | ''
  pageNum: number
  pageSize: number
}>({
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增租户')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysTenantPayload>({
  id: undefined,
  tenantCode: '',
  tenantName: '',
  status: 'ACTIVE',
  expiredAt: null
})

const rules: FormRules = {
  tenantCode: [{ required: true, message: '请输入租户编码', trigger: 'blur' }],
  tenantName: [{ required: true, message: '请输入租户名称', trigger: 'blur' }]
}

async function fetchTenants() {
  loading.value = true
  try {
    const res = await systemApi.getTenants({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword.trim() || undefined,
      status: query.status || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchTenants()
}

function handleReset() {
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchTenants()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增租户'
  Object.assign(form, {
    id: undefined,
    tenantCode: '',
    tenantName: '',
    status: 'ACTIVE' as TenantStatus,
    expiredAt: null
  })
  dialogVisible.value = true
}

function openEdit(row: SysTenant) {
  isEdit.value = true
  dialogTitle.value = `编辑租户 - ${row.tenantName}`
  Object.assign(form, {
    id: row.id,
    tenantCode: row.tenantCode,
    tenantName: row.tenantName,
    status: row.status,
    expiredAt: row.expiredAt || null
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: SysTenantPayload = {
      tenantCode: form.tenantCode.trim(),
      tenantName: form.tenantName.trim(),
      status: form.status,
      expiredAt: form.expiredAt || null
    }
    if (isEdit.value && form.id) {
      await systemApi.updateTenant(form.id, payload)
      ElMessage.success('租户已更新')
    } else {
      await systemApi.createTenant(payload)
      ElMessage.success('租户创建成功')
    }
    dialogVisible.value = false
    fetchTenants()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: SysTenant) {
  try {
    await ElMessageBox.confirm(
      `确认删除租户「${row.tenantName} (${row.tenantCode})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await systemApi.deleteTenant(row.id)
    ElMessage.success('租户已删除')
    fetchTenants()
  } catch {
    // cancelled
  }
}

onMounted(fetchTenants)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="租户管理"
      subtitle="管理 SaaS 平台下的企业租户编码、启用状态与订阅有效期"
    >
      <template #actions>
        <el-button
          v-perm="'system:tenant:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增租户
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索租户编码 / 名称"
              clearable
              style="width: 220px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="状态" clearable style="width: 130px">
              <el-option label="启用 (ACTIVE)" value="ACTIVE" />
              <el-option label="已冻结 (SUSPENDED)" value="SUSPENDED" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="id" label="ID" width="95">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysTenant).id }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="tenantCode" label="租户编码" min-width="140">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysTenant).tenantCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="tenantName" label="租户名称" min-width="180" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as SysTenant).status" />
          </template>
        </el-table-column>
        <el-table-column prop="expiredAt" label="有效期至" width="175">
          <template #default="{ row }">
            {{ (row as SysTenant).expiredAt || '永久有效' }}
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'system:tenant:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as SysTenant)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'system:tenant:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as SysTenant)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="nexus-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="fetchTenants"
          @size-change="fetchTenants"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="租户编码" prop="tenantCode">
          <el-input v-model="form.tenantCode" :disabled="isEdit" placeholder="例如 ACME" />
        </el-form-item>
        <el-form-item label="租户名称" prop="tenantName">
          <el-input v-model="form.tenantName" placeholder="例如 ACME 制造" />
        </el-form-item>
        <el-form-item label="租户状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="SUSPENDED">冻结</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="有效期至">
          <el-date-picker
            v-model="form.expiredAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="留空表示永久有效"
            style="width: 100%"
            clearable
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
