<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh, Search } from '@element-plus/icons-vue'
import { productionApi } from '@/api/production'
import { inventoryApi } from '@/api/inventory'
import { masterApi } from '@/api/master'
import type { InvItem } from '@/types/inventory'
import type { MdEquipment, MdProductionLine, MdWorkshop } from '@/types/master'
import type {
  ExceptionSeverity,
  ProdException,
  ProdProcessLog,
  ProdQcRecord,
  ProdWorkOrder,
  ProdWorkOrderMaterial,
  WorkOrderDetailVO,
  WorkOrderStatus
} from '@/types/production'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const route = useRoute()

const loading = ref(false)
const tableData = ref<ProdWorkOrder[]>([])
const total = ref(0)

const allItems = ref<InvItem[]>([])
const workshops = ref<MdWorkshop[]>([])
const releaseLines = ref<MdProductionLine[]>([])
const releaseEquipments = ref<MdEquipment[]>([])

const itemMap = computed(() => {
  const map = new Map<number, InvItem>()
  allItems.value.forEach((i) => map.set(i.id, i))
  return map
})

const statusOptions: { value: WorkOrderStatus; label: string }[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'RELEASED', label: '已下发' },
  { value: 'IN_PROGRESS', label: '生产中' },
  { value: 'PAUSED', label: '异常暂停' },
  { value: 'QC_PENDING', label: '待质检' },
  { value: 'COMPLETED', label: '已完工' },
  { value: 'CANCELLED', label: '已取消' }
]

