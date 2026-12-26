<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Refresh, Search } from '@element-plus/icons-vue'
import { inventoryApi } from '@/api/inventory'
import type { InvItem, InvStockTxn, StockTxnType } from '@/types/inventory'
import PageHeader from '@/components/PageHeader.vue'

const route = useRoute()

const loading = ref(false)
const tableData = ref<InvStockTxn[]>([])
const total = ref(0)
const itemOptions = ref<InvItem[]>([])

const itemMap = computed(() => {
  const map = new Map<number, InvItem>()
  itemOptions.value.forEach((i) => map.set(i.id, i))
  return map
})

const txnTypeOptions: { value: StockTxnType; label: string; tagType: 'success' | 'danger' | 'warning' | 'info' | 'primary' }[] = [
  { value: 'PURCHASE_IN', label: '采购入库', tagType: 'success' },
  { value: 'PROD_PICK', label: '生产领料', tagType: 'warning' },
  { value: 'PROD_IN', label: '生产入库', tagType: 'success' },
  { value: 'SALES_OUT', label: '销售出库', tagType: 'danger' },
  { value: 'SALES_RETURN_IN', label: '销售退货入库', tagType: 'primary' },
  { value: 'STOCKTAKE_GAIN', label: '盘盈入库', tagType: 'success' },
  { value: 'STOCKTAKE_LOSS', label: '盘亏出库', tagType: 'danger' },
  { value: 'MANUAL_IN', label: '手工入库', tagType: 'primary' },
  { value: 'MANUAL_OUT', label: '手工出库', tagType: 'warning' }
]

function getTxnMeta(type: StockTxnType) {
  return txnTypeOptions.find((t) => t.value === type) || { label: type, tagType: 'info' as const }
}

const query = reactive<{
  itemId: number | undefined
  txnType: StockTxnType | ''
  refNo: string
  pageNum: number
  pageSize: number
}>({
  itemId: route.query.itemId ? Number(route.query.itemId) : undefined,
  txnType: '',
  refNo: '',
  pageNum: 1,
  pageSize: 20
})

async function fetchTxns() {
  loading.value = true
  try {
    const res = await inventoryApi.getStockTxns({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      itemId: query.itemId,
      txnType: query.txnType || undefined,
      refNo: query.refNo.trim() || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchTxns()
}

function handleReset() {
  query.itemId = undefined
  query.txnType = ''
  query.refNo = ''
  query.pageNum = 1
  fetchTxns()
}

onMounted(async () => {
  const [opts] = await Promise.all([inventoryApi.getItemOptions(), fetchTxns()])
  itemOptions.value = opts
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="出入库流水账"
      subtitle="不可变库存变动台账，完整记录每次出入库数量变动、变动前后余额与成本快照"
    />

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.itemId"
              placeholder="选择物料"
              clearable
              filterable
              style="width: 220px"
              @change="handleSearch"
            >
              <el-option
                v-for="item in itemOptions"
                :key="item.id"
                :label="`${item.itemName} (${item.itemCode})`"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-select
              v-model="query.txnType"
              placeholder="流水类型"
              clearable
              style="width: 150px"
              @change="handleSearch"
            >
              <el-option
                v-for="t in txnTypeOptions"
                :key="t.value"
                :label="t.label"
                :value="t.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.refNo"
              placeholder="关联单据号"
              clearable
              style="width: 180px"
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
        <el-table-column prop="txnNo" label="流水号" min-width="165">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as InvStockTxn).txnNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="物料" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <template v-if="itemMap.get((row as InvStockTxn).itemId)">
              {{ itemMap.get((row as InvStockTxn).itemId)!.itemName }}
              <span class="mono-text muted">({{ itemMap.get((row as InvStockTxn).itemId)!.itemCode }})</span>
            </template>
            <span v-else class="mono-text">#{{ (row as InvStockTxn).itemId }}</span>
          </template>
        </el-table-column>
        <el-table-column label="变动类型" width="125" align="center">
          <template #default="{ row }">
            <el-tag :type="getTxnMeta((row as InvStockTxn).txnType).tagType" size="small" effect="light">
              {{ getTxnMeta((row as InvStockTxn).txnType).label }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="变动数量" width="110" align="right">
          <template #default="{ row }">
            <span
              class="mono-text bold"
              :class="Number((row as InvStockTxn).qtyDelta) >= 0 ? 'plus' : 'minus'"
            >
              {{ Number((row as InvStockTxn).qtyDelta) > 0 ? '+' : '' }}{{ Number((row as InvStockTxn).qtyDelta) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="变动前 → 后" width="145" align="center">
          <template #default="{ row }">
            <span class="mono-text">
              {{ Number((row as InvStockTxn).beforeQty) }} → {{ Number((row as InvStockTxn).afterQty) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="成本快照" width="105" align="right">
          <template #default="{ row }">
            <span class="mono-text">¥{{ Number((row as InvStockTxn).unitCostSnapshot ?? 0).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="refNo" label="关联单据号" min-width="140">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as InvStockTxn).refNo || '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="发生时间" width="168" />
      </el-table>

      <div class="nexus-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="fetchTxns"
          @size-change="fetchTxns"
        />
      </div>
    </div>
  </div>
</template>

<style scoped>
.muted {
  color: #64748b;
}

.bold {
  font-weight: 600;
}

.plus {
  color: #16a34a;
}

.minus {
  color: #dc2626;
}
</style>
