<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { financeApi } from '@/api/finance'
import type { FinPaymentRecord, PaymentDirection, PaymentMethod } from '@/types/finance'
import PageHeader from '@/components/PageHeader.vue'

const loading = ref(false)
const tableData = ref<FinPaymentRecord[]>([])
const total = ref(0)

const query = reactive<{
  direction: PaymentDirection | ''
  refType: 'AR' | 'AP' | ''
  refId: number | undefined
  pageNum: number
  pageSize: number
}>({
  direction: '',
  refType: '',
  refId: undefined,
  pageNum: 1,
  pageSize: 20
})

const methodLabel: Record<PaymentMethod, string> = {
  BANK_TRANSFER: '银行转账',
  ALIPAY: '支付宝',
  WECHAT: '微信支付',
  CASH: '现金'
}

async function fetchPayments() {
  loading.value = true
  try {
    const res = await financeApi.getPayments({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      direction: query.direction || undefined,
      refType: query.refType || undefined,
      refId: query.refId
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchPayments()
}

function handleReset() {
  query.direction = ''
  query.refType = ''
  query.refId = undefined
  query.pageNum = 1
  fetchPayments()
}

onMounted(fetchPayments)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="收付款核销流水"
      subtitle="完整记录所有应收回款与应付付款核销资金流水"
    />

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select v-model="query.direction" placeholder="资金方向" clearable style="width: 135px" @change="handleSearch">
              <el-option label="收款 (RECEIPT)" value="RECEIPT" />
              <el-option label="付款 (PAYMENT)" value="PAYMENT" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.refType" placeholder="单据类型" clearable style="width: 130px" @change="handleSearch">
              <el-option label="应收单 (AR)" value="AR" />
              <el-option label="应付单 (AP)" value="AP" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input-number v-model="query.refId" :min="1" :controls="false" placeholder="关联单据 ID" style="width: 150px" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="paymentNo" label="核销流水号" min-width="170">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as FinPaymentRecord).paymentNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="方向" width="95" align="center">
          <template #default="{ row }">
            <el-tag
              :type="(row as FinPaymentRecord).direction === 'RECEIPT' ? 'success' : 'warning'"
              size="small"
              effect="light"
            >
              {{ (row as FinPaymentRecord).direction === 'RECEIPT' ? '收款' : '付款' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="关联单据" width="140">
          <template #default="{ row }">
            <span class="mono-text">
              {{ (row as FinPaymentRecord).refType }} #{{ (row as FinPaymentRecord).refId }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="核销金额" width="135" align="right">
          <template #default="{ row }">
            <span
              class="mono-text bold"
              :class="(row as FinPaymentRecord).direction === 'RECEIPT' ? 'green' : 'warn'"
            >
              {{ (row as FinPaymentRecord).direction === 'RECEIPT' ? '+' : '-' }}¥{{ Number((row as FinPaymentRecord).amount).toFixed(2) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="支付方式" width="110" align="center">
          <template #default="{ row }">
            {{ methodLabel[(row as FinPaymentRecord).paymentMethod] || (row as FinPaymentRecord).paymentMethod }}
          </template>
        </el-table-column>
        <el-table-column prop="paidAt" label="核销时间" width="170" />
        <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
      </el-table>

      <div class="nexus-pagination">
        <el-pagination
          v-model:current-page="query.pageNum"
          v-model:page-size="query.pageSize"
          :total="total"
          :page-sizes="[10, 20, 50, 100]"
          layout="total, sizes, prev, pager, next"
          @current-change="fetchPayments"
          @size-change="fetchPayments"
        />
      </div>
    </div>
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
