<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { ArrowDown, Plus, Refresh, Search } from '@element-plus/icons-vue'
import { masterApi } from '@/api/master'
import type { EquipmentStatus } from '@/types/auth'
import type { MdEquipment, MdEquipmentPayload, MdProductionLine, MdWorkshop } from '@/types/master'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<MdEquipment[]>([])
const total = ref(0)

const workshopOptions = ref<MdWorkshop[]>([])
const allLineOptions = ref<MdProductionLine[]>([])
const queryLineOptions = ref<MdProductionLine[]>([])
const formLineOptions = ref<MdProductionLine[]>([])

const workshopNameMap = computed(() => {
  const map = new Map<number, string>()
  workshopOptions.value.forEach((w) => map.set(w.id, w.workshopName))
  return map
})

const lineNameMap = computed(() => {
  const map = new Map<number, string>()
  allLineOptions.value.forEach((l) => map.set(l.id, l.lineName))
  return map
})

const equipmentStatuses: { value: EquipmentStatus; label: string }[] = [
  { value: 'RUNNING', label: '运行中 (RUNNING)' },
  { value: 'IDLE', label: '空闲 (IDLE)' },
  { value: 'MAINTENANCE', label: '维保中 (MAINTENANCE)' },
  { value: 'FAULT', label: '故障 (FAULT)' }
]

const query = reactive<{
  workshopId: number | undefined
  lineId: number | undefined
  keyword: string
  status: EquipmentStatus | ''
  pageNum: number
  pageSize: number
}>({
  workshopId: undefined,
  lineId: undefined,
  keyword: '',
  status: '',
  pageNum: 1,
  pageSize: 20
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增设备')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<MdEquipmentPayload>({
  id: undefined,
  workshopId: undefined,
  lineId: undefined,
  deviceCode: '',
  deviceName: '',
  deviceType: '',
  model: '',
  status: 'IDLE'
})

const rules: FormRules = {
  workshopId: [{ required: true, message: '请选择所属车间', trigger: 'change' }],
  lineId: [{ required: true, message: '请选择所属产线', trigger: 'change' }],
  deviceCode: [{ required: true, message: '请输入设备编码', trigger: 'blur' }],
  deviceName: [{ required: true, message: '请输入设备名称', trigger: 'blur' }]
}

