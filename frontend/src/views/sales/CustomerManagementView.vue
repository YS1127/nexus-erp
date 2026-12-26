<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { salesApi } from '@/api/sales'
import type { CommonStatus } from '@/types/auth'
import type { SalCustomer, SalCustomerPayload } from '@/types/sales'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<SalCustomer[]>([])
const total = ref(0)

const regionOptions = ['华东', '华南', '华北', '华中', '西南', '西北', '东北', '海外']

const query = reactive<{
  region: string
  keyword: string
  status: CommonStatus | ''
  pageNum: number
  pageSize: number
}>({
  region: '',
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增客户')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SalCustomerPayload>({
  id: undefined,
  customerCode: '',
  customerName: '',
  region: '华东',
  contactName: '',
  phone: '',
  address: '',
  creditDays: 30,
  status: 'ACTIVE'
})

const rules: FormRules = {
  customerCode: [{ required: true, message: '请输入客户编码', trigger: 'blur' }],
  customerName: [{ required: true, message: '请输入客户名称', trigger: 'blur' }]
}

async function fetchCustomers() {
  loading.value = true
  try {
    const res = await salesApi.getCustomers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      region: query.region || undefined,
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
  fetchCustomers()
}

function handleReset() {
  query.region = ''
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchCustomers()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增客户档案'
  Object.assign(form, {
    id: undefined,
    customerCode: '',
    customerName: '',
    region: '华东',
    contactName: '',
    phone: '',
    address: '',
    creditDays: 30,
    status: 'ACTIVE' as CommonStatus
  })
  dialogVisible.value = true
}

function openEdit(row: SalCustomer) {
  isEdit.value = true
  dialogTitle.value = `编辑客户 - ${row.customerName}`
  Object.assign(form, {
    id: row.id,
    customerCode: row.customerCode,
    customerName: row.customerName,
    region: row.region || '',
    contactName: row.contactName || '',
    phone: row.phone || '',
    address: row.address || '',
    creditDays: row.creditDays ?? 30,
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: SalCustomerPayload = {
      customerCode: form.customerCode.trim(),
      customerName: form.customerName.trim(),
      region: form.region?.trim() || undefined,
      contactName: form.contactName?.trim() || undefined,
      phone: form.phone?.trim() || undefined,
      address: form.address?.trim() || undefined,
      creditDays: form.creditDays,
      status: form.status
    }
    if (isEdit.value && form.id) {
      await salesApi.updateCustomer(form.id, payload)
      ElMessage.success('客户档案已更新')
    } else {
      await salesApi.createCustomer(payload)
      ElMessage.success('客户创建成功')
    }
    dialogVisible.value = false
    fetchCustomers()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: SalCustomer) {
  try {
    await ElMessageBox.confirm(
      `确认删除客户「${row.customerName} (${row.customerCode})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await salesApi.deleteCustomer(row.id)
    ElMessage.success('客户已删除')
    fetchCustomers()
  } catch {
    // cancelled
  }
}

onMounted(fetchCustomers)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="客户档案"
      subtitle="维护企业客户资料、所属区域与信用账期（区域字段将用于经营分析地区销售分布统计）"
    >
      <template #actions>
        <el-button
          v-perm="'sales:customer:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增客户
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.region"
              placeholder="所属地区"
              clearable
              filterable
              allow-create
              style="width: 135px"
              @change="handleSearch"
            >
              <el-option v-for="r in regionOptions" :key="r" :label="r" :value="r" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索客户编码 / 名称 / 联系人"
              clearable
              style="width: 230px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="状态" clearable style="width: 115px">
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
        <el-table-column prop="customerCode" label="客户编码" min-width="135">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SalCustomer).customerCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="customerName" label="客户名称" min-width="180" show-overflow-tooltip />
        <el-table-column prop="region" label="地区" width="90" align="center">
          <template #default="{ row }">
            <el-tag v-if="(row as SalCustomer).region" size="small" effect="plain">
              {{ (row as SalCustomer).region }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="contactName" label="联系人" width="105" />
        <el-table-column prop="phone" label="联系电话" width="130" />
        <el-table-column label="信用账期" width="95" align="center">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SalCustomer).creditDays ?? 0 }} 天</span>
          </template>
        </el-table-column>
        <el-table-column prop="address" label="地址" min-width="170" show-overflow-tooltip />
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as SalCustomer).status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'sales:customer:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as SalCustomer)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'sales:customer:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as SalCustomer)"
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
          @current-change="fetchCustomers"
          @size-change="fetchCustomers"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="客户编码" prop="customerCode">
          <el-input v-model="form.customerCode" :disabled="isEdit" placeholder="例如 CUST-EAST-01" />
        </el-form-item>
        <el-form-item label="客户名称" prop="customerName">
          <el-input v-model="form.customerName" placeholder="例如 华东智能装备集团" />
        </el-form-item>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="所属地区">
              <el-select v-model="form.region" filterable allow-create style="width: 100%">
                <el-option v-for="r in regionOptions" :key="r" :label="r" :value="r" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="信用账期">
              <el-input-number v-model="form.creditDays" :min="0" :max="365" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="联系人">
              <el-input v-model="form.contactName" placeholder="联系人" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话">
              <el-input v-model="form.phone" placeholder="联系电话" />
            </el-form-item>
          </el-col>
        </el-row>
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
