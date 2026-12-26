<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type ElTree, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { systemApi } from '@/api/system'
import type { DataScope } from '@/types/auth'
import type { SysPermission, SysRole, SysRolePayload } from '@/types/system'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'
import DataScopeTag from '@/components/DataScopeTag.vue'

interface PermTreeNode {
  key: string
  permId?: number
  label: string
  permCode?: string
  type?: string
  children?: PermTreeNode[]
}

const loading = ref(false)
const allRoles = ref<SysRole[]>([])
const permissions = ref<SysPermission[]>([])

const query = reactive({
  keyword: '',
  status: '' as '' | 'ACTIVE' | 'DISABLED'
})

const filteredRoles = computed(() => {
  const kw = query.keyword.trim().toLowerCase()
  return allRoles.value.filter((r) => {
    if (query.status && r.status !== query.status) return false
    if (
      kw &&
      !r.roleName.toLowerCase().includes(kw) &&
      !r.roleCode.toLowerCase().includes(kw)
    ) {
      return false
    }
    return true
  })
})

const permTree = computed<PermTreeNode[]>(() => {
  const groups = new Map<string, SysPermission[]>()
  permissions.value.forEach((p) => {
    const mod = p.module || 'other'
    if (!groups.has(mod)) groups.set(mod, [])
    groups.get(mod)!.push(p)
  })
  return Array.from(groups.entries()).map(([mod, list]) => ({
    key: `mod:${mod}`,
    label: `模块：${mod}`,
    children: list.map((p) => ({
      key: `perm:${p.id}`,
      permId: p.id,
      label: p.permName,
      permCode: p.permCode,
      type: p.type
    }))
  }))
})

const dialogVisible = ref(false)
const dialogTitle = ref('新增角色')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()
const permTreeRef = ref<InstanceType<typeof ElTree>>()

const dataScopeOptions: { value: DataScope; label: string; desc: string }[] = [
  { value: 'ALL', label: '全租户数据 (ALL)', desc: '可查看本租户下所有部门及成员数据' },
  { value: 'DEPT_AND_SUB', label: '本部门及下级 (DEPT_AND_SUB)', desc: '基于 ancestors 路径覆盖本部门及子部门' },
  { value: 'DEPT_ONLY', label: '仅本部门 (DEPT_ONLY)', desc: '仅限当前所属部门数据' },
  { value: 'SELF', label: '仅本人数据 (SELF)', desc: '仅限本人创建或负责的数据' }
]

const form = reactive<SysRolePayload>({
  id: undefined,
  roleCode: '',
  roleName: '',
  dataScope: 'DEPT_ONLY',
  status: 'ACTIVE',
  permissionIds: []
})

const rules: FormRules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  dataScope: [{ required: true, message: '请选择数据范围', trigger: 'change' }]
}

async function fetchRoles() {
  loading.value = true
  try {
    allRoles.value = await systemApi.getRoles()
  } finally {
    loading.value = false
  }
}

function handleReset() {
  query.keyword = ''
  query.status = ''
}

async function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增角色'
  Object.assign(form, {
    id: undefined,
    roleCode: '',
    roleName: '',
    dataScope: 'DEPT_ONLY' as DataScope,
    status: 'ACTIVE',
    permissionIds: []
  })
  dialogVisible.value = true
  await nextTick()
  permTreeRef.value?.setCheckedKeys([], false)
}

