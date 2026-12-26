<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { masterApi } from '@/api/master'
import type { CommonStatus } from '@/types/auth'
import type { MdProductionLine, MdProductionLinePayload, MdWorkshop } from '@/types/master'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<MdProductionLine[]>([])
const total = ref(0)
const workshopOptions = ref<MdWorkshop[]>([])

const workshopNameMap = computed(() => {
  const map = new Map<number, string>()
  workshopOptions.value.forEach((w) => map.set(w.id, `${w.workshopName} (${w.workshopCode})`))
  return map
})

const query = reactive<{
  workshopId: number | undefined
  keyword: string
  status: CommonStatus | ''
  pageNum: number
  pageSize: number
}>({
  workshopId: undefined,
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增生产线')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<MdProductionLinePayload>({
  id: undefined,
  workshopId: undefined,
  lineCode: '',
  lineName: '',
  status: 'ACTIVE'
})

const rules: FormRules = {
  workshopId: [{ required: true, message: '请选择所属车间', trigger: 'change' }],
  lineCode: [{ required: true, message: '请输入产线编码', trigger: 'blur' }],
  lineName: [{ required: true, message: '请输入产线名称', trigger: 'blur' }]
}

async function fetchLines() {
  loading.value = true
  try {
    const res = await masterApi.getProductionLines({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      workshopId: query.workshopId,
      keyword: query.keyword.trim() || undefined,
      status: query.status || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function loadWorkshops() {
  workshopOptions.value = await masterApi.getWorkshopOptions()
}

function handleSearch() {
  query.pageNum = 1
  fetchLines()
}

function handleReset() {
  query.workshopId = undefined
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchLines()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增生产线'
  Object.assign(form, {
    id: undefined,
    workshopId: query.workshopId ?? workshopOptions.value[0]?.id,
    lineCode: '',
    lineName: '',
    status: 'ACTIVE' as CommonStatus
  })
  dialogVisible.value = true
}

function openEdit(row: MdProductionLine) {
  isEdit.value = true
  dialogTitle.value = `编辑生产线 - ${row.lineName}`
  Object.assign(form, {
    id: row.id,
    workshopId: row.workshopId,
    lineCode: row.lineCode,
    lineName: row.lineName,
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: MdProductionLinePayload = {
      workshopId: form.workshopId,
      lineCode: form.lineCode.trim(),
      lineName: form.lineName.trim(),
      status: form.status
    }
    if (isEdit.value && form.id) {
      await masterApi.updateProductionLine(form.id, payload)
      ElMessage.success('生产线已更新')
    } else {
      await masterApi.createProductionLine(payload)
      ElMessage.success('生产线创建成功')
    }
    dialogVisible.value = false
    fetchLines()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: MdProductionLine) {
  try {
    await ElMessageBox.confirm(
      `确认删除生产线「${row.lineName} (${row.lineCode})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await masterApi.deleteProductionLine(row.id)
    ElMessage.success('生产线已删除')
    fetchLines()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  await loadWorkshops()
  await fetchLines()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="生产线管理"
      subtitle="按车间维度管理装配线、机加线等生产线主数据，支持与设备档案及工单绑定"
    >
      <template #actions>
        <el-button
          v-perm="'master:line:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增生产线
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.workshopId"
              placeholder="所属车间"
              clearable
              filterable
              style="width: 190px"
              @change="handleSearch"
            >
              <el-option
                v-for="w in workshopOptions"
                :key="w.id"
                :label="`${w.workshopName} (${w.workshopCode})`"
                :value="w.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索产线编码 / 名称"
              clearable
              style="width: 200px"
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
        <el-table-column prop="lineCode" label="产线编码" min-width="130">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as MdProductionLine).lineCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="lineName" label="产线名称" min-width="170" />
        <el-table-column label="所属车间" min-width="190">
          <template #default="{ row }">
            {{ workshopNameMap.get((row as MdProductionLine).workshopId) || `#${(row as MdProductionLine).workshopId}` }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as MdProductionLine).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="150" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'master:line:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as MdProductionLine)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'master:line:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as MdProductionLine)"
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
          @current-change="fetchLines"
          @size-change="fetchLines"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="所属车间" prop="workshopId">
          <el-select v-model="form.workshopId" placeholder="请选择所属车间" filterable style="width: 100%">
            <el-option
              v-for="w in workshopOptions"
              :key="w.id"
              :label="`${w.workshopName} (${w.workshopCode})`"
              :value="w.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="产线编码" prop="lineCode">
          <el-input v-model="form.lineCode" :disabled="isEdit" placeholder="例如 LINE-A" />
        </el-form-item>
        <el-form-item label="产线名称" prop="lineName">
          <el-input v-model="form.lineName" placeholder="例如 A 装配产线" />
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
