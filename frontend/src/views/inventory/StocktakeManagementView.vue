<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { inventoryApi } from '@/api/inventory'
import type {
  InvItem,
  InvStocktake,
  InvStocktakeItem,
  StockBalanceVO,
  StocktakeDetailVO,
  StocktakeStatus
} from '@/types/inventory'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

interface DraftLine {
  itemId: number | undefined
  actualQty: number
}

const loading = ref(false)
const tableData = ref<InvStocktake[]>([])
const total = ref(0)

const itemOptions = ref<InvItem[]>([])
const stockMap = ref<Map<number, StockBalanceVO>>(new Map())

const itemMap = computed(() => {
  const map = new Map<number, InvItem>()
  itemOptions.value.forEach((i) => map.set(i.id, i))
  return map
})

const query = reactive<{
  status: StocktakeStatus | ''
  keyword: string
  pageNum: number
  pageSize: number
}>({
  status: '',
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

const createVisible = ref(false)
const submitting = ref(false)
const createRemark = ref('')
const draftLines = ref<DraftLine[]>([])

const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<StocktakeDetailVO | null>(null)

async function fetchStocktakes() {
  loading.value = true
  try {
    const res = await inventoryApi.getStocktakes({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      status: query.status || undefined,
      keyword: query.keyword.trim() || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function loadMeta() {
  const [items, stocks] = await Promise.all([
    inventoryApi.getItemOptions(),
    inventoryApi.getStockBalances({ pageNum: 1, pageSize: 200 })
  ])
  itemOptions.value = items
  const map = new Map<number, StockBalanceVO>()
  stocks.records.forEach((s) => map.set(s.itemId, s))
  stockMap.value = map
}

function handleSearch() {
  query.pageNum = 1
  fetchStocktakes()
}

function handleReset() {
  query.status = ''
  query.keyword = ''
  query.pageNum = 1
  fetchStocktakes()
}

async function openCreate() {
  await loadMeta()
  createRemark.value = ''
  draftLines.value = [{ itemId: undefined, actualQty: 0 }]
  createVisible.value = true
}

function addDraftLine() {
  draftLines.value.push({ itemId: undefined, actualQty: 0 })
}

function removeDraftLine(idx: number) {
  draftLines.value.splice(idx, 1)
}

function handleDraftItemChange(line: DraftLine) {
  if (!line.itemId) return
  const bal = stockMap.value.get(line.itemId)
  if (bal) {
    line.actualQty = Number(bal.totalQty)
  }
}

function getBookQty(itemId?: number): number {
  if (!itemId) return 0
  return Number(stockMap.value.get(itemId)?.totalQty ?? 0)
}

async function handleCreateSubmit() {
  const validLines = draftLines.value.filter((l): l is { itemId: number; actualQty: number } => Boolean(l.itemId))
  if (validLines.length === 0) {
    ElMessage.warning('请至少添加一条盘点物料明细')
    return
  }
  const uniqueIds = new Set(validLines.map((l) => l.itemId))
  if (uniqueIds.size !== validLines.length) {
    ElMessage.warning('同一盘点单中存在重复物料，请合并后提交')
    return
  }

  submitting.value = true
  try {
    await inventoryApi.createStocktake({
      remark: createRemark.value.trim() || undefined,
      items: validLines
    })
    ElMessage.success('盘点草稿创建成功')
    createVisible.value = false
    fetchStocktakes()
  } finally {
    submitting.value = false
  }
}

async function openDetail(row: InvStocktake) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    currentDetail.value = await inventoryApi.getStocktakeDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function handleSubmitApproval(row: InvStocktake) {
  try {
    await ElMessageBox.confirm(`确认提交盘点单「${row.stocktakeNo}」进入审批吗？`, '提交审批', {
      type: 'info'
    })
    await inventoryApi.submitStocktake(row.id)
    ElMessage.success('已提交审批')
    fetchStocktakes()
  } catch {
    // cancelled
  }
}

async function handleApprove(row: InvStocktake) {
  try {
    await ElMessageBox.confirm(
      `确认审批通过盘点单「${row.stocktakeNo}」？通过后将自动按盈亏差额生成盘盈/盘亏流水并调整库存。`,
      '审批通过确认',
      { type: 'warning' }
    )
    await inventoryApi.approveStocktake(row.id)
    ElMessage.success('盘点单已审批通过并完成调账')
    fetchStocktakes()
  } catch {
    // cancelled
  }
}

async function handleReject(row: InvStocktake) {
  try {
    const { value } = await ElMessageBox.prompt(
      `请输入驳回盘点单「${row.stocktakeNo}」的原因（可选）`,
      '驳回盘点单',
      { inputPlaceholder: '例如：实盘数量需复核' }
    )
    await inventoryApi.rejectStocktake(row.id, value?.trim() || undefined)
    ElMessage.success('盘点单已驳回')
    fetchStocktakes()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  await Promise.all([loadMeta(), fetchStocktakes()])
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="库存盘点单"
      subtitle="支持盘点草稿自动快照账面数量，经 DRAFT → PENDING_APPROVAL → APPROVED / REJECTED 审批后自动盈亏调账"
    >
      <template #actions>
        <el-button
          v-perm="'inventory:stocktake:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建盘点单
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.status"
              placeholder="单据状态"
              clearable
              style="width: 150px"
              @change="handleSearch"
            >
              <el-option label="草稿 (DRAFT)" value="DRAFT" />
              <el-option label="待审批 (PENDING)" value="PENDING_APPROVAL" />
              <el-option label="已审批 (APPROVED)" value="APPROVED" />
              <el-option label="已驳回 (REJECTED)" value="REJECTED" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索盘点单号 / 备注"
              clearable
              style="width: 220px"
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
        <el-table-column prop="stocktakeNo" label="盘点单号" min-width="170">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as InvStocktake).stocktakeNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="105" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as InvStocktake).status" />
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注说明" min-width="220" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row as InvStocktake)">
              详情
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED'].includes((row as InvStocktake).status)"
              v-perm="'inventory:stocktake:create'"
              link
              type="warning"
              size="small"
              @click="handleSubmitApproval(row as InvStocktake)"
            >
              提交审批
            </el-button>
            <el-button
              v-if="(row as InvStocktake).status === 'PENDING_APPROVAL'"
              v-perm="'inventory:stocktake:approve'"
              link
              type="success"
              size="small"
              @click="handleApprove(row as InvStocktake)"
            >
              审批通过
            </el-button>
            <el-button
              v-if="(row as InvStocktake).status === 'PENDING_APPROVAL'"
              v-perm="'inventory:stocktake:approve'"
              link
              type="danger"
              size="small"
              @click="handleReject(row as InvStocktake)"
            >
              驳回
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
          @current-change="fetchStocktakes"
          @size-change="fetchStocktakes"
        />
      </div>
    </div>

    <!-- 新建盘点草稿弹窗 -->
    <el-dialog v-model="createVisible" title="新建库存盘点单" width="760px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item label="盘点备注">
          <el-input v-model="createRemark" placeholder="例如：2026 年 12 月末例行盘点" />
        </el-form-item>
      </el-form>

      <div class="line-header">
        <span>盘点明细（系统创建时自动以服务端当前账面库存做最终快照）</span>
        <el-button type="primary" plain size="small" :icon="Plus" @click="addDraftLine">
          添加物料行
        </el-button>
      </div>

      <el-table :data="draftLines" border size="small">
        <el-table-column label="物料" min-width="250">
          <template #default="{ row }">
            <el-select
              v-model="(row as DraftLine).itemId"
              placeholder="选择物料"
              filterable
              style="width: 100%"
              @change="handleDraftItemChange(row as DraftLine)"
            >
              <el-option
                v-for="item in itemOptions"
                :key="item.id"
                :label="`${item.itemName} (${item.itemCode})`"
                :value="item.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="参考账面数" width="110" align="right">
          <template #default="{ row }">
            <span class="mono-text">{{ getBookQty((row as DraftLine).itemId) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="实盘数量" width="150">
          <template #default="{ row }">
            <el-input-number
              v-model="(row as DraftLine).actualQty"
              :min="0"
              :precision="4"
              size="small"
              style="width: 100%"
            />
          </template>
        </el-table-column>
        <el-table-column label="预计盈亏" width="110" align="right">
          <template #default="{ row }">
            <span
              class="mono-text bold"
              :class="
                (row as DraftLine).actualQty - getBookQty((row as DraftLine).itemId) > 0
                  ? 'plus'
                  : (row as DraftLine).actualQty - getBookQty((row as DraftLine).itemId) < 0
                    ? 'minus'
                    : ''
              "
            >
              {{ ((row as DraftLine).actualQty - getBookQty((row as DraftLine).itemId)).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="65" align="center">
          <template #default="{ $index }">
            <el-button
              link
              type="danger"
              :icon="Delete"
              :disabled="draftLines.length <= 1"
              @click="removeDraftLine($index)"
            />
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleCreateSubmit">
          保存盘点草稿
        </el-button>
      </template>
    </el-dialog>

    <!-- 盘点单详情抽屉 -->
    <el-drawer v-model="detailVisible" title="盘点单详情" size="640px">
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="盘点单号">
              <span class="mono-text">{{ currentDetail.stocktake.stocktakeNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="currentDetail.stocktake.status" />
            </el-descriptions-item>
            <el-descriptions-item label="创建时间">
              {{ currentDetail.stocktake.createdAt }}
            </el-descriptions-item>
            <el-descriptions-item label="备注">
              {{ currentDetail.stocktake.remark || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="currentDetail.items" border size="small">
            <el-table-column label="物料" min-width="180">
              <template #default="{ row }">
                <template v-if="itemMap.get((row as InvStocktakeItem).itemId)">
                  {{ itemMap.get((row as InvStocktakeItem).itemId)!.itemName }}
                  <span class="mono-text muted">
                    ({{ itemMap.get((row as InvStocktakeItem).itemId)!.itemCode }})
                  </span>
                </template>
                <span v-else class="mono-text">#{{ (row as InvStocktakeItem).itemId }}</span>
              </template>
            </el-table-column>
            <el-table-column label="账面数" width="95" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as InvStocktakeItem).bookQty) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="实盘数" width="95" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as InvStocktakeItem).actualQty) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="盈亏差额" width="105" align="right">
              <template #default="{ row }">
                <span
                  class="mono-text bold"
                  :class="
                    Number((row as InvStocktakeItem).diffQty) > 0
                      ? 'plus'
                      : Number((row as InvStocktakeItem).diffQty) < 0
                        ? 'minus'
                        : ''
                  "
                >
                  {{ Number((row as InvStocktakeItem).diffQty) > 0 ? '+' : '' }}{{ Number((row as InvStocktakeItem).diffQty) }}
                </span>
              </template>
            </el-table-column>
            <el-table-column label="成本快照" width="100" align="right">
              <template #default="{ row }">
                <span class="mono-text">¥{{ Number((row as InvStocktakeItem).unitCostSnapshot ?? 0).toFixed(2) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.line-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 13px;
  color: var(--nexus-text-secondary);
  margin-bottom: 10px;
}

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
