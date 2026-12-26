<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { procurementApi } from '@/api/procurement'
import { inventoryApi } from '@/api/inventory'
import type { InvItem } from '@/types/inventory'
import type {
  PurOrder,
  PurOrderDetailVO,
  PurOrderItem,
  PurOrderStatus,
  PurSupplier
} from '@/types/procurement'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

interface OrderDraftLine {
  itemId: number | undefined
  orderQty: number
  unitPrice: number
}

interface ReceiptDraftLine {
  poItemId: number
  itemId: number
  orderQty: number
  receivedQty: number
  remainingQty: number
  receiveQty: number
}

const loading = ref(false)
const tableData = ref<PurOrder[]>([])
const total = ref(0)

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

const statusOptions: { value: PurOrderStatus; label: string }[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已审批' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'PARTIAL_RECEIVED', label: '部分入库' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' }
]

const query = reactive<{
  supplierId: number | undefined
  status: PurOrderStatus | ''
  keyword: string
  pageNum: number
  pageSize: number
}>({
  supplierId: undefined,
  status: '',
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

// 新增/编辑采购单
const formVisible = ref(false)
const isEdit = ref(false)
const editOrderId = ref<number | undefined>(undefined)
const submitting = ref(false)
const orderForm = reactive({
  supplierId: undefined as number | undefined,
  expectedDate: '' as string | null,
  remark: ''
})
const draftLines = ref<OrderDraftLine[]>([])

const draftTotalAmount = computed(() =>
  draftLines.value.reduce((sum, l) => sum + (Number(l.orderQty) || 0) * (Number(l.unitPrice) || 0), 0)
)

// 详情抽屉
const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<PurOrderDetailVO | null>(null)

// 分批收货入库弹窗
const receiptVisible = ref(false)
const receiptSubmitting = ref(false)
const receiptTargetPo = ref<PurOrder | null>(null)
const receiptRemark = ref('')
const receiptLines = ref<ReceiptDraftLine[]>([])

async function fetchOrders() {
  loading.value = true
  try {
    const res = await procurementApi.getOrders({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      supplierId: query.supplierId,
      status: query.status || undefined,
      keyword: query.keyword.trim() || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchOrders()
}

function handleReset() {
  query.supplierId = undefined
  query.status = ''
  query.keyword = ''
  query.pageNum = 1
  fetchOrders()
}

function openCreate() {
  isEdit.value = false
  editOrderId.value = undefined
  orderForm.supplierId = supplierOptions.value[0]?.id
  orderForm.expectedDate = null
  orderForm.remark = ''
  draftLines.value = [{ itemId: undefined, orderQty: 1, unitPrice: 0 }]
  formVisible.value = true
}

async function openEdit(row: PurOrder) {
  const detail = await procurementApi.getOrderDetail(row.id)
  isEdit.value = true
  editOrderId.value = row.id
  orderForm.supplierId = detail.order.supplierId
  orderForm.expectedDate = detail.order.expectedDate || null
  orderForm.remark = detail.order.remark || ''
  draftLines.value = detail.items.map((it) => ({
    itemId: it.itemId,
    orderQty: Number(it.orderQty),
    unitPrice: Number(it.unitPrice)
  }))
  formVisible.value = true
}

function addDraftLine() {
  draftLines.value.push({ itemId: undefined, orderQty: 1, unitPrice: 0 })
}

function removeDraftLine(idx: number) {
  draftLines.value.splice(idx, 1)
}

function handleDraftItemChange(line: OrderDraftLine) {
  if (!line.itemId) return
  const item = itemMap.value.get(line.itemId)
  if (item && line.unitPrice === 0) {
    line.unitPrice = Number(item.standardCost ?? 0)
  }
}

async function handleSaveOrder() {
  if (!orderForm.supplierId) {
    ElMessage.warning('请选择供应商')
    return
  }
  const items = draftLines.value.filter(
    (l): l is { itemId: number; orderQty: number; unitPrice: number } =>
      Boolean(l.itemId) && Number(l.orderQty) > 0
  )
  if (items.length === 0) {
    ElMessage.warning('请至少添加一条有效采购明细')
    return
  }

  submitting.value = true
  try {
    const payload = {
      supplierId: orderForm.supplierId,
      expectedDate: orderForm.expectedDate || null,
      remark: orderForm.remark.trim() || undefined,
      items
    }
    if (isEdit.value && editOrderId.value) {
      await procurementApi.updateOrder(editOrderId.value, payload)
      ElMessage.success('采购订单已更新')
    } else {
      await procurementApi.createOrder(payload)
      ElMessage.success('采购订单草稿已创建')
    }
    formVisible.value = false
    fetchOrders()
  } finally {
    submitting.value = false
  }
}

async function openDetail(row: PurOrder) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    currentDetail.value = await procurementApi.getOrderDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function handleSubmitOrder(row: PurOrder) {
  await ElMessageBox.confirm(`确认提交采购单「${row.poNo}」审批吗？`, '提交审批', { type: 'info' })
  await procurementApi.submitOrder(row.id)
  ElMessage.success('已提交审批')
  fetchOrders()
}

async function handleApproveOrder(row: PurOrder) {
  await ElMessageBox.confirm(`确认审批通过采购单「${row.poNo}」吗？`, '审批通过', { type: 'success' })
  await procurementApi.approveOrder(row.id)
  ElMessage.success('采购单已审批通过')
  fetchOrders()
}

async function handleRejectOrder(row: PurOrder) {
  try {
    const { value } = await ElMessageBox.prompt(`请输入驳回采购单「${row.poNo}」的原因（可选）`, '驳回采购单')
    await procurementApi.rejectOrder(row.id, value?.trim() || undefined)
    ElMessage.success('采购单已驳回')
    fetchOrders()
  } catch {
    // cancelled
  }
}

async function handleCancelOrder(row: PurOrder) {
  try {
    await ElMessageBox.confirm(`确认取消采购单「${row.poNo}」吗？`, '取消确认', { type: 'warning' })
    await procurementApi.cancelOrder(row.id)
    ElMessage.success('采购单已取消')
    fetchOrders()
  } catch {
    // cancelled
  }
}

async function openReceiptDialog(row: PurOrder) {
  const detail = await procurementApi.getOrderDetail(row.id)
  receiptTargetPo.value = detail.order
  receiptRemark.value = ''
  receiptLines.value = detail.items
    .map((it) => {
      const remaining = Math.max(0, Number(it.orderQty) - Number(it.receivedQty))
      return {
        poItemId: it.id,
        itemId: it.itemId,
        orderQty: Number(it.orderQty),
        receivedQty: Number(it.receivedQty),
        remainingQty: remaining,
        receiveQty: remaining
      }
    })
    .filter((l) => l.remainingQty > 0)

  if (receiptLines.value.length === 0) {
    ElMessage.info('该采购单所有明细已全部收货')
    return
  }
  receiptVisible.value = true
}

async function handleSubmitReceipt() {
  if (!receiptTargetPo.value) return
  const items = receiptLines.value
    .filter((l) => Number(l.receiveQty) > 0)
    .map((l) => ({ poItemId: l.poItemId, receiveQty: Number(l.receiveQty) }))

  if (items.length === 0) {
    ElMessage.warning('请至少填写一条大于 0 的本次收货数量')
    return
  }

  receiptSubmitting.value = true
  try {
    await procurementApi.createReceipt({
      poId: receiptTargetPo.value.id,
      remark: receiptRemark.value.trim() || undefined,
      items
    })
    ElMessage.success('采购收货入库成功，库存与订单状态已更新')
    receiptVisible.value = false
    fetchOrders()
  } finally {
    receiptSubmitting.value = false
  }
}

onMounted(async () => {
  const [sups, items] = await Promise.all([
    procurementApi.getSupplierOptions(),
    inventoryApi.getItemOptions()
  ])
  supplierOptions.value = sups
  itemOptions.value = items
  await fetchOrders()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="采购订单"
      subtitle="支持手工下单与 MRP 自动生成采购草稿，完整流转审批、分批收货入库与状态跟踪"
    >
      <template #actions>
        <el-button
          v-perm="'procurement:po:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建采购单
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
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
            <el-select
              v-model="query.status"
              placeholder="订单状态"
              clearable
              style="width: 140px"
              @change="handleSearch"
            >
              <el-option
                v-for="st in statusOptions"
                :key="st.value"
                :label="st.label"
                :value="st.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索采购单号 / 备注"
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
        <el-table-column prop="poNo" label="采购单号" min-width="165">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as PurOrder).poNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="供应商" min-width="160" show-overflow-tooltip>
          <template #default="{ row }">
            {{ supplierMap.get((row as PurOrder).supplierId)?.supplierName || `#${(row as PurOrder).supplierId}` }}
          </template>
        </el-table-column>
        <el-table-column label="来源" width="85" align="center">
          <template #default="{ row }">
            <el-tag
              :type="(row as PurOrder).sourceType === 'MRP' ? 'warning' : 'info'"
              size="small"
              effect="plain"
            >
              {{ (row as PurOrder).sourceType === 'MRP' ? 'MRP' : '手工' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="订单总额" width="125" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">¥{{ Number((row as PurOrder).totalAmount ?? 0).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="expectedDate" label="预计到货日" width="115" align="center" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as PurOrder).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="168" />
        <el-table-column label="操作" width="280" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row as PurOrder)">
              详情
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED'].includes((row as PurOrder).status)"
              v-perm="'procurement:po:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as PurOrder)"
            >
              编辑
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED'].includes((row as PurOrder).status)"
              v-perm="'procurement:po:create'"
              link
              type="warning"
              size="small"
              @click="handleSubmitOrder(row as PurOrder)"
            >
              提交
            </el-button>
            <el-button
              v-if="(row as PurOrder).status === 'PENDING_APPROVAL'"
              v-perm="'procurement:po:approve'"
              link
              type="success"
              size="small"
              @click="handleApproveOrder(row as PurOrder)"
            >
              通过
            </el-button>
            <el-button
              v-if="(row as PurOrder).status === 'PENDING_APPROVAL'"
              v-perm="'procurement:po:approve'"
              link
              type="danger"
              size="small"
              @click="handleRejectOrder(row as PurOrder)"
            >
              驳回
            </el-button>
            <el-button
              v-if="['APPROVED', 'PARTIAL_RECEIVED'].includes((row as PurOrder).status)"
              v-perm="'procurement:receipt:create'"
              link
              type="success"
              size="small"
              @click="openReceiptDialog(row as PurOrder)"
            >
              收货入库
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED', 'APPROVED'].includes((row as PurOrder).status)"
              v-perm="'procurement:po:update'"
              link
              type="info"
              size="small"
              @click="handleCancelOrder(row as PurOrder)"
            >
              取消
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
          @current-change="fetchOrders"
          @size-change="fetchOrders"
        />
      </div>
    </div>

    <!-- 新建/编辑采购单弹窗 -->
    <el-dialog
      v-model="formVisible"
      :title="isEdit ? '编辑采购订单' : '新建采购订单'"
      width="780px"
      destroy-on-close
    >
      <el-form label-width="95px">
        <el-row :gutter="14">
          <el-col :span="12">
            <el-form-item label="供应商" required>
              <el-select v-model="orderForm.supplierId" placeholder="请选择供应商" filterable style="width: 100%">
                <el-option
                  v-for="s in supplierOptions"
                  :key="s.id"
                  :label="`${s.supplierName} (${s.supplierCode})`"
                  :value="s.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="预计到货日">
              <el-date-picker
                v-model="orderForm.expectedDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="选择日期"
                style="width: 100%"
              />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="orderForm.remark" placeholder="采购用途或交货要求" />
        </el-form-item>
      </el-form>

      <div class="line-bar">
        <span>采购明细（合计：<strong class="mono-text">¥{{ draftTotalAmount.toFixed(2) }}</strong>）</span>
        <el-button type="primary" plain size="small" :icon="Plus" @click="addDraftLine">添加物料行</el-button>
      </div>

      <el-table :data="draftLines" border size="small">
        <el-table-column label="物料" min-width="230">
          <template #default="{ row }">
            <el-select
              v-model="(row as OrderDraftLine).itemId"
              placeholder="选择物料"
              filterable
              style="width: 100%"
              @change="handleDraftItemChange(row as OrderDraftLine)"
            >
              <el-option
                v-for="i in itemOptions"
                :key="i.id"
                :label="`${i.itemName} (${i.itemCode})`"
                :value="i.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="采购数量" width="135">
          <template #default="{ row }">
            <el-input-number v-model="(row as OrderDraftLine).orderQty" :min="0.0001" :precision="2" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="采购单价" width="135">
          <template #default="{ row }">
            <el-input-number v-model="(row as OrderDraftLine).unitPrice" :min="0" :precision="2" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="小计" width="110" align="right">
          <template #default="{ row }">
            <span class="mono-text">
              ¥{{ (((row as OrderDraftLine).orderQty || 0) * ((row as OrderDraftLine).unitPrice || 0)).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="60" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" :icon="Delete" :disabled="draftLines.length <= 1" @click="removeDraftLine($index)" />
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSaveOrder">保存草稿</el-button>
      </template>
    </el-dialog>

    <!-- 分批收货入库弹窗 -->
    <el-dialog
      v-model="receiptVisible"
      :title="`分批收货入库 - ${receiptTargetPo?.poNo || ''}`"
      width="720px"
      destroy-on-close
    >
      <el-form label-width="80px">
        <el-form-item label="入库备注">
          <el-input v-model="receiptRemark" placeholder="例如：第一批到货检验合格" />
        </el-form-item>
      </el-form>
      <el-table :data="receiptLines" border size="small">
        <el-table-column label="物料" min-width="200">
          <template #default="{ row }">
            {{ itemMap.get((row as ReceiptDraftLine).itemId)?.itemName || `#${(row as ReceiptDraftLine).itemId}` }}
          </template>
        </el-table-column>
        <el-table-column label="订单数" width="85" align="right">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as ReceiptDraftLine).orderQty }}</span>
          </template>
        </el-table-column>
        <el-table-column label="已收数" width="85" align="right">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as ReceiptDraftLine).receivedQty }}</span>
          </template>
        </el-table-column>
        <el-table-column label="待收数" width="85" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">{{ (row as ReceiptDraftLine).remainingQty }}</span>
          </template>
        </el-table-column>
        <el-table-column label="本次收货数" width="150">
          <template #default="{ row }">
            <el-input-number
              v-model="(row as ReceiptDraftLine).receiveQty"
              :min="0"
              :max="(row as ReceiptDraftLine).remainingQty"
              :precision="2"
              size="small"
              style="width: 100%"
            />
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="receiptVisible = false">取消</el-button>
        <el-button type="success" :loading="receiptSubmitting" @click="handleSubmitReceipt">
          确认收货入库
        </el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="采购订单详情" size="660px">
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="采购单号">
              <span class="mono-text">{{ currentDetail.order.poNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="currentDetail.order.status" />
            </el-descriptions-item>
            <el-descriptions-item label="供应商">
              {{ supplierMap.get(currentDetail.order.supplierId)?.supplierName || `#${currentDetail.order.supplierId}` }}
            </el-descriptions-item>
            <el-descriptions-item label="订单总额">
              <span class="mono-text bold">¥{{ Number(currentDetail.order.totalAmount).toFixed(2) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="预计到货日">
              {{ currentDetail.order.expectedDate || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="来源类型">
              {{ currentDetail.order.sourceType }}
            </el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              {{ currentDetail.order.remark || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="currentDetail.items" border size="small">
            <el-table-column label="物料" min-width="180">
              <template #default="{ row }">
                {{ itemMap.get((row as PurOrderItem).itemId)?.itemName || `#${(row as PurOrderItem).itemId}` }}
              </template>
            </el-table-column>
            <el-table-column label="订单数" width="85" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as PurOrderItem).orderQty) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="已收数" width="85" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as PurOrderItem).receivedQty) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="单价" width="95" align="right">
              <template #default="{ row }">
                <span class="mono-text">¥{{ Number((row as PurOrderItem).unitPrice).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="金额" width="105" align="right">
              <template #default="{ row }">
                <span class="mono-text bold">¥{{ Number((row as PurOrderItem).amount).toFixed(2) }}</span>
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

.line-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 13.5px;
}
</style>
