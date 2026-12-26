<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { productionApi } from '@/api/production'
import { inventoryApi } from '@/api/inventory'
import type { InvItem } from '@/types/inventory'
import type {
  MrpResultVO,
  ProdPlan,
  ProdPlanDetailVO,
  ProdPlanItem,
  ProdPlanStatus
} from '@/types/production'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

interface PlanDraftLine {
  productItemId: number | undefined
  planQty: number
}

const router = useRouter()

const loading = ref(false)
const tableData = ref<ProdPlan[]>([])
const total = ref(0)
const allItems = ref<InvItem[]>([])

const itemMap = computed(() => {
  const map = new Map<number, InvItem>()
  allItems.value.forEach((i) => map.set(i.id, i))
  return map
})

const productItemOptions = computed(() =>
  allItems.value.filter((i) => i.itemType === 'FINISHED' || i.itemType === 'SEMI_FINISHED')
)

const statusOptions: { value: ProdPlanStatus; label: string }[] = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PENDING_APPROVAL', label: '待审批' },
  { value: 'APPROVED', label: '已审批' },
  { value: 'REJECTED', label: '已驳回' },
  { value: 'RELEASED', label: '已下发(MRP)' },
  { value: 'COMPLETED', label: '已完成' },
  { value: 'CANCELLED', label: '已取消' }
]

