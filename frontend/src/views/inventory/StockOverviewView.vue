<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Download, Refresh, Search, Upload, Warning } from '@element-plus/icons-vue'
import { inventoryApi } from '@/api/inventory'
import type { InvItem, ItemType, StockAdjustPayload, StockBalanceVO } from '@/types/inventory'
import PageHeader from '@/components/PageHeader.vue'

const router = useRouter()

const loading = ref(false)
const tableData = ref<StockBalanceVO[]>([])
const total = ref(0)
const alertList = ref<StockBalanceVO[]>([])
const itemOptions = ref<InvItem[]>([])

const itemTypeOptions: { value: ItemType; label: string }[] = [
  { value: 'RAW_MATERIAL', label: '原材料' },
  { value: 'SEMI_FINISHED', label: '半成品' },
  { value: 'FINISHED', label: '成品' }
]

const query = reactive<{
  itemType: ItemType | ''
  keyword: string
  onlyBelowSafety: boolean
  pageNum: number
  pageSize: number
}>({
  itemType: '',
  keyword: '',
  onlyBelowSafety: false,
  pageNum: 1,
  pageSize: 20
})

const adjustVisible = ref(false)
const adjustMode = ref<'inbound' | 'outbound'>('inbound')
const submitting = ref(false)
const formRef = ref<FormInstance>()

const adjustForm = reactive<StockAdjustPayload>({
  itemId: undefined,
  qty: 1,
  unitCost: undefined,
  remark: ''
})

const adjustRules: FormRules = {
  itemId: [{ required: true, message: '请选择物料', trigger: 'change' }],
  qty: [{ required: true, message: '请输入数量', trigger: 'blur' }]
}

