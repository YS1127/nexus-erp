<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { financeApi } from '@/api/finance'
import { salesApi } from '@/api/sales'
import { procurementApi } from '@/api/procurement'
import type {
  FinanceBillStatus,
  FinPayable,
  FinReceivable,
  PaymentMethod
} from '@/types/finance'
import type { SalCustomer } from '@/types/sales'
import type { PurSupplier } from '@/types/procurement'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const activeTab = ref<'ar' | 'ap'>('ar')

const customers = ref<SalCustomer[]>([])
const suppliers = ref<PurSupplier[]>([])

const customerMap = computed(() => {
  const map = new Map<number, SalCustomer>()
  customers.value.forEach((c) => map.set(c.id, c))
  return map
})

const supplierMap = computed(() => {
  const map = new Map<number, PurSupplier>()
  suppliers.value.forEach((s) => map.set(s.id, s))
  return map
})

const billStatuses: { value: FinanceBillStatus; label: string }[] = [
  { value: 'UNPAID', label: '未结清' },
  { value: 'PARTIAL_PAID', label: '部分核销' },
  { value: 'PAID', label: '已结清' },
  { value: 'CANCELLED', label: '已取消' }
]

const methodOptions: { value: PaymentMethod; label: string }[] = [
  { value: 'BANK_TRANSFER', label: '银行转账' },
  { value: 'ALIPAY', label: '支付宝' },
  { value: 'WECHAT', label: '微信支付' },
  { value: 'CASH', label: '现金' }
]

