<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { useAuthStore } from '@/stores/auth'
import { systemApi } from '@/api/system'
import { masterApi } from '@/api/master'
import { IS_MOCK_ENABLED } from '@/api/http'
import PageHeader from '@/components/PageHeader.vue'
import DataScopeTag from '@/components/DataScopeTag.vue'

const router = useRouter()
const authStore = useAuthStore()

const stats = ref({
  users: 0,
  roles: 0,
  workshops: 0,
  equipments: 0
})

const chartRef = ref<HTMLDivElement | null>(null)
let chartInstance: echarts.ECharts | null = null

const milestones = [
  { code: 'M1', name: '工程骨架与安全底座', status: 'done', desc: '登录/租户/RBAC/部门/用户/角色/操作日志已对接' },
  { code: 'M2', name: '主数据与库存引擎', status: 'in_progress', desc: '车间/产线/设备已对接，后续接入物料与库存' },
  { code: 'M3', name: '多层 BOM、MRP 与采购', status: 'pending', desc: 'BOM 树、计划审批、MRP 展开与采购入库' },
  { code: 'M4', name: '生产工单、异常与质检', status: 'pending', desc: '父子工单执行、异常暂停恢复、质检入库' },
  { code: 'M5', name: '销售、财务与经营报表', status: 'pending', desc: '销售发货、应收应付核销、ECharts 经营看板' },
  { code: 'M6', name: '跨系统集成与全链路验收', status: 'pending', desc: 'Outbox/Inbox 监控、IoT/Mall 联调验收' }
]

function initChart() {
  if (!chartRef.value) return
  chartInstance = echarts.init(chartRef.value)
  chartInstance.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 36, right: 20, top: 24, bottom: 28 },
    xAxis: {
      type: 'category',
      data: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'],
      axisLine: { lineStyle: { color: '#cbd5e1' } }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#f1f5f9' } }
    },
    series: [
      {
        name: '系统操作次数',
        type: 'line',
        smooth: true,
        data: [18, 26, 31, 24, 42, 19, 28],
        itemStyle: { color: '#2563eb' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(37, 99, 235, 0.25)' },
            { offset: 1, color: 'rgba(37, 99, 235, 0.02)' }
          ])
        }
      }
    ]
  })
}

function handleResize() {
  chartInstance?.resize()
}