async function fetchStocks() {
  loading.value = true
  try {
    const res = await inventoryApi.getStockBalances({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      itemType: query.itemType || undefined,
      keyword: query.keyword.trim() || undefined,
      onlyBelowSafety: query.onlyBelowSafety || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function fetchAlerts() {
  try {
    alertList.value = await inventoryApi.getStockAlerts()
  } catch {
    alertList.value = []
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchStocks()
}

function handleReset() {
  query.itemType = ''
  query.keyword = ''
  query.onlyBelowSafety = false
  query.pageNum = 1
  fetchStocks()
}

function showOnlyAlerts() {
  query.onlyBelowSafety = true
  handleSearch()
}

function openAdjust(mode: 'inbound' | 'outbound', row?: StockBalanceVO) {
  adjustMode.value = mode
  Object.assign(adjustForm, {
    itemId: row?.itemId,
    qty: 1,
    unitCost: row ? Number(row.standardCost) : undefined,
    remark: ''
  })
  adjustVisible.value = true
}

function handleItemSelect(itemId: number) {
  const matched = itemOptions.value.find((i) => i.id === itemId)
  if (matched) {
    adjustForm.unitCost = Number(matched.standardCost)
  }
}

async function handleAdjustSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: StockAdjustPayload = {
      itemId: adjustForm.itemId,
      qty: adjustForm.qty,
      unitCost: adjustForm.unitCost,
      remark: adjustForm.remark?.trim() || undefined
    }
    if (adjustMode.value === 'inbound') {
      await inventoryApi.manualInbound(payload)
      ElMessage.success('手工入库成功')
    } else {
      await inventoryApi.manualOutbound(payload)
      ElMessage.success('手工出库成功')
    }
    adjustVisible.value = false
    await Promise.all([fetchStocks(), fetchAlerts()])
  } finally {
    submitting.value = false
  }
}

function goTxns(row: StockBalanceVO) {
  router.push({ path: '/inventory/txns', query: { itemId: String(row.itemId) } })
}

onMounted(async () => {
  const [opts] = await Promise.all([
    inventoryApi.getItemOptions(),
    fetchStocks(),
    fetchAlerts()
  ])
  itemOptions.value = opts
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="库存总览与预警"
      subtitle="严格遵循 total_qty = available_qty + locked_qty 恒等式，支持安全库存预警监控与手工出入库"
    >
      <template #actions>
        <el-button
          v-perm="'inventory:stock:adjust'"
          type="primary"
          :icon="Download"
          @click="openAdjust('inbound')"
        >
          手工入库
        </el-button>
        <el-button
          v-perm="'inventory:stock:adjust'"
          type="warning"
          plain
          :icon="Upload"
          @click="openAdjust('outbound')"
        >
          手工出库
        </el-button>
      </template>
    </PageHeader>

    <el-alert
      v-if="alertList.length > 0"
      type="warning"
      show-icon
      :closable="false"
    >
      <template #title>
        <div class="alert-row">
          <span>
            当前共有 <strong>{{ alertList.length }}</strong> 项物料可用库存低于安全库存下限，请及时安排采购或生产补货。
          </span>
          <el-button link type="warning" size="small" @click="showOnlyAlerts">
            仅看预警物料
          </el-button>
        </div>
      </template>
    </el-alert>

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
              placeholder="搜索 SKU 编码 / 名称"
              clearable
              style="width: 220px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-checkbox v-model="query.onlyBelowSafety" @change="handleSearch">
              仅看低于安全库存
            </el-checkbox>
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
            <span class="mono-text">{{ (row as StockBalanceVO).itemCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="itemName" label="物料名称" min-width="160" show-overflow-tooltip />
        <el-table-column prop="unit" label="单位" width="75" align="center" />
        <el-table-column label="实物总量" width="110" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">{{ Number((row as StockBalanceVO).totalQty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="已锁定" width="105" align="right">
          <template #default="{ row }">
            <span class="mono-text locked">{{ Number((row as StockBalanceVO).lockedQty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="可用库存" width="110" align="right">
          <template #default="{ row }">
            <span
              class="mono-text bold"
              :class="{ danger: (row as StockBalanceVO).belowSafety }"
            >
              {{ Number((row as StockBalanceVO).availableQty) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="安全库存" width="100" align="right">
          <template #default="{ row }">
            <span class="mono-text">{{ Number((row as StockBalanceVO).safetyStock) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="预警状态" width="105" align="center">
          <template #default="{ row }">
            <el-tag v-if="(row as StockBalanceVO).belowSafety" type="danger" size="small" effect="light">
              <el-icon style="vertical-align: -1px"><Warning /></el-icon> 库存不足
            </el-tag>
            <el-tag v-else type="success" size="small" effect="light">正常</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'inventory:stock:adjust'"
              link
              type="primary"
              size="small"
              @click="openAdjust('inbound', row as StockBalanceVO)"
            >
              入库
            </el-button>
            <el-button
              v-perm="'inventory:stock:adjust'"
              link
              type="warning"
              size="small"
              @click="openAdjust('outbound', row as StockBalanceVO)"
            >
              出库
            </el-button>
            <el-button
              link
              type="info"
              size="small"
              @click="goTxns(row as StockBalanceVO)"
            >
              流水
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
          @current-change="fetchStocks"
          @size-change="fetchStocks"
        />
      </div>
    </div>

    <el-dialog
      v-model="adjustVisible"
      :title="adjustMode === 'inbound' ? '手工入库（期初建账 / 补录）' : '手工出库'"
      width="480px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="adjustForm" :rules="adjustRules" label-width="90px">
        <el-form-item label="选择物料" prop="itemId">
          <el-select
            v-model="adjustForm.itemId"
            placeholder="请选择物料"
            filterable
            style="width: 100%"
            @change="handleItemSelect"
          >
            <el-option
              v-for="item in itemOptions"
              :key="item.id"
              :label="`${item.itemName} (${item.itemCode})`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="变动数量" prop="qty">
          <el-input-number v-model="adjustForm.qty" :min="0.0001" :precision="4" style="width: 100%" />
        </el-form-item>
        <el-form-item label="单位成本">
          <el-input-number
            v-model="adjustForm.unitCost"
            :min="0"
            :precision="4"
            placeholder="默认采用物料标准成本"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="adjustForm.remark" type="textarea" :rows="2" placeholder="例如 期初入库" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button
          :type="adjustMode === 'inbound' ? 'primary' : 'warning'"
          :loading="submitting"
          @click="handleAdjustSubmit"
        >
          确认{{ adjustMode === 'inbound' ? '入库' : '出库' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.alert-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.bold {
  font-weight: 600;
}

.locked {
  color: #d97706;
}

.danger {
  color: #dc2626;
}
</style>