const query = reactive<{
  status: ProdPlanStatus | ''
  keyword: string
  pageNum: number
  pageSize: number
}>({
  status: '',
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

// 新建生产计划
const createVisible = ref(false)
const submitting = ref(false)
const planForm = reactive({
  startDate: '' as string | null,
  dueDate: '' as string | null,
  remark: ''
})
const draftLines = ref<PlanDraftLine[]>([])

// 详情抽屉
const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<ProdPlanDetailVO | null>(null)

// MRP 展开结果弹窗
const mrpVisible = ref(false)
const mrpResult = ref<MrpResultVO | null>(null)

const shortageRows = computed(() => {
  if (!mrpResult.value?.rawMaterialShortages) return []
  return Object.entries(mrpResult.value.rawMaterialShortages).map(([itemIdStr, qty]) => {
    const id = Number(itemIdStr)
    const item = itemMap.value.get(id)
    return {
      itemId: id,
      itemCode: item?.itemCode || `#${id}`,
      itemName: item?.itemName || `物料 #${id}`,
      unit: item?.unit || '',
      shortageQty: qty
    }
  })
})

async function fetchPlans() {
  loading.value = true
  try {
    const res = await productionApi.getPlans({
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

function handleSearch() {
  query.pageNum = 1
  fetchPlans()
}

function handleReset() {
  query.status = ''
  query.keyword = ''
  query.pageNum = 1
  fetchPlans()
}

function openCreate() {
  planForm.startDate = null
  planForm.dueDate = null
  planForm.remark = ''
  draftLines.value = [{ productItemId: productItemOptions.value[0]?.id, planQty: 100 }]
  createVisible.value = true
}

function addLine() {
  draftLines.value.push({ productItemId: undefined, planQty: 1 })
}

function removeLine(idx: number) {
  draftLines.value.splice(idx, 1)
}

async function handleCreatePlan() {
  const items = draftLines.value.filter(
    (l): l is { productItemId: number; planQty: number } =>
      Boolean(l.productItemId) && Number(l.planQty) > 0
  )
  if (items.length === 0) {
    ElMessage.warning('请至少添加一条有效的生产计划明细')
    return
  }

  submitting.value = true
  try {
    await productionApi.createPlan({
      salesOrderId: null,
      startDate: planForm.startDate || null,
      dueDate: planForm.dueDate || null,
      remark: planForm.remark.trim() || undefined,
      items
    })
    ElMessage.success('生产计划草稿创建成功')
    createVisible.value = false
    fetchPlans()
  } finally {
    submitting.value = false
  }
}

async function openDetail(row: ProdPlan) {
  detailVisible.value = true
  detailLoading.value = true
  try {
    currentDetail.value = await productionApi.getPlanDetail(row.id)
  } finally {
    detailLoading.value = false
  }
}

async function handleSubmit(row: ProdPlan) {
  await ElMessageBox.confirm(`确认提交生产计划「${row.planNo}」审批吗？`, '提交审批', { type: 'info' })
  await productionApi.submitPlan(row.id)
  ElMessage.success('已提交审批')
  fetchPlans()
}

async function handleApprove(row: ProdPlan) {
  await ElMessageBox.confirm(`确认审批通过生产计划「${row.planNo}」吗？`, '审批通过', { type: 'success' })
  await productionApi.approvePlan(row.id)
  ElMessage.success('生产计划已审批通过')
  fetchPlans()
}

async function handleReject(row: ProdPlan) {
  try {
    const { value } = await ElMessageBox.prompt(`请输入驳回生产计划「${row.planNo}」的原因（可选）`, '驳回计划')
    await productionApi.rejectPlan(row.id, value?.trim() || undefined)
    ElMessage.success('生产计划已驳回')
    fetchPlans()
  } catch {
    // cancelled
  }
}

async function handleReleaseMrp(row: ProdPlan) {
  try {
    await ElMessageBox.confirm(
      `确认下发生产计划「${row.planNo}」并执行多层 BOM MRP 递归展开？系统将自动计算净需求并生成主/子生产工单与原材料采购单草稿。`,
      '下发与 MRP 展开确认',
      { type: 'warning' }
    )
    const res = await productionApi.releasePlan(row.id)
    mrpResult.value = res
    mrpVisible.value = true
    ElMessage.success('MRP 展开完成')
    fetchPlans()
  } catch {
    // cancelled
  }
}

async function handleCancel(row: ProdPlan) {
  try {
    await ElMessageBox.confirm(`确认取消生产计划「${row.planNo}」吗？`, '取消确认', { type: 'warning' })
    await productionApi.cancelPlan(row.id)
    ElMessage.success('生产计划已取消')
    fetchPlans()
  } catch {
    // cancelled
  }
}

function goWorkOrders(planId: number) {
  mrpVisible.value = false
  router.push({ path: '/production/work-orders', query: { planId: String(planId) } })
}

function goPurchaseOrders() {
  mrpVisible.value = false
  router.push('/procurement/orders')
}

onMounted(async () => {
  const [items] = await Promise.all([inventoryApi.getItemOptions(), fetchPlans()])
  allItems.value = items
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="生产计划与 MRP 展开"
      subtitle="创建与审批生产计划，下发时基于多层级 BOM 自动递归展开净需求，生成父子生产工单与原材料采购单草稿"
    >
      <template #actions>
        <el-button
          v-perm="'production:plan:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建生产计划
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.status"
              placeholder="计划状态"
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
              placeholder="搜索计划单号 / 备注"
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
        <el-table-column prop="planNo" label="计划单号" min-width="165">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as ProdPlan).planNo }}</span>
          </template>
        </el-table-column>
        <el-table-column label="计划周期" width="205" align="center">
          <template #default="{ row }">
            <span class="mono-text">
              {{ (row as ProdPlan).startDate || '-' }} ~ {{ (row as ProdPlan).dueDate || '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="105" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as ProdPlan).status" />
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="创建时间" width="168" />
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row as ProdPlan)">
              详情
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED'].includes((row as ProdPlan).status)"
              v-perm="'production:plan:create'"
              link
              type="warning"
              size="small"
              @click="handleSubmit(row as ProdPlan)"
            >
              提交
            </el-button>
            <el-button
              v-if="(row as ProdPlan).status === 'PENDING_APPROVAL'"
              v-perm="'production:plan:approve'"
              link
              type="success"
              size="small"
              @click="handleApprove(row as ProdPlan)"
            >
              通过
            </el-button>
            <el-button
              v-if="(row as ProdPlan).status === 'PENDING_APPROVAL'"
              v-perm="'production:plan:approve'"
              link
              type="danger"
              size="small"
              @click="handleReject(row as ProdPlan)"
            >
              驳回
            </el-button>
            <el-button
              v-if="(row as ProdPlan).status === 'APPROVED'"
              v-perm="'production:plan:release'"
              link
              type="success"
              size="small"
              @click="handleReleaseMrp(row as ProdPlan)"
            >
              下发并MRP展开
            </el-button>
            <el-button
              v-if="['RELEASED', 'COMPLETED'].includes((row as ProdPlan).status)"
              link
              type="info"
              size="small"
              @click="goWorkOrders((row as ProdPlan).id)"
            >
              关联工单
            </el-button>
            <el-button
              v-if="['DRAFT', 'REJECTED', 'APPROVED'].includes((row as ProdPlan).status)"
              v-perm="'production:plan:create'"
              link
              type="info"
              size="small"
              @click="handleCancel(row as ProdPlan)"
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
          @current-change="fetchPlans"
          @size-change="fetchPlans"
        />
      </div>
    </div>

    <!-- 新建生产计划弹窗 -->
    <el-dialog v-model="createVisible" title="新建生产计划" width="700px" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="计划开工日">
              <el-date-picker v-model="planForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="计划完工日">
              <el-date-picker v-model="planForm.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="计划备注">
          <el-input v-model="planForm.remark" placeholder="例如：100 台工业水泵生产计划" />
        </el-form-item>
      </el-form>

      <div class="line-bar">
        <span>计划生产产品明细</span>
        <el-button type="primary" plain size="small" :icon="Plus" @click="addLine">添加产品行</el-button>
      </div>

      <el-table :data="draftLines" border size="small">
        <el-table-column label="成品 / 半成品" min-width="260">
          <template #default="{ row }">
            <el-select v-model="(row as PlanDraftLine).productItemId" placeholder="选择产品" filterable style="width: 100%">
              <el-option
                v-for="p in productItemOptions"
                :key="p.id"
                :label="`${p.itemName} (${p.itemCode})`"
                :value="p.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="计划数量" width="160">
          <template #default="{ row }">
            <el-input-number v-model="(row as PlanDraftLine).planQty" :min="1" :precision="2" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="60" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" :icon="Delete" :disabled="draftLines.length <= 1" @click="removeLine($index)" />
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleCreatePlan">保存草稿</el-button>
      </template>
    </el-dialog>

    <!-- 详情抽屉 -->
    <el-drawer v-model="detailVisible" title="生产计划详情" size="600px">
      <div v-loading="detailLoading">
        <template v-if="currentDetail">
          <el-descriptions :column="2" border size="small" style="margin-bottom: 16px">
            <el-descriptions-item label="计划单号">
              <span class="mono-text">{{ currentDetail.plan.planNo }}</span>
            </el-descriptions-item>
            <el-descriptions-item label="状态">
              <StatusTag :status="currentDetail.plan.status" />
            </el-descriptions-item>
            <el-descriptions-item label="计划周期" :span="2">
              {{ currentDetail.plan.startDate || '-' }} ~ {{ currentDetail.plan.dueDate || '-' }}
            </el-descriptions-item>
            <el-descriptions-item label="备注" :span="2">
              {{ currentDetail.plan.remark || '-' }}
            </el-descriptions-item>
          </el-descriptions>

          <el-table :data="currentDetail.items" border size="small">
            <el-table-column label="产品" min-width="200">
              <template #default="{ row }">
                {{ itemMap.get((row as ProdPlanItem).productItemId)?.itemName || `#${(row as ProdPlanItem).productItemId}` }}
              </template>
            </el-table-column>
            <el-table-column label="计划数量" width="100" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as ProdPlanItem).planQty) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="已完工数" width="100" align="right">
              <template #default="{ row }">
                <span class="mono-text">{{ Number((row as ProdPlanItem).completedQty) }}</span>
              </template>
            </el-table-column>
          </el-table>
        </template>
      </div>
    </el-drawer>

    <!-- MRP 展开结果弹窗 -->
    <el-dialog v-model="mrpVisible" title="MRP 递归展开结果" width="640px">
      <template v-if="mrpResult">
        <el-alert type="success" :closable="false" show-icon style="margin-bottom: 16px">
          <template #title>
            生产计划已下发：共生成 <strong>{{ mrpResult.workOrderIds.length }}</strong> 张生产工单草稿、
            <strong>{{ mrpResult.purchaseOrderIds.length }}</strong> 张原材料采购单草稿。
          </template>
        </el-alert>

        <el-descriptions :column="1" border size="small" style="margin-bottom: 14px">
          <el-descriptions-item label="生成工单 ID">
            <span class="mono-text">{{ mrpResult.workOrderIds.join(', ') || '无' }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="生成采购单 ID">
            <span class="mono-text">{{ mrpResult.purchaseOrderIds.join(', ') || '无（库存充足）' }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <div v-if="shortageRows.length > 0">
          <div style="font-size: 13px; font-weight: 600; margin-bottom: 8px">原材料净缺口汇总</div>
          <el-table :data="shortageRows" border size="small">
            <el-table-column prop="itemCode" label="SKU" width="140" />
            <el-table-column prop="itemName" label="物料名称" />
            <el-table-column label="净缺口数" width="120" align="right">
              <template #default="{ row }">
                <span class="mono-text" style="color: #dc2626; font-weight: 600">
                  {{ row.shortageQty }} {{ row.unit }}
                </span>
              </template>
            </el-table-column>
          </el-table>
        </div>
      </template>
      <template #footer>
        <el-button @click="mrpVisible = false">关闭</el-button>
        <el-button v-if="mrpResult?.purchaseOrderIds.length" type="warning" plain @click="goPurchaseOrders">
          前往采购订单
        </el-button>
        <el-button v-if="mrpResult" type="primary" @click="goWorkOrders(mrpResult.planId)">
          查看生成工单
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.line-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--nexus-text-secondary);
}
</style>