onMounted(async () => {
  initChart()
  window.addEventListener('resize', handleResize)

  const tasks: Promise<void>[] = []
  if (authStore.hasPerm('system:user:view')) {
    tasks.push(
      systemApi.getUsers({ pageNum: 1, pageSize: 1 }).then((r) => {
        stats.value.users = r.total
      })
    )
  }
  if (authStore.hasPerm('system:role:view')) {
    tasks.push(
      systemApi.getRoles().then((r) => {
        stats.value.roles = r.length
      })
    )
  }
  if (authStore.hasPerm('master:workshop:view')) {
    tasks.push(
      masterApi.getWorkshops({ pageNum: 1, pageSize: 1 }).then((r) => {
        stats.value.workshops = r.total
      })
    )
  }
  if (authStore.hasPerm('master:equipment:view')) {
    tasks.push(
      masterApi.getEquipments({ pageNum: 1, pageSize: 1 }).then((r) => {
        stats.value.equipments = r.total
      })
    )
  }
  await Promise.allSettled(tasks)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chartInstance?.dispose()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      :title="`你好，${authStore.user?.realName || ''}`"
      :subtitle="`当前租户：${authStore.tenantName}${authStore.tenantCode ? `（${authStore.tenantCode}）` : ''} · 用户 ID：${authStore.user?.userId ?? '-'}`"
    >
      <template #actions>
        <DataScopeTag v-if="authStore.user?.dataScope" :scope="authStore.user.dataScope" />
        <el-tag :type="IS_MOCK_ENABLED ? 'warning' : 'success'" effect="light">
          {{ IS_MOCK_ENABLED ? '数据源：本地 Mock' : '数据源：后端 API' }}
        </el-tag>
      </template>
    </PageHeader>

    <el-row :gutter="16">
      <el-col :xs="12" :sm="6">
        <div class="nexus-card stat-card" @click="router.push('/system/users')">
          <div class="stat-label">可见用户数</div>
          <div class="stat-value">{{ stats.users }}</div>
          <div class="stat-hint">受当前 DataScope 过滤</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="nexus-card stat-card" @click="router.push('/system/roles')">
          <div class="stat-label">租户角色数</div>
          <div class="stat-value">{{ stats.roles }}</div>
          <div class="stat-hint">RBAC + 数据范围</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="nexus-card stat-card" @click="router.push('/master/workshops')">
          <div class="stat-label">生产车间数</div>
          <div class="stat-value">{{ stats.workshops }}</div>
          <div class="stat-hint">工厂主数据</div>
        </div>
      </el-col>
      <el-col :xs="12" :sm="6">
        <div class="nexus-card stat-card" @click="router.push('/master/equipments')">
          <div class="stat-label">设备档案数</div>
          <div class="stat-value">{{ stats.equipments }}</div>
          <div class="stat-hint">支持状态实时维护</div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="16">
      <el-col :xs="24" :lg="14">
        <div class="nexus-card">
          <div class="card-title">近 7 日系统操作活跃趋势（ECharts 预览）</div>
          <div ref="chartRef" class="chart-container" />
        </div>
      </el-col>

      <el-col :xs="24" :lg="10">
        <div class="nexus-card">
          <div class="card-title">当前会话权限上下文</div>
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="租户 ID / 编码">
              <span class="mono-text">{{ authStore.user?.tenantId }} / {{ authStore.tenantCode || '-' }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="当前角色">
              <el-space wrap>
                <el-tag v-for="r in authStore.user?.roles" :key="r" size="small">
                  {{ r }}
                </el-tag>
              </el-space>
            </el-descriptions-item>
            <el-descriptions-item label="数据权限">
              <DataScopeTag v-if="authStore.user?.dataScope" :scope="authStore.user.dataScope" />
            </el-descriptions-item>
            <el-descriptions-item label="功能权限">
              <el-tag v-if="authStore.isAdmin" type="danger" size="small">
                ADMIN 全量权限
              </el-tag>
              <div v-else class="perm-tags">
                <el-tag
                  v-for="p in authStore.permissions"
                  :key="p"
                  size="small"
                  type="info"
                  effect="plain"
                  class="mono-text"
                >
                  {{ p }}
                </el-tag>
              </div>
            </el-descriptions-item>
          </el-descriptions>
        </div>
      </el-col>
    </el-row>

    <div class="nexus-card">
      <div class="card-title">Nexus ERP Phase 1 里程碑推进路线</div>
      <el-row :gutter="12">
        <el-col v-for="m in milestones" :key="m.code" :xs="24" :sm="12" :lg="8">
          <div
            class="milestone-item"
            :class="{ active: m.status === 'in_progress', done: m.status === 'done' }"
          >
            <div class="m-top">
              <span class="m-code mono-text">{{ m.code }}</span>
              <el-tag
                size="small"
                :type="m.status === 'done' ? 'success' : m.status === 'in_progress' ? 'primary' : 'info'"
                effect="light"
              >
                {{ m.status === 'done' ? '已对接' : m.status === 'in_progress' ? '进行中' : '待推进' }}
              </el-tag>
            </div>
            <div class="m-name">{{ m.name }}</div>
            <div class="m-desc">{{ m.desc }}</div>
          </div>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<style scoped>
.stat-card {
  cursor: pointer;
  transition: transform 0.15s, border-color 0.15s;
}

.stat-card:hover {
  transform: translateY(-2px);
  border-color: #93c5fd;
}

.stat-label {
  font-size: 13px;
  color: var(--nexus-text-secondary);
}

.stat-value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 700;
  color: var(--nexus-text);
}

.stat-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #94a3b8;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 14px;
  color: var(--nexus-text);
}

.chart-container {
  height: 250px;
  width: 100%;
}

.perm-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 110px;
  overflow-y: auto;
}

.milestone-item {
  border: 1px solid var(--nexus-border);
  border-radius: 8px;
  padding: 12px 14px;
  margin-bottom: 12px;
  background: #f8fafc;
}

.milestone-item.active {
  border-color: #3b82f6;
  background: #eff6ff;
}

.milestone-item.done {
  border-color: #86efac;
  background: #f0fdf4;
}

.m-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.m-code {
  font-weight: 700;
  color: #1d4ed8;
}

.m-name {
  font-size: 14px;
  font-weight: 600;
  color: var(--nexus-text);
}

.m-desc {
  margin-top: 4px;
  font-size: 12.5px;
  color: var(--nexus-text-secondary);
}
</style>
