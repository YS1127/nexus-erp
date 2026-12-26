<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { procurementApi } from '@/api/procurement'
import type { CommonStatus } from '@/types/auth'
import type { PurSupplier, PurSupplierPayload } from '@/types/procurement'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<PurSupplier[]>([])
const total = ref(0)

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
const dialogTitle = ref('新增供应商')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<PurSupplierPayload>({
  id: undefined,
  supplierCode: '',
  supplierName: '',
  contactName: '',
  phone: '',
  address: '',
  paymentTermsDays: 30,
  status: 'ACTIVE'
})

const rules: FormRules = {
  supplierCode: [{ required: true, message: '请输入供应商编码', trigger: 'blur' }],
  supplierName: [{ required: true, message: '请输入供应商名称', trigger: 'blur' }]
}

async function fetchSuppliers() {
  loading.value = true
  try {
    const res = await procurementApi.getSuppliers({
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
  fetchSuppliers()
}

function handleReset() {
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchSuppliers()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增供应商'
  Object.assign(form, {
    id: undefined,
    supplierCode: '',
    supplierName: '',
    contactName: '',
    phone: '',
    address: '',
    paymentTermsDays: 30,
    status: 'ACTIVE' as CommonStatus
  })
  dialogVisible.value = true
}

function openEdit(row: PurSupplier) {
  isEdit.value = true
  dialogTitle.value = `编辑供应商 - ${row.supplierName}`
  Object.assign(form, {
    id: row.id,
    supplierCode: row.supplierCode,
    supplierName: row.supplierName,
    contactName: row.contactName || '',
    phone: row.phone || '',
    address: row.address || '',
    paymentTermsDays: row.paymentTermsDays ?? 30,
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: PurSupplierPayload = {
      supplierCode: form.supplierCode.trim(),
      supplierName: form.supplierName.trim(),
      contactName: form.contactName?.trim() || undefined,
      phone: form.phone?.trim() || undefined,
      address: form.address?.trim() || undefined,
      paymentTermsDays: form.paymentTermsDays,
      status: form.status
    }
    if (isEdit.value && form.id) {
      await procurementApi.updateSupplier(form.id, payload)
      ElMessage.success('供应商档案已更新')
    } else {
      await procurementApi.createSupplier(payload)
      ElMessage.success('供应商创建成功')
    }
    dialogVisible.value = false
    fetchSuppliers()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: PurSupplier) {
  try {
    await ElMessageBox.confirm(
      `确认删除供应商「${row.supplierName} (${row.supplierCode})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await procurementApi.deleteSupplier(row.id)
    ElMessage.success('供应商已删除')
    fetchSuppliers()
  } catch {
    // cancelled
  }
}

onMounted(fetchSuppliers)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="供应商档案"
      subtitle="维护原材料与委外供应商档案及账期信息，支撑采购下单与 MRP 自动分组生单"
    >
      <template #actions>
        <el-button
          v-perm="'procurement:supplier:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增供应商
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索供应商编码 / 名称 / 联系人"
              clearable
              style="width: 240px"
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
        <el-table-column prop="supplierCode" label="供应商编码" min-width="135">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as PurSupplier).supplierCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="supplierName" label="供应商名称" min-width="175" show-overflow-tooltip />
        <el-table-column prop="contactName" label="联系人" width="110" />
        <el-table-column prop="phone" label="联系电话" width="130" />
        <el-table-column label="账期(天)" width="95" align="center">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as PurSupplier).paymentTermsDays ?? 0 }} 天</span>
          </template>
        </el-table-column>
        <el-table-column prop="address" label="地址" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as PurSupplier).status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'procurement:supplier:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as PurSupplier)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'procurement:supplier:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as PurSupplier)"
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
          @current-change="fetchSuppliers"
          @size-change="fetchSuppliers"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="95px">
        <el-form-item label="供应商编码" prop="supplierCode">
          <el-input v-model="form.supplierCode" :disabled="isEdit" placeholder="例如 SUP-STEEL-01" />
        </el-form-item>
        <el-form-item label="供应商名称" prop="supplierName">
          <el-input v-model="form.supplierName" placeholder="例如 宝钢特种钢材" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="联系人">
              <el-input v-model="form.contactName" placeholder="联系人姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话">
              <el-input v-model="form.phone" placeholder="手机/座机" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="结算账期">
          <el-input-number v-model="form.paymentTermsDays" :min="0" :max="365" />
          <span style="margin-left: 8px; color: #64748b; font-size: 13px">天</span>
        </el-form-item>
        <el-form-item label="详细地址">
          <el-input v-model="form.address" placeholder="省市区及详细地址" />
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