// 应收
const arLoading = ref(false)
const arList = ref<FinReceivable[]>([])
const arTotal = ref(0)
const arQuery = reactive<{
  customerId: number | undefined
  status: FinanceBillStatus | ''
  overdueOnly: boolean
  keyword: string
  pageNum: number
  pageSize: number
}>({
  customerId: undefined,
  status: '',
  overdueOnly: false,
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

// 应付
const apLoading = ref(false)
const apList = ref<FinPayable[]>([])
const apTotal = ref(0)
const apQuery = reactive<{
  supplierId: number | undefined
  status: FinanceBillStatus | ''
  overdueOnly: boolean
  keyword: string
  pageNum: number
  pageSize: number
}>({
  supplierId: undefined,
  status: '',
  overdueOnly: false,
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

// 收付款核销弹窗
const settleVisible = ref(false)
const settleMode = ref<'receive' | 'pay'>('receive')
const settleTitle = ref('')
const settleMax = ref(0)
const settleSubmitting = ref(false)
const settleForm = reactive({
  refId: 0,
  amount: 0,
  paymentMethod: 'BANK_TRANSFER' as PaymentMethod,
  paidAt: '' as string | null,
  remark: ''
})

async function fetchAr() {
  arLoading.value = true
  try {
    const res = await financeApi.getReceivables({
      pageNum: arQuery.pageNum,
      pageSize: arQuery.pageSize,
      customerId: arQuery.customerId,
      status: arQuery.status || undefined,
      overdueOnly: arQuery.overdueOnly || undefined,
      keyword: arQuery.keyword.trim() || undefined
    })
    arList.value = res.records
    arTotal.value = res.total
  } finally {
    arLoading.value = false
  }
}

async function fetchAp() {
  apLoading.value = true
  try {
    const res = await financeApi.getPayables({
      pageNum: apQuery.pageNum,
      pageSize: apQuery.pageSize,
      supplierId: apQuery.supplierId,
      status: apQuery.status || undefined,
      overdueOnly: apQuery.overdueOnly || undefined,
      keyword: apQuery.keyword.trim() || undefined
    })
    apList.value = res.records
    apTotal.value = res.total
  } finally {
    apLoading.value = false
  }
}

function openReceive(row: FinReceivable) {
  settleMode.value = 'receive'
  settleTitle.value = `登记收款核销 - ${row.arNo}`
  settleMax.value = Number(row.unpaidAmount)
  Object.assign(settleForm, {
    refId: row.id,
    amount: Number(row.unpaidAmount),
    paymentMethod: 'BANK_TRANSFER' as PaymentMethod,
    paidAt: null,
    remark: ''
  })
  settleVisible.value = true
}

function openPay(row: FinPayable) {
  settleMode.value = 'pay'
  settleTitle.value = `登记付款核销 - ${row.apNo}`
  settleMax.value = Number(row.unpaidAmount)
  Object.assign(settleForm, {
    refId: row.id,
    amount: Number(row.unpaidAmount),
    paymentMethod: 'BANK_TRANSFER' as PaymentMethod,
    paidAt: null,
    remark: ''
  })
  settleVisible.value = true
}

async function handleSettleSubmit() {
  if (settleForm.amount <= 0) {
    ElMessage.warning('核销金额必须大于 0')
    return
  }
  settleSubmitting.value = true
  try {
    const payload = {
      refId: settleForm.refId,
      amount: settleForm.amount,
      paymentMethod: settleForm.paymentMethod,
      paidAt: settleForm.paidAt || null,
      remark: settleForm.remark.trim() || undefined
    }
    if (settleMode.value === 'receive') {
      await financeApi.receivePayment(payload)
      ElMessage.success('收款核销成功')
      settleVisible.value = false
      fetchAr()
    } else {
      await financeApi.payPayable(payload)
      ElMessage.success('付款核销成功')
      settleVisible.value = false
      fetchAp()
    }
  } finally {
    settleSubmitting.value = false
  }
}

onMounted(async () => {
  const [custs, sups] = await Promise.all([
    salesApi.getCustomerOptions().catch(() => [] as SalCustomer[]),
    procurementApi.getSupplierOptions().catch(() => [] as PurSupplier[])
  ])
  customers.value = custs
  suppliers.value = sups
  await Promise.all([fetchAr(), fetchAp()])
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="应收与应付账款"
      subtitle="销售发货自动生成应收单、采购入库自动生成应付单，支持分批收付款核销与逾期监控"
    />

    <div class="nexus-card">
      <el-tabs v-model="activeTab">
        <el-tab-pane label="应收账款 (AR)" name="ar">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="fetchAr">
              <el-form-item>
                <el-select v-model="arQuery.customerId" placeholder="客户" clearable filterable style="width: 185px" @change="fetchAr">
                  <el-option v-for="c in customers" :key="c.id" :label="c.customerName" :value="c.id" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-select v-model="arQuery.status" placeholder="状态" clearable style="width: 130px" @change="fetchAr">
                  <el-option v-for="s in billStatuses" :key="s.value" :label="s.label" :value="s.value" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-input v-model="arQuery.keyword" placeholder="搜索应收单号" clearable style="width: 180px" @keyup.enter="fetchAr" />
              </el-form-item>
              <el-form-item>
                <el-checkbox v-model="arQuery.overdueOnly" @change="fetchAr">仅看逾期</el-checkbox>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :icon="Search" @click="fetchAr">查询</el-button>
                <el-button :icon="Refresh" @click="() => { arQuery.customerId = undefined; arQuery.status = ''; arQuery.overdueOnly = false; arQuery.keyword = ''; fetchAr() }">重置</el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-table v-loading="arLoading" :data="arList" border stripe>
            <el-table-column prop="arNo" label="应收单号" min-width="165">
              <template #default="{ row }">
                <span class="mono-text">{{ (row as FinReceivable).arNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="客户" min-width="165">
              <template #default="{ row }">
                {{ customerMap.get((row as FinReceivable).customerId)?.customerName || `#${(row as FinReceivable).customerId}` }}
              </template>
            </el-table-column>
            <el-table-column label="应收总额" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text">¥{{ Number((row as FinReceivable).totalAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="已收金额" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text green">¥{{ Number((row as FinReceivable).receivedAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="未收余额" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text bold red">¥{{ Number((row as FinReceivable).unpaidAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="dueDate" label="到期日" width="115" align="center" />
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <StatusTag :status="(row as FinReceivable).status" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="['UNPAID', 'PARTIAL_PAID'].includes((row as FinReceivable).status)"
                  v-perm="'finance:payment:create'"
                  link
                  type="success"
                  size="small"
                  @click="openReceive(row as FinReceivable)"
                >
                  收款核销
                </el-button>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="nexus-pagination">
            <el-pagination
              v-model:current-page="arQuery.pageNum"
              v-model:page-size="arQuery.pageSize"
              :total="arTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next"
              @current-change="fetchAr"
              @size-change="fetchAr"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="应付账款 (AP)" name="ap">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="fetchAp">
              <el-form-item>
                <el-select v-model="apQuery.supplierId" placeholder="供应商" clearable filterable style="width: 185px" @change="fetchAp">
                  <el-option v-for="s in suppliers" :key="s.id" :label="s.supplierName" :value="s.id" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-select v-model="apQuery.status" placeholder="状态" clearable style="width: 130px" @change="fetchAp">
                  <el-option v-for="s in billStatuses" :key="s.value" :label="s.label" :value="s.value" />
                </el-select>
              </el-form-item>
              <el-form-item>
                <el-input v-model="apQuery.keyword" placeholder="搜索应付单号" clearable style="width: 180px" @keyup.enter="fetchAp" />
              </el-form-item>
              <el-form-item>
                <el-checkbox v-model="apQuery.overdueOnly" @change="fetchAp">仅看逾期</el-checkbox>
              </el-form-item>
              <el-form-item>
                <el-button type="primary" :icon="Search" @click="fetchAp">查询</el-button>
                <el-button :icon="Refresh" @click="() => { apQuery.supplierId = undefined; apQuery.status = ''; apQuery.overdueOnly = false; apQuery.keyword = ''; fetchAp() }">重置</el-button>
              </el-form-item>
            </el-form>
          </div>

          <el-table v-loading="apLoading" :data="apList" border stripe>
            <el-table-column prop="apNo" label="应付单号" min-width="165">
              <template #default="{ row }">
                <span class="mono-text">{{ (row as FinPayable).apNo }}</span>
              </template>
            </el-table-column>
            <el-table-column label="供应商" min-width="165">
              <template #default="{ row }">
                {{ supplierMap.get((row as FinPayable).supplierId)?.supplierName || `#${(row as FinPayable).supplierId}` }}
              </template>
            </el-table-column>
            <el-table-column label="应付总额" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text">¥{{ Number((row as FinPayable).totalAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="已付金额" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text green">¥{{ Number((row as FinPayable).paidAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="未付余额" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text bold warn">¥{{ Number((row as FinPayable).unpaidAmount).toFixed(2) }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="dueDate" label="到期日" width="115" align="center" />
            <el-table-column label="状态" width="95" align="center">
              <template #default="{ row }">
                <StatusTag :status="(row as FinPayable).status" />
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-if="['UNPAID', 'PARTIAL_PAID'].includes((row as FinPayable).status)"
                  v-perm="'finance:payment:create'"
                  link
                  type="warning"
                  size="small"
                  @click="openPay(row as FinPayable)"
                >
                  付款核销
                </el-button>
                <span v-else class="muted">-</span>
              </template>
            </el-table-column>
          </el-table>

          <div class="nexus-pagination">
            <el-pagination
              v-model:current-page="apQuery.pageNum"
              v-model:page-size="apQuery.pageSize"
              :total="apTotal"
              :page-sizes="[10, 20, 50, 100]"
              layout="total, sizes, prev, pager, next"
              @current-change="fetchAp"
              @size-change="fetchAp"
            />
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 收/付款核销弹窗 -->
    <el-dialog v-model="settleVisible" :title="settleTitle" width="460px" destroy-on-close>
      <el-form label-width="95px">
        <el-form-item label="待核销余额">
          <span class="mono-text bold">¥{{ settleMax.toFixed(2) }}</span>
        </el-form-item>
        <el-form-item label="本次金额" required>
          <el-input-number
            v-model="settleForm.amount"
            :min="0.01"
            :max="settleMax"
            :precision="2"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="支付方式" required>
          <el-select v-model="settleForm.paymentMethod" style="width: 100%">
            <el-option v-for="m in methodOptions" :key="m.value" :label="m.label" :value="m.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="发生时间">
          <el-date-picker
            v-model="settleForm.paidAt"
            type="datetime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            placeholder="留空默认当前时间"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="settleForm.remark" placeholder="例如：首笔回款 / 尾款结清" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="settleVisible = false">取消</el-button>
        <el-button
          :type="settleMode === 'receive' ? 'success' : 'warning'"
          :loading="settleSubmitting"
          @click="handleSettleSubmit"
        >
          确认核销
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.bold {
  font-weight: 600;
}

.green {
  color: #16a34a;
}

.red {
  color: #dc2626;
}

.warn {
  color: #d97706;
}

.muted {
  color: #94a3b8;
}
</style>
