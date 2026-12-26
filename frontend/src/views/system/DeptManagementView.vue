<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { systemApi } from '@/api/system'
import type { SysDept, SysDeptPayload } from '@/types/system'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const keyword = ref('')
const rawTree = ref<SysDept[]>([])

function filterTree(nodes: SysDept[], kw: string): SysDept[] {
  if (!kw) return nodes
  const result: SysDept[] = []
  for (const n of nodes) {
    const matchedChildren = n.children?.length ? filterTree(n.children, kw) : []
    if (n.deptName.toLowerCase().includes(kw) || matchedChildren.length > 0) {
      result.push({ ...n, children: matchedChildren })
    }
  }
  return result
}

const treeData = computed(() => filterTree(rawTree.value, keyword.value.trim().toLowerCase()))

const dialogVisible = ref(false)
const dialogTitle = ref('新增部门')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysDeptPayload>({
  id: undefined,
  parentId: 0,
  deptName: '',
  sortOrder: 1,
  status: 'ACTIVE'
})

const rules: FormRules = {
  deptName: [{ required: true, message: '请输入部门名称', trigger: 'blur' }]
}

async function fetchDepts() {
  loading.value = true
  try {
    rawTree.value = await systemApi.getDeptTree()
  } finally {
    loading.value = false
  }
}

function handleReset() {
  keyword.value = ''
}

function openCreate(parentId = 0) {
  isEdit.value = false
  dialogTitle.value = parentId === 0 ? '新增顶级部门' : '新增子部门'
  Object.assign(form, {
    id: undefined,
    parentId,
    deptName: '',
    sortOrder: 1,
    status: 'ACTIVE'
  })
  dialogVisible.value = true
}

function openEdit(row: SysDept) {
  isEdit.value = true
  dialogTitle.value = `编辑部门 - ${row.deptName}`
  Object.assign(form, {
    id: row.id,
    parentId: row.parentId,
    deptName: row.deptName,
    sortOrder: row.sortOrder,
    status: row.status
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: SysDeptPayload = {
      parentId: form.parentId,
      deptName: form.deptName.trim(),
      sortOrder: form.sortOrder,
      status: form.status
    }
    if (isEdit.value && form.id) {
      await systemApi.updateDept(form.id, payload)
      ElMessage.success('部门已更新')
    } else {
      await systemApi.createDept(payload)
      ElMessage.success('部门创建成功')
    }
    dialogVisible.value = false
    fetchDepts()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: SysDept) {
  try {
    await ElMessageBox.confirm(`确认删除部门「${row.deptName}」吗？`, '删除确认', {
      type: 'warning'
    })
    await systemApi.deleteDept(row.id)
    ElMessage.success('部门已删除')
    fetchDepts()
  } catch {
    // cancelled
  }
}

onMounted(fetchDepts)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="部门组织"
      subtitle="维护企业多级组织架构，后端自动计算 ancestors 祖先路径以支撑 DEPT_AND_SUB 数据权限"
    >
      <template #actions>
        <el-button
          v-perm="'system:dept:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate(0)"
        >
          新增部门
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent>
          <el-form-item>
            <el-input
              v-model="keyword"
              placeholder="搜索部门名称"
              clearable
              style="width: 220px"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="fetchDepts">刷新</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table
        v-loading="loading"
        :data="treeData"
        row-key="id"
        default-expand-all
        border
      >
        <el-table-column prop="deptName" label="部门名称" min-width="220" />
        <el-table-column prop="ancestors" label="祖先路径 (ancestors)" min-width="180">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysDept).ancestors }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="80" align="center" />
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as SysDept).status" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="210" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'system:dept:create'"
              link
              type="primary"
              size="small"
              @click="openCreate((row as SysDept).id)"
            >
              新增下级
            </el-button>
            <el-button
              v-perm="'system:dept:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as SysDept)"
            >
              编辑
            </el-button>
            <el-button
              v-perm="'system:dept:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as SysDept)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="480px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="上级部门">
          <el-tree-select
            v-model="form.parentId"
            :data="[{ id: 0, deptName: '无（作为顶级部门）', children: rawTree }]"
            node-key="id"
            :props="{ label: 'deptName', children: 'children' }"
            check-strictly
            default-expand-all
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="部门名称" prop="deptName">
          <el-input v-model="form.deptName" placeholder="请输入部门名称" />
        </el-form-item>
        <el-form-item label="显示排序">
          <el-input-number v-model="form.sortOrder" :min="1" :max="999" />
        </el-form-item>
        <el-form-item label="部门状态">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="DISABLED">停用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>
