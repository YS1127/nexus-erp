<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { masterApi } from '@/api/master'
import { systemApi } from '@/api/system'
import { useAuthStore } from '@/stores/auth'
import type { CommonStatus } from '@/types/auth'
import type { MdWorkshop, MdWorkshopPayload } from '@/types/master'
import type { SysUser } from '@/types/system'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const authStore = useAuthStore()
const loading = ref(false)
const tableData = ref<MdWorkshop[]>([])
const total = ref(0)
const users = ref<SysUser[]>([])

const userNameMap = computed(() => {
  const map = new Map<number, string>()
  users.value.forEach((u) => map.set(u.id, `${u.realName} (${u.username})`))
  return map
})

const query = reactive<{
  keyword: string
  status: CommonStatus | ''
  pageNum: number
  pageSize: number
}>({
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增车间')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<MdWorkshopPayload>({
  id: undefined,
  workshopCode: '',
  workshopName: '',
  managerId: null,
  status: 'ACTIVE'
})

const rules: FormRules = {
  workshopCode: [{ required: true, message: '请输入车间编码', trigger: 'blur' }],
  workshopName: [{ required: true, message: '请输入车间名称', trigger: 'blur' }]
}

async function fetchWorkshops() {
  loading.value = true
  try {
    const res = await masterApi.getWorkshops({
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

async function loadUsers() {
  if (!authStore.hasPerm('system:user:view')) return
  try {
    const res = await systemApi.getUsers({ pageNum: 1, pageSize: 200 })
    users.value = res.records
  } catch {
    // optional
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchWorkshops()
}

function handleReset() {
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchWorkshops()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增车间'
  Object.assign(form, {
    id: undefined,
    workshopCode: '',
    workshopName: '',
    managerId: null,
    status: 'ACTIVE' as CommonStatus
  })
  dialogVisible.value = true
}

function openEdit(row: MdWorkshop) {
  isEdit.value = true
  dialogTitle.value = `编辑车间 - ${row.workshopName}`
  Object.assign(form, {
    id: row.id,
    workshopCode: row.workshopCode,
    workshopName: row.workshopName,
    managerId: row.managerId ?? null,
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: MdWorkshopPayload = {
      workshopCode: form.workshopCode.trim(),
      workshopName: form.workshopName.trim(),
      managerId: form.managerId ?? null,
      status: form.status
    }
    if (isEdit.value && form.id) {
      await masterApi.updateWorkshop(form.id, payload)
      ElMessage.success('车间已更新')
    } else {
      await masterApi.createWorkshop(payload)
      ElMessage.success('车间创建成功')
    }
    dialogVisible.value = false
    fetchWorkshops()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: MdWorkshop) {
  try {
    await ElMessageBox.confirm(
      `确认删除车间「${row.workshopName} (${row.workshopCode})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await masterApi.deleteWorkshop(row.id)
    ElMessage.success('车间已删除')
    fetchWorkshops()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  await Promise.all([loadUsers(), fetchWorkshops()])
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="车间管理"
      subtitle="维护工厂车间主数据与负责人信息，作为生产线与设备档案的顶层归属"
    >
      <template #actions>
        <el-button
          v-perm="'master:workshop:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增车间
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索车间编码 / 名称"
              clearable
              style="width: 220px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
              <el-option label="启用" value="ACTIVE" />
              <el-option label="停用" value="DISABLED" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="workshopCode" label="车间编码" min-width="140">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as MdWorkshop).workshopCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="workshopName" label="车间名称" min-width="180" />
        <el-table-column label="负责人" min-width="150">
          <template #default="{ row }">
            <template v-if="(row as MdWorkshop).managerId">
              {{ userNameMap.get((row as MdWorkshop).managerId!) || `#${(row as MdWorkshop).managerId}` }}
            </template>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as MdWorkshop).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'master:workshop:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as MdWorkshop)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'master:workshop:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as MdWorkshop)"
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
          @current-change="fetchWorkshops"
          @size-change="fetchWorkshops"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="车间编码" prop="workshopCode">
          <el-input v-model="form.workshopCode" :disabled="isEdit" placeholder="例如 WS-01" />
        </el-form-item>
        <el-form-item label="车间名称" prop="workshopName">
          <el-input v-model="form.workshopName" placeholder="例如 一号总装车间" />
        </el-form-item>
        <el-form-item label="负责人">
          <el-select
            v-if="users.length > 0"
            v-model="form.managerId"
            placeholder="请选择负责人（可选）"
            clearable
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="u in users"
              :key="u.id"
              :label="`${u.realName} (${u.username})`"
              :value="u.id"
            />
          </el-select>
          <el-input-number
            v-else
            v-model="form.managerId"
            :min="1"
            placeholder="负责人用户 ID"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="DISABLED">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.muted {
  color: #94a3b8;
}
</style>