async function openEdit(row: SysRole) {
  isEdit.value = true
  dialogTitle.value = `编辑角色与授权 - ${row.roleName}`
  const boundPermIds = await systemApi.getRolePermissions(row.id)
  Object.assign(form, {
    id: row.id,
    roleCode: row.roleCode,
    roleName: row.roleName,
    dataScope: row.dataScope,
    status: row.status,
    permissionIds: boundPermIds
  })
  dialogVisible.value = true
  await nextTick()
  permTreeRef.value?.setCheckedKeys(
    boundPermIds.map((id) => `perm:${id}`),
    false
  )
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  const checkedKeys = (permTreeRef.value?.getCheckedKeys(false) || []) as string[]
  form.permissionIds = checkedKeys
    .filter((k) => k.startsWith('perm:'))
    .map((k) => Number(k.replace('perm:', '')))

  submitting.value = true
  try {
    const payload: SysRolePayload = {
      roleCode: form.roleCode.trim(),
      roleName: form.roleName.trim(),
      dataScope: form.dataScope,
      status: form.status,
      permissionIds: form.permissionIds
    }
    if (isEdit.value && form.id) {
      await systemApi.updateRole(form.id, payload)
      ElMessage.success('角色与权限已更新')
    } else {
      await systemApi.createRole(payload)
      ElMessage.success('角色创建成功')
    }
    dialogVisible.value = false
    fetchRoles()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: SysRole) {
  try {
    await ElMessageBox.confirm(`确认删除角色「${row.roleName}」吗？`, '删除确认', {
      type: 'warning'
    })
    await systemApi.deleteRole(row.id)
    ElMessage.success('角色已删除')
    fetchRoles()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  const [perms] = await Promise.all([systemApi.getPermissions(), fetchRoles()])
  permissions.value = perms
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="角色与权限"
      subtitle="配置租户内角色的 RBAC 功能权限与 4 级数据范围（Data Scope）"
    >
      <template #actions>
        <el-button
          v-perm="'system:role:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增角色
        </el-button>
      </template>
    </PageHeader>

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent>
          <el-form-item>
            <el-input
              v-model="query.keyword"
              placeholder="搜索角色名称 / 编码"
              clearable
              style="width: 220px"
            />
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
              <el-option label="启用" value="ACTIVE" />
              <el-option label="停用" value="DISABLED" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="fetchRoles">刷新</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="filteredRoles" border stripe>
        <el-table-column prop="roleCode" label="角色编码" min-width="160">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysRole).roleCode }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="roleName" label="角色名称" min-width="140" />
        <el-table-column label="数据范围 (DataScope)" min-width="175">
          <template #default="{ row }">
            <DataScopeTag :scope="(row as SysRole).dataScope" />
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as SysRole).status" />
          </template>
        </el-table-column>
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="160" fixed="right">
          <template #default="{ row }">
            <el-button
              v-perm="'system:role:update'"
              link
              type="primary"
              size="small"
              @click="openEdit(row as SysRole)"
            >
              编辑与授权
            </el-button>
            <el-button
              v-perm="'system:role:delete'"
              link
              type="danger"
              size="small"
              @click="handleDelete(row as SysRole)"
            >
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="600px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="95px">
        <el-form-item label="角色编码" prop="roleCode">
          <el-input
            v-model="form.roleCode"
            :disabled="isEdit"
            placeholder="例如 PROD_MGR"
          />
        </el-form-item>
        <el-form-item label="角色名称" prop="roleName">
          <el-input v-model="form.roleName" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item label="数据范围" prop="dataScope">
          <el-select v-model="form.dataScope" style="width: 100%">
            <el-option
              v-for="opt in dataScopeOptions"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            >
              <div class="scope-opt">
                <span>{{ opt.label }}</span>
                <span class="scope-desc">{{ opt.desc }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio value="ACTIVE">启用</el-radio>
            <el-radio value="DISABLED">停用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="功能权限">
          <div class="perm-tree-box">
            <el-tree
              ref="permTreeRef"
              :data="permTree"
              node-key="key"
              show-checkbox
              default-expand-all
              :props="{ label: 'label', children: 'children' }"
            >
              <template #default="{ data }">
                <span class="perm-node">
                  <span>{{ data.label }}</span>
                  <span v-if="data.permCode" class="perm-code mono-text">{{ data.permCode }}</span>
                </span>
              </template>
            </el-tree>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.scope-opt {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.scope-desc {
  font-size: 12px;
  color: #94a3b8;
}

.perm-tree-box {
  width: 100%;
  max-height: 280px;
  overflow-y: auto;
  border: 1px solid var(--nexus-border);
  border-radius: 6px;
  padding: 8px;
}

.perm-node {
  display: flex;
  align-items: center;
  gap: 8px;
}

.perm-code {
  color: #64748b;
  font-size: 11.5px;
}
</style>
