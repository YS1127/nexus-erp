<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { salesApi } from '@/api/sales'
import { inventoryApi } from '@/api/inventory'
import type { InvItem } from '@/types/inventory'
import type {
  SalCustomer,
  SalReturn,
  SalReturnDetailVO,
  SalReturnItem,
  SalReturnStatus,
  SalShipment,
  SalShipmentDetailVO,
  SalShipmentItem,
  SalShipmentStatus
} from '@/types/sales'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const activeTab = ref<'shipments' | 'returns'>('shipments')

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

// 发货单
const shipLoading = ref(false)
const shipList = ref<SalShipment[]>([])
const shipTotal = ref(0)
const shipQuery = reactive<{
  customerId: number | undefined
  status: SalShipmentStatus | ''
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

const shipDetailVisible = ref(false)
const shipDetailLoading = ref(false)
const shipDetail = ref<SalShipmentDetailVO | null>(null)

// 退货单
const retLoading = ref(false)
const retList = ref<SalReturn[]>([])
const retTotal = ref(0)
const retQuery = reactive<{
  customerId: number | undefined
  status: SalReturnStatus | ''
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

const retDetailVisible = ref(false)
const retDetailLoading = ref(false)
const retDetail = ref<SalReturnDetailVO | null>(null)

async function fetchShipments() {
  shipLoading.value = true
  try {
    const res = await salesApi.getShipments({
      pageNum: shipQuery.pageNum,
      pageSize: shipQuery.pageSize,
      customerId: shipQuery.customerId,
      status: shipQuery.status || undefined,
      keyword: shipQuery.keyword.trim() || undefined
    })
    shipList.value = res.records
    shipTotal.value = res.total
  } finally {
    shipLoading.value = false
  }
}

async function fetchReturns() {
  retLoading.value = true
  try {
    const res = await salesApi.getReturns({
      pageNum: retQuery.pageNum,
      pageSize: retQuery.pageSize,
      customerId: retQuery.customerId,
      status: retQuery.status || undefined,
      keyword: retQuery.keyword.trim() || undefined
    })
    retList.value = res.records
    retTotal.value = res.total
  } finally {
    retLoading.value = false
  }
}

async function openShipDetail(row: SalShipment) {
  shipDetailVisible.value = true
  shipDetailLoading.value = true
  try {
    shipDetail.value = await salesApi.getShipmentDetail(row.id)
  } finally {
    shipDetailLoading.value = false
  }
}

async function handleSign(row: SalShipment) {
  await ElMessageBox.confirm(`确认发货单「${row.shipmentNo}」已被客户签收吗？`, '签收确认', { type: 'success' })
  await salesApi.signShipment(row.id)
  ElMessage.success('已确认客户签收')
  fetchShipments()
}

async function openReturnDetail(row: SalReturn) {
  retDetailVisible.value = true
  retDetailLoading.value = true
  try {
    retDetail.value = await salesApi.getReturnDetail(row.id)
  } finally {
    retDetailLoading.value = false
  }
}

async function handleSubmitReturn(row: SalReturn) {
  await ElMessageBox.confirm(`确认提交退货单「${row.returnNo}」进入审批吗？`, '提交审批', { type: 'info' })
  await salesApi.submitReturn(row.id)
  ElMessage.success('已提交审批')
  fetchReturns()
}

async function handleApproveReturn(row: SalReturn) {
  await ElMessageBox.confirm(
    `确认审批通过退货单「${row.returnNo}」？通过后将自动回补成品库存并抵扣应收账款。`,
    '审批通过确认',
    { type: 'warning' }
  )
  await salesApi.approveReturn(row.id)
  ElMessage.success('退货已审批通过，库存与应收已自动更新')
  fetchReturns()
}

async function handleRejectReturn(row: SalReturn) {
  try {
    const { value } = await ElMessageBox.prompt(`请输入驳回退货单「${row.returnNo}」的原因（可选）`, '驳回退货单')
    await salesApi.rejectReturn(row.id, value?.trim() || undefined)
    ElMessage.success('退货单已驳回')
    fetchReturns()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  const [custs, items] = await Promise.all([
    salesApi.getCustomerOptions(),
    inventoryApi.getItemOptions()
  ])
  customerOptions.value = custs
  itemOptions.value = items
  await Promise.all([fetchShipments(), fetchReturns()])
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="销售发货与退货"
      subtitle="跟踪分批发货单物流签收，以及销售退货单审批流（审批通过自动回补库存并抵扣应收）"
    />

    <div class="nexus-card">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="销售发货单" name="shipments">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="fetchShipments">
              <el-form-item>
                <el-select v-model="shipQuery.customerId" placeholder="客户" clearable filterable style="width: 185px" @change="fetchShipments">
                  <el-option v-for="c in customerOptions" :key="c.id" :label="c.customerName" :value="c.id" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-select v-model="shipQuery.status" placeholder="状态" clearable style="width: 125px" @change="fetchShipments">
                  <el-option label="已发货" value="SHIPPED" />
                  <el-option label="已签收" value="SIGNED" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-input v-model="shipQuery.keyword" placeholder="搜索发货单号 / 物流单号" clearable style="width: 210px" @keyup.enter="fetchShipments" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :icon="Search" @click="fetchShipments">查询</el-button>
                <el-button :icon="Refresh" @click="() => { shipQuery.customerId = undefined; shipQuery.status = ''; shipQuery.keyword = ''; fetchShipments() }">重置</el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-table v-loading="shipLoading" :data="shipList" border stripe>
            <el-table-column prop="shipmentNo" label="发货单号" min-width="165">
              <template #default="{ row }">
                <span class="mono-text">{{ (row as SalShipment).shipmentNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="客户" min-width="165">
              <template #default="{ row }">
                {{ customerMap.get((row as SalShipment).customerId)?.customerName || `#${(row as SalShipment).customerId}` }}
              </template>
            </el-table-column>
            <el-table-column label="物流信息" min-width="175" show-overflow-tooltip>
              <template #default="{ row }">
                {{ (row as SalShipment).carrier || '-' }}
                <span v-if="(row as SalShipment).trackingNo" class="mono-text muted">({{ (row as SalShipment).trackingNo }})</span>
              </template>
            </el-table-column>
            <el-table-column label="发货金额" width="125" align="right">
              <template #default="{ row }">
                <span class="mono-text bold">¥{{ Number((row as SalShipment).totalAmount ?? 0).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <StatusTag :status="(row as SalShipment).status" />
              </template>
            </el-table-column>
            <el-table-column label="发货时间" width="168">
              <template #default="{ row }">
                {{ (row as SalShipment).shippedAt || (row as SalShipment).createdAt }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openShipDetail(row as SalShipment)">
                  详情
                </el-button>
                <el-button
                  v-if="(row as SalShipment).status === 'SHIPPED'"
                  v-perm="'sales:shipment:create'"
                  link
                  type="success"
                  size="small"
                  @click="handleSign(row as SalShipment)"
                >
                  确认签收
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="nexus-pagination">
            <el-pagination
              v-model:current-page="shipQuery.pageNum"
              v-model:page-size="shipQuery.pageSize"
              :total="shipTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next"
              @current-change="fetchShipments"
              @size-change="fetchShipments"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="销售退货单" name="returns">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="fetchReturns">
              <el-form-item>
                <el-select v-model="retQuery.customerId" placeholder="客户" clearable filterable style="width: 185px" @change="fetchReturns">
                  <el-option v-for="c in customerOptions" :key="c.id" :label="c.customerName" :value="c.id" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-select v-model="retQuery.status" placeholder="状态" clearable style="width: 135px" @change="fetchReturns">
                  <el-option label="草稿" value="DRAFT" />
                  <el-option label="待审批" value="PENDING_APPROVAL" />
                  <el-option label="已审批" value="APPROVED" />
                  <el-option label="已驳回" value="REJECTED" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-input v-model="retQuery.keyword" placeholder="搜索退货单号 / 原因" clearable style="width: 210px" @keyup.enter="fetchReturns" />
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :icon="Search" @click="fetchReturns">查询</el-button>
                <el-button :icon="Refresh" @click="() => { retQuery.customerId = undefined; retQuery.status = ''; retQuery.keyword = ''; fetchReturns() }">重置</el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-table v-loading="retLoading" :data="retList" border stripe>
            <el-table-column prop="returnNo" label="退货单号" min-width="165">
              <template #default="{ row }">
                <span class="mono-text">{{ (row as SalReturn).returnNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="客户" min-width="165">
              <template #default="{ row }">
                {{ customerMap.get((row as SalReturn).customerId)?.customerName || `#${(row as SalReturn).customerId}` }}
              </template>
            </el-table-column>
            <el-table-column label="退货金额" width="125" align="right">
              <template #default="{ row }">
                <span class="mono-text bold">¥{{ Number((row as SalReturn).totalAmount ?? 0).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="reason" label="退货原因" min-width="170" show-overflow-tooltip />
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <StatusTag :status="(row as SalReturn).status" />
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="创建时间" width="168" />
            <el-table-column label="操作" width="230" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openReturnDetail(row as SalReturn)">
                  详情
                </el-button>
                <el-button
                  v-if="['DRAFT', 'REJECTED'].includes((row as SalReturn).status)"
                  v-perm="'sales:return:create'"
                  link
                  type="warning"
                  size="small"
                  @click="handleSubmitReturn(row as SalReturn)"
                >
                  提交审批
                </el-button>
                <el-button
                  v-if="(row as SalReturn).status === 'PENDING_APPROVAL'"
                  v-perm="'sales:return:approve'"
                  link
                  type="success"
                  size="small"
                  @click="handleApproveReturn(row as SalReturn)"
                >
                  审批通过
                </el-button>
                <el-button
                  v-if="(row as SalReturn).status === 'PENDING_APPROVAL'"
                  v-perm="'sales:return:approve'"
                  link
                  type="danger"
                  size="small"
                  @click="handleRejectReturn(row as SalReturn)"
                >
                  驳回
                </el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="nexus-pagination">
            <el-pagination
              v-model:current-page="retQuery.pageNum"
              v-model:page-size="retQuery.pageSize"
              :total="retTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next"
              @current-change="fetchReturns"
              @size-change="fetchReturns"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 发货详情抽屉 -->
    <el-drawer v-model="shipDetailVisible" title="销售发货单详情" size="620px">
      <div v-loading="shipDetailLoading">
        <template v-if="shipDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="发货单号">
              <span class="mono-text">{{ shipDetail.shipment.shipmentNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="shipDetail.shipment.status" />
            </el-descriptions-item>
            <el-descriptions-item label="承运商 / 运单">
              {{ shipDetail.shipment.carrier || '-' }} / {{ shipDetail.shipment.trackingNo || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="发货金额">
              <span class="mono-text bold">¥{{ Number(shipDetail.shipment.totalAmount).toFixed(2) }}</span>
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="shipDetail.items" border size="small">
            <el-table-column label="产品" min-width="190">
              <template #default="{ row }">
                {{ itemMap.get((row as SalShipmentItem).itemId)?.itemName || `#${(row as SalShipmentItem).itemId}` }}
              </template>
            </el-table-column>
            <el-table-column label="发货数" width="85" align="right">
              <template #default="{ row }">{{ Number((row as SalShipmentItem).shipQty) }}</template>
            </el-table-column>
            <el-table-column label="单价" width="95" align="right">
              <template #default="{ row }">¥{{ Number((row as SalShipmentItem).unitPrice).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="105" align="right">
              <template #default="{ row }">¥{{ Number((row as SalShipmentItem).amount).toFixed(2) }}</template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-drawer>

    <!-- 退货详情抽屉 -->
    <el-drawer v-model="retDetailVisible" title="销售退货单详情" size="620px">
      <div v-loading="retDetailLoading">
        <template v-if="retDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="退货单号">
              <span class="mono-text">{{ retDetail.salesReturn.returnNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="retDetail.salesReturn.status" />
            </el-descriptions-item>
            <el-descriptions-item label="退货金额">
              <span class="mono-text bold">¥{{ Number(retDetail.salesReturn.totalAmount).toFixed(2) }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="退货原因">
              {{ retDetail.salesReturn.reason || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="retDetail.items" border size="small">
            <el-table-column label="产品" min-width="190">
              <template #default="{ row }">
                {{ itemMap.get((row as SalReturnItem).itemId)?.itemName || `#${(row as SalReturnItem).itemId}` }}
              </template>
            </el-table-column>
            <el-table-column label="退货数" width="85" align="right">
              <template #default="{ row }">{{ Number((row as SalReturnItem).returnQty) }}</template>
            </el-table-column>
            <el-table-column label="单价" width="95" align="right">
              <template #default="{ row }">¥{{ Number((row as SalReturnItem).unitPrice).toFixed(2) }}</template>
            </el-table-column>
            <el-table-column label="金额" width="105" align="right">
              <template #default="{ row }">¥{{ Number((row as SalReturnItem).amount).toFixed(2) }}</template>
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

.muted {
  color: #64748b;
}
</style>
