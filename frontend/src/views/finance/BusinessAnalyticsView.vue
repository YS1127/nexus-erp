<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { Refresh } from '@element-plus/icons-vue'
import { financeApi } from '@/api/finance'
import type {
  ProductRankingVO,
  ReceivableAgingVO,
  RegionDistributionVO,
  ReportGranularity,
  ReportOverviewVO,
  ReportTrendPointVO
} from '@/types/finance'
import PageHeader from '@/components/PageHeader.vue'

const loading = ref(false)
const dateRange = ref<[string, string] | null>(null)
const granularity = ref<ReportGranularity>('MONTH')

const overview = ref<ReportOverviewVO | null>(null)
const trends = ref<ReportTrendPointVO[]>([])
const productRanking = ref<ProductRankingVO[]>([])
const regionDist = ref<RegionDistributionVO[]>([])
const aging = ref<ReceivableAgingVO | null>(null)

const trendChartRef = ref<HTMLDivElement | null>(null)
const productChartRef = ref<HTMLDivElement | null>(null)
const regionChartRef = ref<HTMLDivElement | null>(null)
const agingChartRef = ref<HTMLDivElement | null>(null)

let trendChart: echarts.ECharts | null = null
let productChart: echarts.ECharts | null = null
let regionChart: echarts.ECharts | null = null
let agingChart: echarts.ECharts | null = null

const granularityOptions: { value: ReportGranularity; label: string }[] = [
  { value: 'DAY', label: '日' },
  { value: 'WEEK', label: '周' },
  { value: 'MONTH', label: '月' },
  { value: 'QUARTER', label: '季' },
  { value: 'YEAR', label: '年' }
]

