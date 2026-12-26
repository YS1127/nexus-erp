<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { salesApi } from '@/api/sales'
import { inventoryApi } from '@/api/inventory'
import type { InvItem } from '@/types/inventory'
import type {
  SalCustomer,
  SalOrder,
  SalOrderDetailVO,
  SalOrderItem,
  SalOrderStatus
} from '@/types/sales'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

interface OrderDraftLine {
  itemId: number | undefined
  orderQty: number
  unitPrice: number
}

interface ShipDraftLine {
  soItemId: number
  itemId: number
  orderQty: number
  lockedQty: number
  shippedQty: number
  remainingQty: number
  shipQty: number
}

interface ReturnDraftLine {
  soItemId: number
  itemId: number
  shippedQty: number
  returnedQty: number
  maxReturnQty: number
  returnQty: number
}

const loading = ref(false)
const tableData = ref<SalOrder[]>([])
const total = ref(0)

const customerOptions = ref<SalCustomer[]>([])
const itemOptions = ref<InvItem[]>([])

const customerMap = computed(() => {
  const map = new Map<number, SalCustomer>()
  customerOptions.value.forEach((c) => map.set(c.id, c))
  return map
})

const itemMap = computed(() => {
  const map = new Map<number, InvItem>()
  itemOptions.value.forEach((i) => map.set(i.id, i))
  return map
})

const statusOptions: { value: SalOrderStatus; label: string }[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已审批(已锁库)' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'PARTIAL_SHIPPED', label: '部分发货' },
  { value: 'SHIPPED', label: '已发完' },
  { value: 'COMPLETED', label: '已完成(已结清)' },
  { value: 'CANCELLED', label: '已取消' }
]