async function fetchEquipments() {
  loading.value = true
  try {
    const res = await masterApi.getEquipments({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      workshopId: query.workshopId,
      lineId: query.lineId,
      keyword: query.keyword.trim() || undefined,
      status: query.status || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

async function handleQueryWorkshopChange(workshopId?: number) {
  query.lineId = undefined
  queryLineOptions.value = workshopId
    ? await masterApi.getProductionLineOptions(workshopId)
    : allLineOptions.value
  handleSearch()
}

async function handleFormWorkshopChange(workshopId?: number) {
  form.lineId = undefined
  formLineOptions.value = workshopId
    ? await masterApi.getProductionLineOptions(workshopId)
    : []
}

function handleSearch() {
  query.pageNum = 1
  fetchEquipments()
}

function handleReset() {
  query.workshopId = undefined
  query.lineId = undefined
  query.keyword = ''
  query.status = ''
  query.pageNum = 1
  queryLineOptions.value = allLineOptions.value
  fetchEquipments()
}

async function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增设备档案'
  const defaultWsId = query.workshopId ?? workshopOptions.value[0]?.id
  formLineOptions.value = defaultWsId
    ? await masterApi.getProductionLineOptions(defaultWsId)
    : []
  Object.assign(form, {
    id: undefined,
    workshopId: defaultWsId,
    lineId: query.lineId ?? formLineOptions.value[0]?.id,
    deviceCode: '',
    deviceName: '',
    deviceType: '',
    model: '',
    status: 'IDLE' as EquipmentStatus
  })
  dialogVisible.value = true
}

async function openEdit(row: MdEquipment) {
  isEdit.value = true
  dialogTitle.value = `编辑设备 - ${row.deviceName}`
  formLineOptions.value = await masterApi.getProductionLineOptions(row.workshopId)
  Object.assign(form, {
    id: row.id,
    workshopId: row.workshopId,
    lineId: row.lineId,
    deviceCode: row.deviceCode,
    deviceName: row.deviceName,
    deviceType: row.deviceType || '',
    model: row.model || '',
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: MdEquipmentPayload = {
      workshopId: form.workshopId,
      lineId: form.lineId,
      deviceCode: form.deviceCode.trim(),
      deviceName: form.deviceName.trim(),
      deviceType: form.deviceType?.trim() || undefined,
      model: form.model?.trim() || undefined,
      status: form.status
    }
    if (isEdit.value && form.id) {
      await masterApi.updateEquipment(form.id, payload)
      ElMessage.success('设备档案已更新')
    } else {
      await masterApi.createEquipment(payload)
      ElMessage.success('设备档案创建成功')
    }
    dialogVisible.value = false
    fetchEquipments()
  } finally {
    submitting.value = false
  }
}

async function handleQuickStatus(row: MdEquipment, status: EquipmentStatus) {
  if (row.status === status) return
  await masterApi.updateEquipmentStatus(row.id, status)
  ElMessage.success(`设备状态已切换为 ${status}`)
  fetchEquipments()
}

async function handleDelete(row: MdEquipment) {
  try {
    await ElMessageBox.confirm(
      `确认删除设备「${row.deviceName} (${row.deviceCode})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await masterApi.deleteEquipment(row.id)
    ElMessage.success('设备已删除')
    fetchEquipments()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  const [ws, lines] = await Promise.all([
    masterApi.getWorkshopOptions(),
    masterApi.getProductionLineOptions()
  ])
  workshopOptions.value = ws
  allLineOptions.value = lines
  queryLineOptions.value = lines
  await fetchEquipments()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="设备档案"
      subtitle="维护车间/产线下的工业设备台账与实时运行状态（后续将通过事件同步至 Nexus IoT）"
    >
      <template #actions>
        <el-button
          v-perm="'master:equipment:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增设备
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.workshopId"
              placeholder="所属车间"
              clearable
              filterable
              style="width: 170px"
              @change="handleQueryWorkshopChange"
            >
              <el-option
                v-for="w in workshopOptions"
                :key="w.id"
                :label="w.workshopName"
                :value="w.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-select
              v-model="query.lineId"
              placeholder="所属产线"
              clearable
              filterable
              style="width: 170px"
              @change="handleSearch"
            >
              <el-option
                v-for="l in queryLineOptions"
                :key="l.id"
                :label="l.lineName"
                :value="l.id"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索设备编码 / 名称 / 型号"
              clearable
              style="width: 210px"
              @keyup.enter="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="设备状态" clearable style="width: 150px">
              <el-option
                v-for="s in equipmentStatuses"
                :key="s.value"
                :label="s.label"
                :value="s.value"
              />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="deviceCode" label="设备编码" min-width="135">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as MdEquipment).deviceCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="deviceName" label="设备名称" min-width="150" />
        <el-table-column label="所属车间 / 产线" min-width="190">
          <template #default="{ row }">
            {{ workshopNameMap.get((row as MdEquipment).workshopId) || `#${(row as MdEquipment).workshopId}` }}
            /
            {{ lineNameMap.get((row as MdEquipment).lineId) || `#${(row as MdEquipment).lineId}` }}
          </template>
        </el-table-column>
        <el-table-column prop="deviceType" label="类型" width="110" />
        <el-table-column prop="model" label="规格型号" width="120" />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as MdEquipment).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="168" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="{ row }">
            <el-dropdown
              v-perm="'master:equipment:update'"
              trigger="click"
              @command="(cmd: EquipmentStatus) => handleQuickStatus(row as MdEquipment, cmd)"
            >
              <el-button link type="warning" size="small" style="margin-right: 8px">
                切状态<el-icon class="el-icon--right"><ArrowDown /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item
                    v-for="s in equipmentStatuses"
                    :key="s.value"
                    :command="s.value"
                    :disabled="(row as MdEquipment).status === s.value"
                  >
                    {{ s.label }}
                  </el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
            <el-button
              v-perm="'master:equipment:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as MdEquipment)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'master:equipment:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as MdEquipment)"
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
          @current-change="fetchEquipments"
          @size-change="fetchEquipments"
        />
      </div>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="所属车间" prop="workshopId">
          <el-select
            v-model="form.workshopId"
            placeholder="请选择所属车间"
            filterable
            style="width: 100%"
            @change="handleFormWorkshopChange"
          >
            <el-option
              v-for="w in workshopOptions"
              :key="w.id"
              :label="`${w.workshopName} (${w.workshopCode})`"
              :value="w.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="所属产线" prop="lineId">
          <el-select
            v-model="form.lineId"
            placeholder="请先选择车间，再选择产线"
            filterable
            style="width: 100%"
          >
            <el-option
              v-for="l in formLineOptions"
              :key="l.id"
              :label="`${l.lineName} (${l.lineCode})`"
              :value="l.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="设备编码" prop="deviceCode">
          <el-input v-model="form.deviceCode" :disabled="isEdit" placeholder="例如 EQ-CNC-01" />
        </el-form-item>
        <el-form-item label="设备名称" prop="deviceName">
          <el-input v-model="form.deviceName" placeholder="例如 数控加工中心 01" />
        </el-form-item>
        <el-form-item label="设备类型">
          <el-input v-model="form.deviceType" placeholder="例如 CNC / SMT / AGV" />
        </el-form-item>
        <el-form-item label="规格型号">
          <el-input v-model="form.model" placeholder="例如 VMC-850" />
        </el-form-item>
        <el-form-item label="设备状态">
          <el-select v-model="form.status" style="width: 100%">
            <el-option
              v-for="s in equipmentStatuses"
              :key="s.value"
              :label="s.label"
              :value="s.value"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