function fmtMoney(v?: number): string {
  return `¥${Number(v ?? 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

function renderCharts() {
  // 1. 趋势图
  if (trendChartRef.value) {
    trendChart = trendChart || echarts.init(trendChartRef.value)
    trendChart.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['销售收入', '采购成本', '毛利'], top: 0 },
      grid: { left: 56, right: 20, top: 36, bottom: 28 },
      xAxis: { type: 'category', data: trends.value.map((t) => t.period) },
      yAxis: { type: 'value' },
      series: [
        {
          name: '销售收入',
          type: 'bar',
          data: trends.value.map((t) => Number(t.salesRevenue)),
          itemStyle: { color: '#2563eb', borderRadius: [4, 4, 0, 0] }
        },
        {
          name: '采购成本',
          type: 'bar',
          data: trends.value.map((t) => Number(t.procurementCost)),
          itemStyle: { color: '#f59e0b', borderRadius: [4, 4, 0, 0] }
        },
        {
          name: '毛利',
          type: 'line',
          smooth: true,
          data: trends.value.map((t) => Number(t.grossProfit)),
          itemStyle: { color: '#16a34a' }
        }
      ]
    })
  }

  // 2. 产品毛利排行
  if (productChartRef.value) {
    productChart = productChart || echarts.init(productChartRef.value)
    const top = [...productRanking.value].reverse()
    productChart.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      legend: { data: ['销售额', '毛利'], top: 0 },
      grid: { left: 110, right: 20, top: 34, bottom: 24 },
      xAxis: { type: 'value' },
      yAxis: { type: 'category', data: top.map((p) => p.itemName) },
      series: [
        {
          name: '销售额',
          type: 'bar',
          data: top.map((p) => Number(p.salesRevenue)),
          itemStyle: { color: '#3b82f6' }
        },
        {
          name: '毛利',
          type: 'bar',
          data: top.map((p) => Number(p.grossProfit)),
          itemStyle: { color: '#10b981' }
        }
      ]
    })
  }

  // 3. 地区销售分布
  if (regionChartRef.value) {
    regionChart = regionChart || echarts.init(regionChartRef.value)
    regionChart.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
      legend: { bottom: 0 },
      series: [
        {
          name: '地区销售额',
          type: 'pie',
          radius: ['42%', '68%'],
          center: ['50%', '45%'],
          data: regionDist.value.map((r) => ({
            name: r.region || '未分区',
            value: Number(r.salesRevenue)
          }))
        }
      ]
    })
  }

  // 4. 应收账龄分布
  if (agingChartRef.value && aging.value) {
    agingChart = agingChart || echarts.init(agingChartRef.value)
    agingChart.setOption({
      tooltip: { trigger: 'axis' },
      grid: { left: 56, right: 20, top: 24, bottom: 28 },
      xAxis: {
        type: 'category',
        data: ['未逾期', '逾期 0-30天', '逾期 31-60天', '逾期 60+天']
      },
      yAxis: { type: 'value' },
      series: [
        {
          name: '未收余额',
          type: 'bar',
          barWidth: 42,
          data: [
            { value: Number(aging.value.notOverdueAmount), itemStyle: { color: '#16a34a' } },
            { value: Number(aging.value.overdue0To30Days), itemStyle: { color: '#f59e0b' } },
            { value: Number(aging.value.overdue31To60Days), itemStyle: { color: '#f97316' } },
            { value: Number(aging.value.overdueOver60Days), itemStyle: { color: '#dc2626' } }
          ]
        }
      ]
    })
  }
}

async function fetchAll() {
  loading.value = true
  try {
    const range = dateRange.value
      ? { startDate: dateRange.value[0], endDate: dateRange.value[1] }
      : {}

    const [ov, tr, pr, rd, ag] = await Promise.all([
      financeApi.getReportOverview(range),
      financeApi.getReportTrends({ ...range, granularity: granularity.value }),
      financeApi.getProductRanking({ ...range, limit: 10 }),
      financeApi.getRegionDistribution(range),
      financeApi.getReceivableAging()
    ])

    overview.value = ov
    trends.value = tr
    productRanking.value = pr
    regionDist.value = rd
    aging.value = ag

    renderCharts()
  } finally {
    loading.value = false
  }
}

function handleResize() {
  trendChart?.resize()
  productChart?.resize()
  regionChart?.resize()
  agingChart?.resize()
}

onMounted(() => {
  window.addEventListener('resize', handleResize)
  fetchAll()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  trendChart?.dispose()
  productChart?.dispose()
  regionChart?.dispose()
  agingChart?.dispose()
})
</script>

<template>
  <div class="nexus-page" v-loading="loading">
    <PageHeader
      title="经营分析看板"
      subtitle="实时聚合采购成本、生产成本、销售净收入、毛利排行、地区分布与应收回款账龄"
    >
      <template #actions>
        <el-radio-group v-model="granularity" size="small" @change="fetchAll">
          <el-radio-button v-for="g in granularityOptions" :key="g.value" :value="g.value">
            {{ g.label }}
          </el-radio-button>
        </el-radio-group>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          size="small"
          style="width: 240px"
          @change="fetchAll"
        />
        <el-button type="primary" size="small" :icon="Refresh" @click="fetchAll">刷新</el-button>
      </template>
    </PageHeader>

    <el-row :gutter="14">
      <el-col :xs="12" :sm="8" :lg="4">
        <div class="nexus-card kpi-card">
          <div class="kpi-label">净销售收入</div>
          <div class="kpi-value primary">{{ fmtMoney(overview?.netSalesRevenue) }}</div>
          <div class="kpi-sub">退货扣减：{{ fmtMoney(overview?.salesReturnAmount) }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :lg="4">
        <div class="nexus-card kpi-card">
          <div class="kpi-label">销售毛利</div>
          <div class="kpi-value green">{{ fmtMoney(overview?.grossProfit) }}</div>
          <div class="kpi-sub">毛利率：{{ Number(overview?.grossMarginPct ?? 0).toFixed(2) }}%</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :lg="4">
        <div class="nexus-card kpi-card">
          <div class="kpi-label">采购入库成本</div>
          <div class="kpi-value">{{ fmtMoney(overview?.procurementCost) }}</div>
          <div class="kpi-sub">销售标准成本：{{ fmtMoney(overview?.salesCost) }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :lg="4">
        <div class="nexus-card kpi-card">
          <div class="kpi-label">生产标准成本</div>
          <div class="kpi-value">{{ fmtMoney(overview?.productionStandardCost) }}</div>
          <div class="kpi-sub">实际领料：{{ fmtMoney(overview?.productionActualMaterialCost) }}</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :lg="4">
        <div class="nexus-card kpi-card">
          <div class="kpi-label">未收应收账款</div>
          <div class="kpi-value warn">{{ fmtMoney(overview?.arTotalUnpaid) }}</div>
          <div class="kpi-sub">平均回款：{{ Number(overview?.avgCollectionDays ?? 0).toFixed(1) }} 天</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="8" :lg="4">
        <div class="nexus-card kpi-card">
          <div class="kpi-label">未付应付账款</div>
          <div class="kpi-value">{{ fmtMoney(overview?.apTotalUnpaid) }}</div>
          <div class="kpi-sub">供应商待结余额</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="14">
        <div class="nexus-card">
          <div class="chart-title">销售收入 / 采购成本 / 毛利趋势</div>
          <div ref="trendChartRef" class="chart-box" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="10">
        <div class="nexus-card">
          <div class="chart-title">地区销售分布</div>
          <div ref="regionChartRef" class="chart-box" />
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="13">
        <div class="nexus-card">
          <div class="chart-title">产品销售额与毛利排行 Top 10</div>
          <div ref="productChartRef" class="chart-box" />
        </div>
      </el-col>
      <el-col :xs="24" :lg="11">
        <div class="nexus-card">
          <div class="chart-title">
            应收账款账龄分布（平均回款 {{ Number(aging?.avgCollectionDays ?? 0).toFixed(1) }} 天）
          </div>
          <div ref="agingChartRef" class="chart-box" />
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<style scoped>
.kpi-card {
  padding: 14px 16px;
}

.kpi-label {
  font-size: 12.5px;
  color: var(--nexus-text-secondary);
}

.kpi-value {
  margin-top: 6px;
  font-size: 19px;
  font-weight: 700;
  color: var(--nexus-text);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.kpi-value.primary {
  color: #2563eb;
}

.kpi-value.green {
  color: #16a34a;
}

.kpi-value.warn {
  color: #d97706;
}

.kpi-sub {
  margin-top: 6px;
  font-size: 11.5px;
  color: #94a3b8;
}

.chart-title {
  font-size: 14.5px;
  font-weight: 600;
  margin-bottom: 12px;
  color: var(--nexus-text);
}

.chart-box {
  width: 100%;
  height: 300px;
}
</style>