const query = reactive<{
  planId: number | undefined
  status: WorkOrderStatus | ''
  keyword: string
  pageNum: number
  pageSize: number
}>({
  planId: route.query.planId ? Number(route.query.planId) : undefined,
  status: '',
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

// 详情抽屉
const detailVisible = ref(false)
const detailLoading = ref(false)
const detailTab = ref('materials')
const currentDetail = ref<WorkOrderDetailVO | null>(null)

// 下发绑定车间/产线/设备弹窗
const releaseVisible = ref(false)
const actionLoading = ref(false)
const activeWo = ref<ProdWorkOrder | null>(null)
const releaseForm = reactive<{
  workshopId: number | undefined
  lineId: number | undefined
  equipmentId: number | undefined
}>({
  workshopId: undefined,
  lineId: undefined,
  equipmentId: undefined
})

// 过程报工弹窗
const logVisible = ref(false)
const logForm = reactive({ stageName: '', outputQty: 1, remark: '' })

// 异常登记弹窗
const excVisible = ref(false)
const excForm = reactive<{
  equipmentId: number | undefined
  severity: ExceptionSeverity
  exceptionType: string
  description: string
  pauseWorkOrder: boolean
}>({
  equipmentId: undefined,
  severity: 'WARN',
  exceptionType: '',
  description: '',
  pauseWorkOrder: true
})

// 质检入库弹窗
const qcVisible = ref(false)
const qcForm = reactive({
  inspectedQty: 0,
  qualifiedQty: 0,
  scrapQty: 0,
  defectReason: ''
})

async function fetchWorkOrders() {
  loading.value = true
  try {
    const res = await productionApi.getWorkOrders({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      planId: query.planId,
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
  fetchWorkOrders()
}

function handleReset() {
  query.planId = undefined
  query.status = ''
  query.keyword = ''
  query.pageNum = 1
  fetchWorkOrders()
}

async function openDetail(row: ProdWorkOrder, tab = 'materials') {
  detailTab.value = tab
  detailVisible.value = true
  detailLoading.value = true
  try {
    currentDetail.value = await productionApi.getWorkOrderDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function openRelease(row: ProdWorkOrder) {
  activeWo.value = row
  releaseForm.workshopId = row.workshopId ?? undefined
  releaseForm.lineId = row.lineId ?? undefined
  releaseForm.equipmentId = row.equipmentId ?? undefined
  releaseLines.value = []
  releaseEquipments.value = []
  releaseVisible.value = true
}

async function handleWorkshopChange(wsId?: number) {
  releaseForm.lineId = undefined
  releaseForm.equipmentId = undefined
  releaseEquipments.value = []
  releaseLines.value = wsId ? await masterApi.getProductionLineOptions(wsId) : []
}

async function handleLineChange(lineId?: number) {
  releaseForm.equipmentId = undefined
  if (releaseForm.workshopId && lineId) {
    const res = await masterApi.getEquipments({
      pageNum: 1,
      pageSize: 100,
      workshopId: releaseForm.workshopId,
      lineId
    })
    releaseEquipments.value = res.records
  } else {
    releaseEquipments.value = []
  }
}

async function submitRelease() {
  if (!activeWo.value) return
  actionLoading.value = true
  try {
    await productionApi.releaseWorkOrder(activeWo.value.id, {
      workshopId: releaseForm.workshopId ?? null,
      lineId: releaseForm.lineId ?? null,
      equipmentId: releaseForm.equipmentId ?? null
    })
    ElMessage.success('工单已下发')
    releaseVisible.value = false
    fetchWorkOrders()
  } finally {
    actionLoading.value = false
  }
}

async function handleStart(row: ProdWorkOrder) {
  try {
    await ElMessageBox.confirm(
      `确认对工单「${row.woNo}」执行领料开工吗？系统将按应领清单扣减直接子料库存（半成品不足时需先完工子工单）。`,
      '领料开工确认',
      { type: 'warning' }
    )
    await productionApi.startWorkOrder(row.id)
    ElMessage.success('领料开工成功')
    fetchWorkOrders()
  } catch {
    // cancelled
  }
}

function openProcessLog(row: ProdWorkOrder) {
  activeWo.value = row
  logForm.stageName = ''
  logForm.outputQty = Number(row.planQty)
  logForm.remark = ''
  logVisible.value = true
}

async function submitProcessLog() {
  if (!activeWo.value || !logForm.stageName.trim()) {
    ElMessage.warning('请填写工序名称')
    return
  }
  actionLoading.value = true
  try {
    await productionApi.addProcessLog(activeWo.value.id, {
      stageName: logForm.stageName.trim(),
      outputQty: logForm.outputQty,
      remark: logForm.remark.trim() || undefined
    })
    ElMessage.success('过程报工已记录')
    logVisible.value = false
    if (detailVisible.value && currentDetail.value?.workOrder.id === activeWo.value.id) {
      openDetail(activeWo.value, 'logs')
    }
  } finally {
    actionLoading.value = false
  }
}

function openException(row: ProdWorkOrder) {
  activeWo.value = row
  excForm.equipmentId = row.equipmentId ?? undefined
  excForm.severity = 'WARN'
  excForm.exceptionType = ''
  excForm.description = ''
  excForm.pauseWorkOrder = true
  excVisible.value = true
}

async function submitException() {
  if (!activeWo.value || !excForm.exceptionType.trim() || !excForm.description.trim()) {
    ElMessage.warning('请填写异常类型与异常描述')
    return
  }
  actionLoading.value = true
  try {
    await productionApi.reportException(activeWo.value.id, {
      equipmentId: excForm.equipmentId ?? null,
      severity: excForm.severity,
      exceptionType: excForm.exceptionType.trim(),
      description: excForm.description.trim(),
      pauseWorkOrder: excForm.pauseWorkOrder
    })
    ElMessage.success('生产异常已登记')
    excVisible.value = false
    fetchWorkOrders()
  } finally {
    actionLoading.value = false
  }
}

async function handleResolveException(wo: ProdWorkOrder, exc: ProdException) {
  try {
    const { value } = await ElMessageBox.prompt(
      `请输入解除异常「${exc.exceptionType}」的处理说明（无其他未闭环异常时工单将自动恢复生产）`,
      '解除生产异常',
      { inputPlaceholder: '例如：已更换温控传感器并复检正常' }
    )
    await productionApi.resolveException(wo.id, exc.id, value?.trim() || undefined)
    ElMessage.success('异常已解除')
    await Promise.all([fetchWorkOrders(), openDetail(wo, 'exceptions')])
  } catch {
    // cancelled
  }
}

async function handleComplete(row: ProdWorkOrder) {
  try {
    await ElMessageBox.confirm(`确认工单「${row.woNo}」完工报工并转入待质检状态吗？`, '完工报工', {
      type: 'info'
    })
    await productionApi.completeWorkOrder(row.id)
    ElMessage.success('已完工报工，等待质检')
    fetchWorkOrders()
  } catch {
    // cancelled
  }
}

function openQc(row: ProdWorkOrder) {
  activeWo.value = row
  qcForm.inspectedQty = Number(row.planQty)
  qcForm.qualifiedQty = Number(row.planQty)
  qcForm.scrapQty = 0
  qcForm.defectReason = ''
  qcVisible.value = true
}

function syncScrapQty() {
  qcForm.scrapQty = Math.max(0, Number((qcForm.inspectedQty - qcForm.qualifiedQty).toFixed(4)))
}

async function submitQc() {
  if (!activeWo.value) return
  if (Math.abs(qcForm.qualifiedQty + qcForm.scrapQty - qcForm.inspectedQty) > 0.0001) {
    ElMessage.warning('合格数 + 报废数 必须等于送检总数')
    return
  }
  actionLoading.value = true
  try {
    await productionApi.submitQc(activeWo.value.id, {
      inspectedQty: qcForm.inspectedQty,
      qualifiedQty: qcForm.qualifiedQty,
      scrapQty: qcForm.scrapQty,
      defectReason: qcForm.defectReason.trim() || undefined
    })
    ElMessage.success('质检完成，合格品已自动入库')
    qcVisible.value = false
    fetchWorkOrders()
  } finally {
    actionLoading.value = false
  }
}

async function handleCancel(row: ProdWorkOrder) {
  try {
    await ElMessageBox.confirm(`确认取消工单「${row.woNo}」吗？`, '取消确认', { type: 'warning' })
    await productionApi.cancelWorkOrder(row.id)
    ElMessage.success('工单已取消')
    fetchWorkOrders()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  const [items, ws] = await Promise.all([
    inventoryApi.getItemOptions(),
    masterApi.getWorkshopOptions().catch(() => [] as MdWorkshop[])
  ])
  allItems.value = items
  workshops.value = ws
  await fetchWorkOrders()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="生产工单与质检入库"
      subtitle="完整覆盖父子工单下发、领料开工、过程报工、异常暂停/恢复、完工报工与质检合格入库"
    />

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-input-number
              v-model="query.planId"
              :min="1"
              placeholder="按计划 ID 筛选"
              :controls="false"
              style="width: 150px"
            />
          </el-form-item>
          <el-form-item>
            <el-select
              v-model="query.status"
              placeholder="工单状态"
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
              placeholder="搜索工单号"
              clearable
              style="width: 190px"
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
        <el-table-column prop="woNo" label="工单号" min-width="175">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as ProdWorkOrder).woNo }}</span>
            <el-tag
              v-if="(row as ProdWorkOrder).parentWoId"
              size="small"
              type="warning"
              effect="plain"
              style="margin-left: 6px"
            >
              子工单
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="目标产品" min-width="175" show-overflow-tooltip>
          <template #default="{ row }">
            {{ itemMap.get((row as ProdWorkOrder).productItemId)?.itemName || `#${(row as ProdWorkOrder).productItemId}` }}
          </template>
        </el-table-column>
        <el-table-column label="计划数" width="90" align="right">
          <template #default="{ row }">
            <span class="mono-text bold">{{ Number((row as ProdWorkOrder).planQty) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="合格 / 报废" width="115" align="right">
          <template #default="{ row }">
            <span class="mono-text green">{{ Number((row as ProdWorkOrder).qualifiedQty ?? 0) }}</span>
            /
            <span class="mono-text red">{{ Number((row as ProdWorkOrder).scrapQty ?? 0) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as ProdWorkOrder).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="168" />
        <el-table-column label="操作" width="320" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row as ProdWorkOrder)">
              详情
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'DRAFT'"
              v-perm="'production:wo:execute'"
              link
              type="primary"
              size="small"
              @click="openRelease(row as ProdWorkOrder)"
            >
              下发
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'RELEASED'"
              v-perm="'production:wo:execute'"
              link
              type="success"
              size="small"
              @click="handleStart(row as ProdWorkOrder)"
            >
              领料开工
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'IN_PROGRESS'"
              v-perm="'production:wo:execute'"
              link
              type="primary"
              size="small"
              @click="openProcessLog(row as ProdWorkOrder)"
            >
              报工
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'IN_PROGRESS'"
              v-perm="'production:wo:execute'"
              link
              type="danger"
              size="small"
              @click="openException(row as ProdWorkOrder)"
            >
              异常
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'PAUSED'"
              v-perm="'production:wo:execute'"
              link
              type="warning"
              size="small"
              @click="openDetail(row as ProdWorkOrder, 'exceptions')"
            >
              处理异常
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'IN_PROGRESS'"
              v-perm="'production:wo:execute'"
              link
              type="success"
              size="small"
              @click="handleComplete(row as ProdWorkOrder)"
            >
              完工
            </el-button>
            <el-button
              v-if="(row as ProdWorkOrder).status === 'QC_PENDING'"
              v-perm="'production:wo:qc'"
              link
              type="success"
              size="small"
              @click="openQc(row as ProdWorkOrder)"
            >
              质检入库
            </el-button>
            <el-button
              v-if="['DRAFT', 'RELEASED'].includes((row as ProdWorkOrder).status)"
              v-perm="'production:wo:execute'"
              link
              type="info"
              size="small"
              @click="handleCancel(row as ProdWorkOrder)"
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
          @current-change="fetchWorkOrders"
          @size-change="fetchWorkOrders"
        />
      </div>
    </div>

    <!-- 下发绑定资源弹窗 -->
    <el-dialog v-model="releaseVisible" :title="`下发工单 - ${activeWo?.woNo || ''}`" width="480px" destroy-on-close>
      <el-form label-width="85px">
        <el-form-item label="绑定车间">
          <el-select v-model="releaseForm.workshopId" placeholder="可选" clearable filterable style="width: 100%" @change="handleWorkshopChange">
            <el-option v-for="w in workshops" :key="w.id" :label="w.workshopName" :value="w.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="绑定产线">
          <el-select v-model="releaseForm.lineId" placeholder="可选" clearable filterable style="width: 100%" @change="handleLineChange">
            <el-option v-for="l in releaseLines" :key="l.id" :label="l.lineName" :value="l.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="绑定设备">
          <el-select v-model="releaseForm.equipmentId" placeholder="可选" clearable filterable style="width: 100%">
            <el-option v-for="e in releaseEquipments" :key="e.id" :label="`${e.deviceName} (${e.deviceCode})`" :value="e.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="releaseVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="submitRelease">确认下发</el-button>
      </template>
    </el-dialog>

    <!-- 过程报工弹窗 -->
    <el-dialog v-model="logVisible" :title="`过程报工 - ${activeWo?.woNo || ''}`" width="460px" destroy-on-close>
      <el-form label-width="85px">
        <el-form-item label="工序名称" required>
          <el-input v-model="logForm.stageName" placeholder="例如：绕线装配 / 精加工" />
        </el-form-item>
        <el-form-item label="产出数量" required>
          <el-input-number v-model="logForm.outputQty" :min="0.0001" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="logForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="logVisible = false">取消</el-button>
        <el-button type="primary" :loading="actionLoading" @click="submitProcessLog">提交报工</el-button>
      </template>
    </el-dialog>

    <!-- 异常登记弹窗 -->
    <el-dialog v-model="excVisible" :title="`登记生产异常 - ${activeWo?.woNo || ''}`" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="严重级别" required>
          <el-select v-model="excForm.severity" style="width: 100%">
            <el-option label="提示 (INFO)" value="INFO" />
            <el-option label="告警 (WARN)" value="WARN" />
            <el-option label="严重 (CRITICAL · 自动暂停)" value="CRITICAL" />
          </el-select>
        </el-form-item>
        <el-form-item label="异常类型" required>
          <el-input v-model="excForm.exceptionType" placeholder="例如：OVERHEAT / MATERIAL_DEFECT" />
        </el-form-item>
        <el-form-item label="异常描述" required>
          <el-input v-model="excForm.description" type="textarea" :rows="3" placeholder="详细描述现场异常情况" />
        </el-form-item>
        <el-form-item label="暂停工单">
          <el-switch v-model="excForm.pauseWorkOrder" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="excVisible = false">取消</el-button>
        <el-button type="danger" :loading="actionLoading" @click="submitException">确认登记</el-button>
      </template>
    </el-dialog>

    <!-- 质检入库弹窗 -->
    <el-dialog v-model="qcVisible" :title="`质检入库 - ${activeWo?.woNo || ''}`" width="480px" destroy-on-close>
      <el-form label-width="90px">
        <el-form-item label="送检总数" required>
          <el-input-number v-model="qcForm.inspectedQty" :min="0.0001" :precision="2" style="width: 100%" @change="syncScrapQty" />
        </el-form-item>
        <el-form-item label="合格入库数" required>
          <el-input-number v-model="qcForm.qualifiedQty" :min="0" :max="qcForm.inspectedQty" :precision="2" style="width: 100%" @change="syncScrapQty" />
        </el-form-item>
        <el-form-item label="报废数">
          <el-input-number v-model="qcForm.scrapQty" :min="0" :precision="2" style="width: 100%" />
        </el-form-item>
        <el-form-item label="不良原因">
          <el-input v-model="qcForm.defectReason" placeholder="如有报废可填写原因" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="qcVisible = false">取消</el-button>
        <el-button type="success" :loading="actionLoading" @click="submitQc">确认质检入库</el-button>
      </template>
    </el-dialog>

    <!-- 工单全量详情抽屉 -->
    <el-drawer v-model="detailVisible" title="生产工单详情" size="720px">
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="工单号">
              <span class="mono-text">{{ currentDetail.workOrder.woNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="currentDetail.workOrder.status" />
            </el-descriptions-item>
            <el-descriptions-item label="目标产品">
              {{ itemMap.get(currentDetail.workOrder.productItemId)?.itemName || `#${currentDetail.workOrder.productItemId}` }}
            </el-descriptions-item>
            <el-descriptions-item label="计划 / 合格 / 报废">
              <span class="mono-text">
                {{ currentDetail.workOrder.planQty }} /
                {{ currentDetail.workOrder.qualifiedQty }} /
                {{ currentDetail.workOrder.scrapQty }}
              </span>
            </el-descriptions-item>
          </el-descriptions>

          <el-tabs v-model="detailTab">
            <el-tab-pane :label="`应领物料 (${currentDetail.materials.length})`" name="materials">
              <el-table :data="currentDetail.materials" border size="small">
                <el-table-column label="子物料" min-width="200">
                  <template #default="{ row }">
                    {{ itemMap.get((row as ProdWorkOrderMaterial).materialItemId)?.itemName || `#${(row as ProdWorkOrderMaterial).materialItemId}` }}
                  </template>
                </el-table-column>
                <el-table-column prop="requiredQty" label="应领数" width="95" align="right" />
                <el-table-column prop="pickedQty" label="已领数" width="95" align="right" />
              </el-table>
            </el-tab-pane>

            <el-tab-pane :label="`过程报工 (${currentDetail.processLogs.length})`" name="logs">
              <el-table :data="currentDetail.processLogs" border size="small">
                <el-table-column prop="stageName" label="工序" min-width="130" />
                <el-table-column prop="outputQty" label="产出数" width="90" align="right" />
                <el-table-column prop="remark" label="备注" min-width="140" />
                <el-table-column label="时间" width="160">
                  <template #default="{ row }">
                    {{ (row as ProdProcessLog).loggedAt || (row as ProdProcessLog).createdAt }}
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane :label="`生产异常 (${currentDetail.exceptions.length})`" name="exceptions">
              <el-table :data="currentDetail.exceptions" border size="small">
                <el-table-column label="级别" width="80" align="center">
                  <template #default="{ row }">
                    <StatusTag :status="(row as ProdException).severity" />
                  </template>
                </el-table-column>
                <el-table-column prop="exceptionType" label="类型" width="120" />
                <el-table-column prop="description" label="描述" min-width="150" show-overflow-tooltip />
                <el-table-column label="状态" width="85" align="center">
                  <template #default="{ row }">
                    <StatusTag :status="(row as ProdException).status" />
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="90" align="center">
                  <template #default="{ row }">
                    <el-button
                      v-if="(row as ProdException).status === 'OPEN'"
                      v-perm="'production:wo:execute'"
                      link
                      type="success"
                      size="small"
                      @click="handleResolveException(currentDetail!.workOrder, row as ProdException)"
                    >
                      解除异常
                    </el-button>
                    <span v-else style="color: #94a3b8">-</span>
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>

            <el-tab-pane :label="`质检记录 (${currentDetail.qcRecords.length})`" name="qc">
              <el-table :data="currentDetail.qcRecords" border size="small">
                <el-table-column prop="qcNo" label="质检单号" min-width="150" />
                <el-table-column prop="inspectedQty" label="送检" width="80" align="right" />
                <el-table-column prop="qualifiedQty" label="合格" width="80" align="right" />
                <el-table-column prop="scrapQty" label="报废" width="80" align="right" />
                <el-table-column prop="defectReason" label="不良原因" min-width="120" />
                <el-table-column label="质检时间" width="155">
                  <template #default="{ row }">
                    {{ (row as ProdQcRecord).inspectedAt || (row as ProdQcRecord).createdAt }}
                  </template>
                </el-table-column>
              </el-table>
            </el-tab-pane>
          </el-tabs>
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

.red {
  color: #dc2626;
}
</style>
