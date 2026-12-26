<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { inventoryApi } from '@/api/inventory'
import type { CommonStatus } from '@/types/auth'
import type { InvItem, InvItemPayload, ItemType } from '@/types/inventory'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<InvItem[]>([])
const total = ref(0)

const itemTypeOptions: { value: ItemType; label: string; tagType: 'info' | 'warning' | 'success' }[] = [
  { value: 'RAW_MATERIAL', label: '原材料', tagType: 'info' },
  { value: 'SEMI_FINISHED', label: '半成品', tagType: 'warning' },
  { value: 'FINISHED', label: '成品', tagType: 'success' }
]

function getItemTypeMeta(type: ItemType) {
  return itemTypeOptions.find((o) => o.value === type) || { label: type, tagType: 'info' as const }
}

const query = reactive<{
  itemType: ItemType | ''
  keyword: string
  status: CommonStatus | ''
  pageNum: number
  pageSize: number
}>({
  itemType: '',
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增物料')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<InvItemPayload>({
  id: undefined,
  itemCode: '',
  itemName: '',
  itemType: 'RAW_MATERIAL',
  category: '',
  unit: 'PCS',
  spec: '',
  standardCost: 0,
  salePrice: 0,
  safetyStock: 0,
  defaultSupplierId: null,
  status: 'ACTIVE'
})

const rules: FormRules = {
  itemCode: [{ required: true, message: '请输入物料编码 (SKU)', trigger: 'blur' }],
  itemName: [{ required: true, message: '请输入物料名称', trigger: 'blur' }],
  itemType: [{ required: true, message: '请选择物料类型', trigger: 'change' }],
  unit: [{ required: true, message: '请输入计量单位', trigger: 'blur' }]
}

async function fetchItems() {
  loading.value = true
  try {
    const res = await inventoryApi.getItems({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      itemType: query.itemType || undefined,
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
  fetchItems()
}

function handleReset() {
  query.itemType = ''
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchItems()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增物料 / SKU'
  Object.assign(form, {
    id: undefined,
    itemCode: '',
    itemName: '',
    itemType: 'RAW_MATERIAL' as ItemType,
    category: '',
    unit: 'PCS',
    spec: '',
    standardCost: 0,
    salePrice: 0,
    safetyStock: 0,
    defaultSupplierId: null,
    status: 'ACTIVE' as CommonStatus
  })
  dialogVisible.value = true
}

function openEdit(row: InvItem) {
  isEdit.value = true
  dialogTitle.value = `编辑物料 - ${row.itemName}`
  Object.assign(form, {
    id: row.id,
    itemCode: row.itemCode,
    itemName: row.itemName,
    itemType: row.itemType,
    category: row.category || '',
    unit: row.unit,
    spec: row.spec || '',
    standardCost: Number(row.standardCost ?? 0),
    salePrice: Number(row.salePrice ?? 0),
    safetyStock: Number(row.safetyStock ?? 0),
    defaultSupplierId: row.defaultSupplierId ?? null,
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: InvItemPayload = {
      itemCode: form.itemCode.trim(),
      itemName: form.itemName.trim(),
      itemType: form.itemType,
      category: form.category?.trim() || undefined,
      unit: form.unit.trim(),
      spec: form.spec?.trim() || undefined,
      standardCost: form.standardCost,
      salePrice: form.salePrice,
      safetyStock: form.safetyStock,
      defaultSupplierId: form.defaultSupplierId ?? null,
      status: form.status
    }
    if (isEdit.value && form.id) {
      await inventoryApi.updateItem(form.id, payload)
      ElMessage.success('物料档案已更新')
    } else {
      await inventoryApi.createItem(payload)
      ElMessage.success('物料创建成功（已初始化 0 库存）')
    }
    dialogVisible.value = false
    fetchItems()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: InvItem) {
  try {
    await ElMessageBox.confirm(
      `确认删除物料「${row.itemName} (${row.itemCode})」吗？（实物库存大于 0 时将无法删除）`,
      '删除确认',
      { type: 'warning' }
    )
    await inventoryApi.deleteItem(row.id)
    ElMessage.success('物料已删除')
    fetchItems()
  } catch {
    // cancelled
  }
}

onMounted(fetchItems)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="物料档案 (SKU)"
      subtitle="维护原材料、半成品、成品主数据，包含标准成本、参考售价与安全库存下限"
    >
      <template #actions>
        <el-button
          v-perm="'inventory:item:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增物料
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.itemType"
              placeholder="物料类型"
              clearable
              style="width: 140px"
              @change="handleSearch"
            >
              <el-option
                v-for="t in itemTypeOptions"
                :key="t.value"
                :label="t.label"
                :value="t.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索 SKU 编码 / 名称 / 规格"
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
        <el-table-column prop="itemCode" label="SKU 编码" min-width="135">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as InvItem).itemCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="itemName" label="物料名称" min-width="160" show-overflow-tooltip />
        <el-table-column label="类型" width="95" align="center">
          <template #default="{ row }">
            <el-tag :type="getItemTypeMeta((row as InvItem).itemType).tagType" size="small" effect="plain">
              {{ getItemTypeMeta((row as InvItem).itemType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="105" />
        <el-table-column prop="spec" label="规格型号" min-width="125" show-overflow-tooltip />
        <el-table-column prop="unit" label="单位" width="75" align="center" />
        <el-table-column label="标准成本" width="110" align="right">
          <template #default="{ row }">
            <span class="mono-text">¥{{ Number((row as InvItem).standardCost ?? 0).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="参考售价" width="110" align="right">
          <template #default="{ row }">
            <span class="mono-text">¥{{ Number((row as InvItem).salePrice ?? 0).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="安全库存" width="100" align="right">
          <template #default="{ row }">
            <span class="mono-text">{{ Number((row as InvItem).safetyStock ?? 0) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as InvItem).status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="140" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'inventory:item:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as InvItem)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'inventory:item:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as InvItem)"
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
          @current-change="fetchItems"
          @size-change="fetchItems"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="580px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="95px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="SKU 编码" prop="itemCode">
              <el-input v-model="form.itemCode" :disabled="isEdit" placeholder="例如 FG-MOTOR-01" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物料类型" prop="itemType">
              <el-select v-model="form.itemType" style="width: 100%">
                <el-option
                  v-for="t in itemTypeOptions"
                  :key="t.value"
                  :label="t.label"
                  :value="t.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="物料名称" prop="itemName">
          <el-input v-model="form.itemName" placeholder="例如 伺服电机标准型" />
        </el-form-item>
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="分类">
              <el-input v-model="form.category" placeholder="例如 电机 / 钢材" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计量单位" prop="unit">
              <el-input v-model="form.unit" placeholder="例如 PCS / KG / SET" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="规格型号">
          <el-input v-model="form.spec" placeholder="例如 220V 750W" />
        </el-form-item>
        <el-row :gutter="14">
          <el-col :span="8">
            <el-form-item label="标准成本">
              <el-input-number v-model="form.standardCost" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="参考售价">
              <el-input-number v-model="form.salePrice" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="安全库存">
              <el-input-number v-model="form.safetyStock" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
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
