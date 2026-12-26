<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { procurementApi } from '@/api/procurement'
import { inventoryApi } from '@/api/inventory'
import type { InvItem } from '@/types/inventory'
import type {
  PurReceipt,
  PurReceiptDetailVO,
  PurReceiptItem,
  PurSupplier,
  SupplierReconciliationVO
} from '@/types/procurement'
import PageHeader from '@/components/PageHeader.vue'

const activeTab = ref<'receipts' | 'reconciliation'>('receipts')

const supplierOptions = ref<PurSupplier[]>([])
const itemOptions = ref<InvItem[]>([])

const supplierMap = computed(() => {
  const map = new Map<number, PurSupplier>()
  supplierOptions.value.forEach((s) => map.set(s.id, s))
  return map
})

const itemMap = computed(() => {
  const map = new Map<number, InvItem>()
  itemOptions.value.forEach((i) => map.set(i.id, i))
  return map
})

// 入库单列表
const loading = ref(false)
const tableData = ref<PurReceipt[]>([])
const total = ref(0)
const query = reactive<{
  supplierId: number | undefined
  keyword: string
  pageNum: number
  pageSize: number
}>({
  supplierId: undefined,
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<PurReceiptDetailVO | null>(null)

// 对账汇总
const reconLoading = ref(false)
const reconSupplierId = ref<number | undefined>(undefined)
const reconList = ref<SupplierReconciliationVO[]>([])

async function fetchReceipts() {
  loading.value = true
  try {
    const res = await procurementApi.getReceipts({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      supplierId: query.supplierId,
      keyword: query.keyword.trim() || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function fetchReconciliation() {
  reconLoading.value = true
  try {
    reconList.value = await procurementApi.getReconciliation(reconSupplierId.value)
  } finally {
    reconLoading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchReceipts()
}

function handleReset() {
  query.supplierId = undefined
  query.keyword = ''
  query.pageNum = 1
  fetchReceipts()
}

async function openDetail(row: PurReceipt) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    currentDetail.value = await procurementApi.getReceiptDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

onMounted(async () => {
  const [sups, items] = await Promise.all([
    procurementApi.getSupplierOptions(),
    inventoryApi.getItemOptions()
  ])
  supplierOptions.value = sups
  itemOptions.value = items
  await Promise.all([fetchReceipts(), fetchReconciliation()])
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="采购入库与供应商对账"
      subtitle="查看采购分批收货入库台账，以及按供应商汇总的下单总额、已入库金额与待到货金额"
    />

    <div class="nexus-card">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="采购入库单" name="receipts">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
              <el-form-item>
                <el-select
                  v-model="query.supplierId"
                  placeholder="选择供应商"
                  clearable
                  filterable
                  style="width: 190px"
                  @change="handleSearch"
                >
                  <el-option
                    v-for="s in supplierOptions"
                    :key="s.id"
                    :label="s.supplierName"
                    :value="s.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-input
                  v-model="query.keyword"
                  placeholder="搜索入库单号 / 备注"
                  clearable
                  style="width: 210px"
                  @keyup.enter="handleSearch"
                />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
                <el-button :icon="Refresh" @click="handleReset">重置</el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-table v-loading="loading" :data="tableData" border stripe>
            <el-table-column prop="receiptNo" label="入库单号" min-width="170">
              <template #default="{ row }">
                <span class="mono-text">{{ (row as PurReceipt).receiptNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="关联采购单 ID" width="130">
              <template #default="{ row }">
                <span class="mono-text">#{{ (row as PurReceipt).poId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="供应商" min-width="170">
              <template #default="{ row }">
                {{ supplierMap.get((row as PurReceipt).supplierId)?.supplierName || `#${(row as PurReceipt).supplierId}` }}
              </template>
            </el-table-column>
            <el-table-column label="本次入库金额" width="135" align="right">
              <template #default="{ row }">
                <span class="mono-text bold">¥{{ Number((row as PurReceipt).totalAmount ?? 0).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
            <el-table-column prop="receivedAt" label="收货时间" width="170">
              <template #default="{ row }">
                {{ (row as PurReceipt).receivedAt || (row as PurReceipt).createdAt }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="90" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openDetail(row as PurReceipt)">
                  详情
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
              @current-change="fetchReceipts"
              @size-change="fetchReceipts"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="供应商对账汇总" name="reconciliation">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="fetchReconciliation">
              <el-form-item>
                <el-select
                  v-model="reconSupplierId"
                  placeholder="全部供应商"
                  clearable
                  filterable
                  style="width: 210px"
                  @change="fetchReconciliation"
                >
                  <el-option
                    v-for="s in supplierOptions"
                    :key="s.id"
                    :label="s.supplierName"
                    :value="s.id"
                  />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :icon="Search" @click="fetchReconciliation">刷新对账</el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-table v-loading="reconLoading" :data="reconList" border stripe>
            <el-table-column prop="supplierCode" label="供应商编码" min-width="135">
              <template #default="{ row }">
                <span class="mono-text">{{ (row as SupplierReconciliationVO).supplierCode }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="supplierName" label="供应商名称" min-width="180" />
            <el-table-column prop="orderCount" label="订单数" width="90" align="center" />
            <el-table-column label="采购总额" width="135" align="right">
              <template #default="{ row }">
                <span class="mono-text">¥{{ Number((row as SupplierReconciliationVO).totalOrderAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="receiptCount" label="入库单数" width="95" align="center" />
            <el-table-column label="已入库金额" width="135" align="right">
              <template #default="{ row }">
                <span class="mono-text bold green">
                  ¥{{ Number((row as SupplierReconciliationVO).totalReceivedAmount).toFixed(2) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="待收货金额" width="135" align="right">
              <template #default="{ row }">
                <span class="mono-text warn">
                  ¥{{ Number((row as SupplierReconciliationVO).pendingReceiveAmount).toFixed(2) }}
                </span>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-drawer v-model="detailVisible" title="采购入库单详情" size="620px">
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="入库单号">
              <span class="mono-text">{{ currentDetail.receipt.receiptNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="供应商">
              {{ supplierMap.get(currentDetail.receipt.supplierId)?.supplierName || `#${currentDetail.receipt.supplierId}` }}
            </el-descriptions-item>
            <el-descriptions-item label="入库总额">
              <span class="mono-text bold">¥{{ Number(currentDetail.receipt.totalAmount).toFixed(2) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="收货时间">
              {{ currentDetail.receipt.receivedAt || currentDetail.receipt.createdAt }}
            </el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              {{ currentDetail.receipt.remark || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="currentDetail.items" border size="small">
            <el-table-column label="物料" min-width="190">
              <template #default="{ row }">
                {{ itemMap.get((row as PurReceiptItem).itemId)?.itemName || `#${(row as PurReceiptItem).itemId}` }}
              </template>
            </el-table-column>
            <el-table-column label="入库数量" width="95" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as PurReceiptItem).receiveQty) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="单价" width="100" align="right">
              <template #default="{ row }">
                <span class="mono-text">¥{{ Number((row as PurReceiptItem).unitPrice).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="110" align="right">
              <template #default="{ row }">
                <span class="mono-text bold">¥{{ Number((row as PurReceiptItem).amount).toFixed(2) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.bold {
  font-weight: 600;
}

.green {
  color: #16a34a;
}

.warn {
  color: #d97706;
}
</style>
