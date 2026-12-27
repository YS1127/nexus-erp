<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Plus, Refresh, Search, Share } from '@element-plus/icons-vue'
import { productionApi } from '@/api/production'
import { inventoryApi } from '@/api/inventory'
import type { CommonStatus } from '@/types/auth'
import type { InvItem } from '@/types/inventory'
import type { BomTreeNodeVO, ProdBom, ProdBomPayload } from '@/types/production'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

interface BomDraftLine {
  materialItemId: number | undefined
  qtyPerUnit: number
  scrapRate: number
  sortOrder: number
}

const loading = ref(false)
const tableData = ref<ProdBom[]>([])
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

const query = reactive<{
  productItemId: number | undefined
  keyword: string
  status: CommonStatus | ''
  pageNum: number
  pageSize: number
}>({
  productItemId: undefined,
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const formVisible = ref(false)
const isEdit = ref(false)
const editId = ref<number | undefined>(undefined)
const submitting = ref(false)

const bomForm = reactive({
  bomCode: '',
  productItemId: undefined as number | undefined,
  versionNo: 'V1.0',
  isDefault: true,
  status: 'ACTIVE' as CommonStatus,
  remark: ''
})
const draftLines = ref<BomDraftLine[]>([])

// 多层级 BOM 树抽屉
const treeVisible = ref(false)
const treeLoading = ref(false)
const treeTitle = ref('')
const bomTreeRoot = ref<BomTreeNodeVO[]>([])

async function fetchBoms() {
  loading.value = true
  try {
    const res = await productionApi.getBoms({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      productItemId: query.productItemId,
      keyword: query.keyword.trim() || undefined,
      status: query.status || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  query.pageNum = 1
  fetchBoms()
}

function handleReset() {
  query.productItemId = undefined
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  fetchBoms()
}

function openCreate() {
  isEdit.value = false
  editId.value = undefined
  Object.assign(bomForm, {
    bomCode: '',
    productItemId: productItemOptions.value[0]?.id,
    versionNo: 'V1.0',
    isDefault: true,
    status: 'ACTIVE' as CommonStatus,
    remark: ''
  })
  draftLines.value = [{ materialItemId: undefined, qtyPerUnit: 1, scrapRate: 0, sortOrder: 1 }]
  formVisible.value = true
}

async function openEdit(row: ProdBom) {
  const detail = await productionApi.getBomDetail(row.id)
  isEdit.value = true
  editId.value = row.id
  Object.assign(bomForm, {
    bomCode: detail.bom.bomCode,
    productItemId: detail.bom.productItemId,
    versionNo: detail.bom.versionNo,
    isDefault: detail.bom.isDefault,
    status: detail.bom.status,
    remark: detail.bom.remark || ''
  })
  draftLines.value = detail.items.map((it, idx) => ({
    materialItemId: it.materialItemId,
    qtyPerUnit: Number(it.qtyPerUnit),
    scrapRate: Number(it.scrapRate ?? 0),
    sortOrder: it.sortOrder ?? idx + 1
  }))
  formVisible.value = true
}

function addLine() {
  draftLines.value.push({
    materialItemId: undefined,
    qtyPerUnit: 1,
    scrapRate: 0,
    sortOrder: draftLines.value.length + 1
  })
}

function removeLine(idx: number) {
  draftLines.value.splice(idx, 1)
}

async function handleSaveBom() {
  if (!bomForm.bomCode.trim() || !bomForm.productItemId) {
    ElMessage.warning('请填写 BOM 编码并选择目标产品')
    return
  }
  const items = draftLines.value
    .filter((l): l is { materialItemId: number; qtyPerUnit: number; scrapRate: number; sortOrder: number } =>
      Boolean(l.materialItemId) && Number(l.qtyPerUnit) > 0
    )
    .map((l, idx) => ({
      materialItemId: l.materialItemId,
      qtyPerUnit: Number(l.qtyPerUnit),
      scrapRate: Number(l.scrapRate ?? 0),
      sortOrder: idx + 1
    }))

  if (items.length === 0) {
    ElMessage.warning('请至少添加一条有效子料明细')
    return
  }

  submitting.value = true
  try {
    const payload: ProdBomPayload = {
      bomCode: bomForm.bomCode.trim(),
      productItemId: bomForm.productItemId,
      versionNo: bomForm.versionNo.trim() || 'V1.0',
      isDefault: bomForm.isDefault,
      status: bomForm.status,
      remark: bomForm.remark.trim() || undefined,
      items
    }
    if (isEdit.value && editId.value) {
      await productionApi.updateBom(editId.value, payload)
      ElMessage.success('BOM 已更新（环路检测通过）')
    } else {
      await productionApi.createBom(payload)
      ElMessage.success('BOM 创建成功（环路检测通过）')
    }
    formVisible.value = false
    fetchBoms()
  } finally {
    submitting.value = false
  }
}

async function openBomTree(row: ProdBom) {
  const product = itemMap.value.get(row.productItemId)
  treeTitle.value = `多层级 BOM 树 - ${product ? `${product.itemName} (${product.itemCode})` : `#${row.productItemId}`}`
  treeVisible.value = true
  treeLoading.value = true
  try {
    const root = await productionApi.getBomTree(row.productItemId)
    bomTreeRoot.value = root ? [root] : []
  } finally {
    treeLoading.value = false
  }
}

async function handleDelete(row: ProdBom) {
  try {
    await ElMessageBox.confirm(`确认删除 BOM「${row.bomCode}」吗？`, '删除确认', { type: 'warning' })
    await productionApi.deleteBom(row.id)
    ElMessage.success('BOM 已删除')
    fetchBoms()
  } catch {
    // cancelled
  }
}

function itemTypeLabel(t: string) {
  if (t === 'FINISHED') return '成品'
  if (t === 'SEMI_FINISHED') return '半成品'
  return '原材料'
}

onMounted(async () => {
  const [items] = await Promise.all([inventoryApi.getItemOptions(), fetchBoms()])
  allItems.value = items
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="多层级 BOM 管理"
      subtitle="维护「成品 → 半成品 → 原材料」多级配方与损耗率，保存时服务端自动执行 DFS 环路检测"
    >
      <template #actions>
        <el-button
          v-perm="'production:bom:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建 BOM
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.productItemId"
              placeholder="目标成品 / 半成品"
              clearable
              filterable
              style="width: 210px"
              @change="handleSearch"
            >
              <el-option
                v-for="p in productItemOptions"
                :key="p.id"
                :label="`${p.itemName} (${p.itemCode})`"
                :value="p.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索 BOM 编码 / 备注"
              clearable
              style="width: 200px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="状态" clearable style="width: 115px">
              <el-option label="启用" value="ACTIVE" />
              <el-option label="停用" value="DISABLED" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="bomCode" label="BOM 编码" min-width="150">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as ProdBom).bomCode }}</span>
          </template>
        </el-table-column>
        <el-table-column label="目标产品" min-width="190">
          <template #default="{ row }">
            <template v-if="itemMap.get((row as ProdBom).productItemId)">
              {{ itemMap.get((row as ProdBom).productItemId)!.itemName }}
              <span class="mono-text muted">
                ({{ itemMap.get((row as ProdBom).productItemId)!.itemCode }})
              </span>
            </template>
            <span v-else class="mono-text">#{{ (row as ProdBom).productItemId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="versionNo" label="版本" width="85" align="center" />
        <el-table-column label="默认版本" width="95" align="center">
          <template #default="{ row }">
            <el-tag v-if="(row as ProdBom).isDefault" type="primary" size="small">默认</el-tag>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as ProdBom).status" />
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button link type="success" size="small" :icon="Share" @click="openBomTree(row as ProdBom)">
              BOM 树
            </el-button>
            <el-button
              v-perm="'production:bom:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as ProdBom)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'production:bom:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as ProdBom)"
            >
              删除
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
          @current-change="fetchBoms"
          @size-change="fetchBoms"
        />
      </div>
    </div>

    <!-- 新建/编辑 BOM 弹窗 -->
    <el-dialog
      v-model="formVisible"
      :title="isEdit ? '编辑 BOM 配方' : '新建 BOM 配方'"
      width="780px"
      destroy-on-close
    >
      <el-form label-width="95px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="BOM 编码" required>
              <el-input v-model="bomForm.bomCode" :disabled="isEdit" placeholder="例如 BOM-FG-PUMP" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="目标产品" required>
              <el-select
                v-model="bomForm.productItemId"
                :disabled="isEdit"
                placeholder="选择成品或半成品"
                filterable
                style="width: 100%"
              >
                <el-option
                  v-for="p in productItemOptions"
                  :key="p.id"
                  :label="`${p.itemName} (${p.itemCode})`"
                  :value="p.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="版本号">
              <el-input v-model="bomForm.versionNo" placeholder="V1.0" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="默认生效">
              <el-switch v-model="bomForm.isDefault" />
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="状态">
              <el-radio-group v-model="bomForm.status">
                <el-radio value="ACTIVE">启用</el-radio>
                <el-radio value="DISABLED">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="备注">
          <el-input v-model="bomForm.remark" placeholder="配方说明" />
        </el-form-item>
      </el-form>

      <div class="line-bar">
        <span>直接子料明细（可引用半成品构成多层 BOM，系统自动防环路）</span>
        <el-button type="primary" plain size="small" :icon="Plus" @click="addLine">添加子料</el-button>
      </div>

      <el-table :data="draftLines" border size="small">
        <el-table-column label="子物料" min-width="250">
          <template #default="{ row }">
            <el-select
              v-model="(row as BomDraftLine).materialItemId"
              placeholder="选择原材料或半成品"
              filterable
              style="width: 100%"
            >
              <el-option
                v-for="i in allItems"
                :key="i.id"
                :label="`${i.itemName} (${i.itemCode}) [${itemTypeLabel(i.itemType)}]`"
                :value="i.id"
              />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="单件用量" width="140">
          <template #default="{ row }">
            <el-input-number v-model="(row as BomDraftLine).qtyPerUnit" :min="0.0001" :precision="4" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="损耗率 (0~1)" width="140">
          <template #default="{ row }">
            <el-input-number v-model="(row as BomDraftLine).scrapRate" :min="0" :max="1" :step="0.01" :precision="4" size="small" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="60" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" :icon="Delete" :disabled="draftLines.length <= 1" @click="removeLine($index)" />
          </template>
        </el-table-column>
      </el-table>

      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSaveBom">保存 BOM</el-button>
      </template>
    </el-dialog>

    <!-- 多层级 BOM 树抽屉 -->
    <el-drawer v-model="treeVisible" :title="treeTitle" size="min(720px, 92vw)">
      <div v-loading="treeLoading" class="bom-tree-wrap">
        <el-tree
          class="bom-tree"
          :data="bomTreeRoot"
          node-key="itemId"
          default-expand-all
          :indent="22"
          :expand-on-click-node="false"
          :props="{ label: 'itemName', children: 'children' }"
        >
          <template #default="{ data }">
            <div class="bom-node">
              <div class="bom-node-main">
                <el-tag
                  size="small"
                  effect="light"
                  :type="data.itemType === 'FINISHED' ? 'success' : data.itemType === 'SEMI_FINISHED' ? 'warning' : 'info'"
                >
                  L{{ data.level }} · {{ itemTypeLabel(data.itemType) }}
                </el-tag>
                <span class="node-name">{{ data.itemName }}</span>
                <span class="mono-text muted">({{ data.itemCode }})</span>
              </div>
              <div v-if="data.level > 0" class="bom-node-meta mono-text">
                <span>用量：{{ data.qtyPerUnit }} {{ data.unit }}</span>
                <span v-if="Number(data.scrapRate) > 0" class="scrap-badge">
                  损耗 {{ (Number(data.scrapRate) * 100).toFixed(1) }}%
                </span>
              </div>
            </div>
          </template>
        </el-tree>
      </div>
    </el-drawer>
  </div>
</template>

<style scoped>
.muted {
  color: #64748b;
}

.line-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
  font-size: 13px;
  color: var(--nexus-text-secondary);
}

.bom-tree-wrap {
  padding-right: 4px;
}

:deep(.bom-tree .el-tree-node__content) {
  height: auto;
  min-height: 40px;
  align-items: flex-start;
  padding: 6px 8px;
  border-radius: 6px;
}

:deep(.bom-tree .el-tree-node__expand-icon) {
  margin-top: 4px;
}

.bom-node {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  row-gap: 4px;
  column-gap: 10px;
  line-height: 1.5;
}

.bom-node-main {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  min-width: 0;
}

.node-name {
  font-weight: 500;
  color: var(--nexus-text);
  word-break: break-word;
}

.bom-node-meta {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: #1d4ed8;
  background: #eff6ff;
  padding: 2px 8px;
  border-radius: 4px;
  white-space: nowrap;
}

.scrap-badge {
  color: #b45309;
  background: #fef3c7;
  padding: 0 5px;
  border-radius: 3px;
}
</style>