const query = reactive<{
  customerId: number | undefined
  status: SalOrderStatus | ''
  keyword: string
  pageNum: number
  pageSize: number
}>({
  customerId: undefined,
  status: '',
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

// 新增/编辑销售单
const formVisible = ref(false)
const isEdit = ref(false)
const editOrderId = ref<number | undefined>(undefined)
const submitting = ref(false)
const orderForm = reactive({
  customerId: undefined as number | undefined,
  orderDate: '' as string | null,
  dueDate: '' as string | null,
  remark: ''
})
const draftLines = ref<OrderDraftLine[]>([])

const draftTotalAmount = computed(() =>
  draftLines.value.reduce((sum, l) => sum + (Number(l.orderQty) || 0) * (Number(l.unitPrice) || 0), 0)
)

// 详情抽屉
const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<SalOrderDetailVO | null>(null)

// 分批发货弹窗
const shipVisible = ref(false)
const shipSubmitting = ref(false)
const shipTargetSo = ref<SalOrder | null>(null)
const shipForm = reactive({ carrier: '', trackingNo: '', remark: '' })
const shipLines = ref<ShipDraftLine[]>([])

// 发起退货弹窗
const returnVisible = ref(false)
const returnSubmitting = ref(false)
const returnTargetSo = ref<SalOrder | null>(null)
const returnReason = ref('')
const returnLines = ref<ReturnDraftLine[]>([])

async function fetchOrders() {
  loading.value = true
  try {
    const res = await salesApi.getOrders({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      customerId: query.customerId,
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
  query.customerId = undefined
  query.status = ''
  query.keyword = ''
  query.pageNum = 1
  fetchOrders()
}

function openCreate() {
  isEdit.value = false
  editOrderId.value = undefined
  orderForm.customerId = customerOptions.value[0]?.id
  orderForm.orderDate = new Date().toISOString().slice(0, 10)
  orderForm.dueDate = null
  orderForm.remark = ''
  draftLines.value = [{ itemId: undefined, orderQty: 1, unitPrice: 0 }]
  formVisible.value = true
}

async function openEdit(row: SalOrder) {
  const detail = await salesApi.getOrderDetail(row.id)
  isEdit.value = true
  editOrderId.value = row.id
  orderForm.customerId = detail.order.customerId
  orderForm.orderDate = detail.order.orderDate || null
  orderForm.dueDate = detail.order.dueDate || null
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
    line.unitPrice = Number(item.salePrice ?? item.standardCost ?? 0)
  }
}

async function handleSaveOrder() {
  if (!orderForm.customerId) {
    ElMessage.warning('请选择客户')
    return
  }
  const items = draftLines.value.filter(
    (l): l is { itemId: number; orderQty: number; unitPrice: number } =>
      Boolean(l.itemId) && Number(l.orderQty) > 0
  )
  if (items.length === 0) {
    ElMessage.warning('请至少添加一条有效销售明细')
    return
  }

  submitting.value = true
  try {
    const payload = {
      customerId: orderForm.customerId,
      orderDate: orderForm.orderDate || null,
      dueDate: orderForm.dueDate || null,
      remark: orderForm.remark.trim() || undefined,
      items
    }
    if (isEdit.value && editOrderId.value) {
      await salesApi.updateOrder(editOrderId.value, payload)
      ElMessage.success('销售订单已更新')
    } else {
      await salesApi.createOrder(payload)
      ElMessage.success('销售订单草稿已创建')
    }
    formVisible.value = false
    fetchOrders()
  } finally {
    submitting.value = false
  }
}

async function openDetail(row: SalOrder) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    currentDetail.value = await salesApi.getOrderDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function handleSubmitOrder(row: SalOrder) {
  await ElMessageBox.confirm(`确认提交销售订单「${row.soNo}」审批吗？`, '提交审批', { type: 'info' })
  await salesApi.submitOrder(row.id)
  ElMessage.success('已提交审批')
  fetchOrders()
}

async function handleApproveOrder(row: SalOrder) {
  await ElMessageBox.confirm(
    `确认审批通过销售订单「${row.soNo}」？审批后系统将按当前成品可用库存自动锁库。`,
    '审批通过确认',
    { type: 'success' }
  )
  await salesApi.approveOrder(row.id)
  ElMessage.success('审批通过并已完成成品锁库')
  fetchOrders()
}

async function handleRejectOrder(row: SalOrder) {
  try {
    const { value } = await ElMessageBox.prompt(`请输入驳回销售订单「${row.soNo}」的原因（可选）`, '驳回销售订单')
    await salesApi.rejectOrder(row.id, value?.trim() || undefined)
    ElMessage.success('销售订单已驳回')
    fetchOrders()
  } catch {
    // cancelled
  }
}

async function handleCancelOrder(row: SalOrder) {
  try {
    await ElMessageBox.confirm(
      `确认取消销售订单「${row.soNo}」吗？（将自动释放已锁定的成品库存）`,
      '取消确认',
      { type: 'warning' }
    )
    await salesApi.cancelOrder(row.id)
    ElMessage.success('销售订单已取消并释放锁库')
    fetchOrders()
  } catch {
    // cancelled
  }
}

async function openShipDialog(row: SalOrder) {
  const detail = await salesApi.getOrderDetail(row.id)
  shipTargetSo.value = detail.order
  shipForm.carrier = ''
  shipForm.trackingNo = ''
  shipForm.remark = ''
  shipLines.value = detail.items
    .map((it) => {
      const remaining = Math.max(0, Number(it.orderQty) - Number(it.shippedQty))
      return {
        soItemId: it.id,
        itemId: it.itemId,
        orderQty: Number(it.orderQty),
        lockedQty: Number(it.lockedQty ?? 0),
        shippedQty: Number(it.shippedQty ?? 0),
        remainingQty: remaining,
        shipQty: remaining
      }
    })
    .filter((l) => l.remainingQty > 0)

  if (shipLines.value.length === 0) {
    ElMessage.info('该订单所有明细已全部发货')
    return
  }
  shipVisible.value = true
}

async function handleSubmitShipment() {
  if (!shipTargetSo.value) return
  const items = shipLines.value
    .filter((l) => Number(l.shipQty) > 0)
    .map((l) => ({ soItemId: l.soItemId, shipQty: Number(l.shipQty) }))

  if (items.length === 0) {
    ElMessage.warning('请至少填写一条大于 0 的本次发货数量')
    return
  }

  shipSubmitting.value = true
  try {
    await salesApi.createShipment({
      soId: shipTargetSo.value.id,
      carrier: shipForm.carrier.trim() || undefined,
      trackingNo: shipForm.trackingNo.trim() || undefined,
      remark: shipForm.remark.trim() || undefined,
      items
    })
    ElMessage.success('发货成功！已自动扣减库存并生成应收账款单')
    shipVisible.value = false
    fetchOrders()
  } finally {
    shipSubmitting.value = false
  }
}

async function openReturnDialog(row: SalOrder) {
  const detail = await salesApi.getOrderDetail(row.id)
  returnTargetSo.value = detail.order
  returnReason.value = ''
  returnLines.value = detail.items
    .map((it) => {
      const maxRet = Math.max(0, Number(it.shippedQty ?? 0) - Number(it.returnedQty ?? 0))
      return {
        soItemId: it.id,
        itemId: it.itemId,
        shippedQty: Number(it.shippedQty ?? 0),
        returnedQty: Number(it.returnedQty ?? 0),
        maxReturnQty: maxRet,
        returnQty: 0
      }
    })
    .filter((l) => l.maxReturnQty > 0)

  if (returnLines.value.length === 0) {
    ElMessage.info('该订单暂无可退货的已发数量')
    return
  }
  returnVisible.value = true
}

async function handleSubmitReturn() {
  if (!returnTargetSo.value) return
  const items = returnLines.value
    .filter((l) => Number(l.returnQty) > 0)
    .map((l) => ({ soItemId: l.soItemId, returnQty: Number(l.returnQty) }))

  if (items.length === 0) {
    ElMessage.warning('请至少填写一条大于 0 的退货数量')
    return
  }

  returnSubmitting.value = true
  try {
    await salesApi.createReturn({
      soId: returnTargetSo.value.id,
      reason: returnReason.value.trim() || undefined,
      items
    })
    ElMessage.success('销售退货草稿已创建，请前往「发货与退货」提交审批')
    returnVisible.value = false
  } finally {
    returnSubmitting.value = false
  }
}

onMounted(async () => {
  const [custs, items] = await Promise.all([
    salesApi.getCustomerOptions(),
    inventoryApi.getItemOptions()
  ])
  customerOptions.value = custs
  itemOptions.value = items
  await fetchOrders()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="销售订单"
      subtitle="支持审批自动锁库、分批发货（自动生成应收单）及退货发起，应收全部结清后订单自动完工"
    >
      <template #actions>
        <el-button
          v-perm="'sales:order:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建销售订单
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.customerId"
              placeholder="选择客户"
              clearable
              filterable
              style="width: 190px"
              @change="handleSearch"
            >
              <el-option
                v-for="c in customerOptions"
                :key="c.id"
                :label="c.customerName"
                :value="c.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-select
              v-model="query.status"
              placeholder="订单状态"
              clearable
              style="width: 150px"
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
              placeholder="搜索销售单号 / 备注"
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
        <el-table-column prop="soNo" label="销售单号" min-width="165">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SalOrder).soNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="客户" min-width="165" show-overflow-tooltip>
          <template #default="{ row }">
            {{ customerMap.get((row as SalOrder).customerId)?.customerName || `#${(row as SalOrder).customerId}` }}
          </template>
        </el-table-column>
        <el-table-column label="订单总额" width="125" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">¥{{ Number((row as SalOrder).totalAmount ?? 0).toFixed(2) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="下单 / 交期" width="195" align="center">
          <template #default="{ row }">
            <span class="mono-text">
              {{ (row as SalOrder).orderDate || '-' }} / {{ (row as SalOrder).dueDate || '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as SalOrder).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="168" />
        <el-table-column label="操作" width="310" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row as SalOrder)">
              详情
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED'].includes((row as SalOrder).status)"
              v-perm="'sales:order:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as SalOrder)"
            >
              编辑
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED'].includes((row as SalOrder).status)"
              v-perm="'sales:order:create'"
              link
              type="warning"
              size="small"
              @click="handleSubmitOrder(row as SalOrder)"
            >
              提交
            </el-button>
            <el-button
              v-if="(row as SalOrder).status === 'PENDING_APPROVAL'"
              v-perm="'sales:order:approve'"
              link
              type="success"
              size="small"
              @click="handleApproveOrder(row as SalOrder)"
            >
              通过锁库
            </el-button>
            <el-button
              v-if="(row as SalOrder).status === 'PENDING_APPROVAL'"
              v-perm="'sales:order:approve'"
              link
              type="danger"
              size="small"
              @click="handleRejectOrder(row as SalOrder)"
            >
              驳回
            </el-button>
            <el-button
              v-if="['APPROVED', 'PARTIAL_SHIPPED'].includes((row as SalOrder).status)"
              v-perm="'sales:shipment:create'"
              link
              type="success"
              size="small"
              @click="openShipDialog(row as SalOrder)"
            >
              分批发货
            </el-button>
            <el-button
              v-if="['PARTIAL_SHIPPED', 'SHIPPED', 'COMPLETED'].includes((row as SalOrder).status)"
              v-perm="'sales:return:create'"
              link
              type="warning"
              size="small"
              @click="openReturnDialog(row as SalOrder)"
            >
              退货
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED', 'APPROVED'].includes((row as SalOrder).status)"
              v-perm="'sales:order:update'"
              link
              type="info"
              size="small"
              @click="handleCancelOrder(row as SalOrder)"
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

    <!-- 新建/编辑销售单弹窗 -->
    <el-dialog
      v-model="formVisible"
      :title="isEdit ? '编辑销售订单' : '新建销售订单'"
      width="780px"
      destroy-on-close
    >
      <el-form label-width="85px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="客户" required>
              <el-select v-model="orderForm.customerId" placeholder="请选择客户" filterable style="width: 100%">
                <el-option
                  v-for="c in customerOptions"
                  :key="c.id"
                  :label="`${c.customerName} (${c.customerCode})`"
                  :value="c.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="下单日期">
              <el-date-picker v-model="orderForm.orderDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="交货日期">
              <el-date-picker v-model="orderForm.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="orderForm.remark" placeholder="订单要求或交货说明" />
        </el-form-item>
      </el-form>

      <div class="line-bar">
        <span>销售明细（合计：<strong class="mono-text">¥{{ draftTotalAmount.toFixed(2) }}</strong>）</span>
        <el-button type="primary" plain size="small" :icon="Plus" @click="addDraftLine">添加产品行</el-button>
      </div>

      <el-table :data="draftLines" border size="small">
        <el-table-column label="产品 / 物料" min-width="230">
          <template #default="{ row }">
            <el-select
              v-model="(row as OrderDraftLine).itemId"
              placeholder="选择产品"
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
        <el-table-column label="数量" width="135">
          <template #default="{ row }">
            <el-input-number v-model="(row as OrderDraftLine).orderQty" :min="0.0001" :precision="2" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="销售单价" width="135">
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

    <!-- 分批发货弹窗 -->
    <el-dialog v-model="shipVisible" :title="`分批发货 - ${shipTargetSo?.soNo || ''}`" width="760px" destroy-on-close>
      <el-form label-width="85px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="承运商">
              <el-input v-model="shipForm.carrier" placeholder="例如：顺丰快运" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="物流单号">
              <el-input v-model="shipForm.trackingNo" placeholder="例如：SF100001" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="发货备注">
          <el-input v-model="shipForm.remark" placeholder="例如：第一批发货" />
        </el-form-item>
      </el-form>
      <el-table :data="shipLines" border size="small">
        <el-table-column label="产品" min-width="190">
          <template #default="{ row }">
            {{ itemMap.get((row as ShipDraftLine).itemId)?.itemName || `#${(row as ShipDraftLine).itemId}` }}
          </template>
        </el-table-column>
        <el-table-column label="订单/已锁/已发" width="145" align="center">
          <template #default="{ row }">
            <span class="mono-text">
              {{ (row as ShipDraftLine).orderQty }} / {{ (row as ShipDraftLine).lockedQty }} / {{ (row as ShipDraftLine).shippedQty }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="待发数" width="85" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">{{ (row as ShipDraftLine).remainingQty }}</span>
          </template>
        </el-table-column>
        <el-table-column label="本次发货数" width="150">
          <template #default="{ row }">
            <el-input-number
              v-model="(row as ShipDraftLine).shipQty"
              :min="0"
              :max="(row as ShipDraftLine).remainingQty"
              :precision="2"
              size="small"
              style="width: 100%"
            />
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="shipVisible = false">取消</el-button>
        <el-button type="success" :loading="shipSubmitting" @click="handleSubmitShipment">
          确认发货并生应收
        </el-button>
      </template>
    </el-dialog>

    <!-- 发起退货草稿弹窗 -->
    <el-dialog v-model="returnVisible" :title="`发起销售退货 - ${returnTargetSo?.soNo || ''}`" width="680px" destroy-on-close>
      <el-form label-width="80px">
        <el-form-item label="退货原因">
          <el-input v-model="returnReason" placeholder="例如：包装破损退回" />
        </el-form-item>
      </el-form>
      <el-table :data="returnLines" border size="small">
        <el-table-column label="产品" min-width="200">
          <template #default="{ row }">
            {{ itemMap.get((row as ReturnDraftLine).itemId)?.itemName || `#${(row as ReturnDraftLine).itemId}` }}
          </template>
        </el-table-column>
        <el-table-column label="可退数量" width="95" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">{{ (row as ReturnDraftLine).maxReturnQty }}</span>
          </template>
        </el-table-column>
        <el-table-column label="本次退货数" width="150">
          <template #default="{ row }">
            <el-input-number
              v-model="(row as ReturnDraftLine).returnQty"
              :min="0"
              :max="(row as ReturnDraftLine).maxReturnQty"
              :precision="2"
              size="small"
              style="width: 100%"
            />
          </template>
        </el-table-column>
      </el-table>
      <template #footer>
        <el-button @click="returnVisible = false">取消</el-button>
        <el-button type="warning" :loading="returnSubmitting" @click="handleSubmitReturn">
          创建退货草稿
        </el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="销售订单详情" size="700px">
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="销售单号">
              <span class="mono-text">{{ currentDetail.order.soNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="currentDetail.order.status" />
            </el-descriptions-item>
            <el-descriptions-item label="客户">
              {{ customerMap.get(currentDetail.order.customerId)?.customerName || `#${currentDetail.order.customerId}` }}
            </el-descriptions-item>
            <el-descriptions-item label="订单总额">
              <span class="mono-text bold">¥{{ Number(currentDetail.order.totalAmount).toFixed(2) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="下单 / 交期">
              {{ currentDetail.order.orderDate || '-' }} / {{ currentDetail.order.dueDate || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="备注">
              {{ currentDetail.order.remark || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="currentDetail.items" border size="small">
            <el-table-column label="产品" min-width="170">
              <template #default="{ row }">
                {{ itemMap.get((row as SalOrderItem).itemId)?.itemName || `#${(row as SalOrderItem).itemId}` }}
              </template>
            </el-table-column>
            <el-table-column label="订购" width="75" align="right">
              <template #default="{ row }">{{ Number((row as SalOrderItem).orderQty) }}</template>
            </el-table-column>
            <el-table-column label="已锁" width="75" align="right">
              <template #default="{ row }">{{ Number((row as SalOrderItem).lockedQty ?? 0) }}</template>
            </el-table-column>
            <el-table-column label="已发" width="75" align="right">
              <template #default="{ row }">{{ Number((row as SalOrderItem).shippedQty ?? 0) }}</template>
            </el-table-column>
            <el-table-column label="已退" width="75" align="right">
              <template #default="{ row }">{{ Number((row as SalOrderItem).returnedQty ?? 0) }}</template>
            </el-table-column>
            <el-table-column label="单价" width="90" align="right">
              <template #default="{ row }">¥{{ Number((row as SalOrderItem).unitPrice).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="100" align="right">
              <template #default="{ row }">
                <span class="mono-text bold">¥{{ Number((row as SalOrderItem).amount).toFixed(2) }}</span>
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
