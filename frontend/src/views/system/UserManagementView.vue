<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import { Plus, Refresh, Search } from '@element-plus/icons-vue'
import { systemApi } from '@/api/system'
import type { SysDept, SysRole, SysUser, SysUserPayload } from '@/types/system'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const deptTree = ref<SysDept[]>([])
const allRoles = ref<SysRole[]>([])
const tableData = ref<SysUser[]>([])
const total = ref(0)

const query = reactive<{
  deptId: number | undefined
  keyword: string
  pageNum: number
  pageSize: number
}>({
  deptId: undefined,
  keyword: '',
  pageNum: 1,
  pageSize: 20
})

const deptNameMap = computed(() => {
  const map = new Map<number, string>()
  const walk = (nodes: SysDept[]) => {
    for (const n of nodes) {
      map.set(n.id, n.deptName)
      if (n.children?.length) walk(n.children)
    }
  }
  walk(deptTree.value)
  return map
})

const roleNameMap = computed(() => {
  const map = new Map<number, string>()
  allRoles.value.forEach((r) => map.set(r.id, r.roleName))
  return map
})

const activeRoles = computed(() => allRoles.value.filter((r) => r.status === 'ACTIVE'))

const dialogVisible = ref(false)
const dialogTitle = ref('新增用户')
const isEdit = ref(false)
const submitting = ref(false)
const formRef = ref<FormInstance>()

const form = reactive<SysUserPayload>({
  id: undefined,
  deptId: undefined,
  username: '',
  password: '',
  realName: '',
  phone: '',
  email: '',
  status: 'ACTIVE',
  roleIds: []
})

const rules: FormRules = {
  deptId: [{ required: true, message: '请选择所属部门', trigger: 'change' }],
  username: [{ required: true, message: '请输入登录账号', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  roleIds: [{ required: true, message: '请至少分配一个角色', trigger: 'change' }]
}

async function loadMeta() {
  const [depts, roles] = await Promise.all([
    systemApi.getDeptTree(),
    systemApi.getRoles()
  ])
  deptTree.value = depts
  allRoles.value = roles
}

async function fetchUsers() {
  loading.value = true
  try {
    const res = await systemApi.getUsers({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      deptId: query.deptId,
      keyword: query.keyword.trim() || undefined
    })
    tableData.value = res.records
    total.value = res.total
  } finally {
    loading.value = false
  }
}

function handleDeptClick(node: SysDept) {
  query.deptId = query.deptId === node.id ? undefined : node.id
  query.pageNum = 1
  fetchUsers()
}

function handleSearch() {
  query.pageNum = 1
  fetchUsers()
}

function handleReset() {
  query.deptId = undefined
  query.keyword = ''
  query.pageNum = 1
  fetchUsers()
}

function openCreate() {
  isEdit.value = false
  dialogTitle.value = '新增用户'
  Object.assign(form, {
    id: undefined,
    deptId: query.deptId ?? deptTree.value[0]?.id,
    username: '',
    password: '',
    realName: '',
    phone: '',
    email: '',
    status: 'ACTIVE',
    roleIds: []
  })
  dialogVisible.value = true
}

function openEdit(row: SysUser) {
  isEdit.value = true
  dialogTitle.value = `编辑用户 - ${row.realName}`
  Object.assign(form, {
    id: row.id,
    deptId: row.deptId,
    username: row.username,
    password: '',
    realName: row.realName,
    phone: row.phone || '',
    email: row.email || '',
    status: row.status,
    roleIds: [...(row.roleIds || [])]
  })
  dialogVisible.value = true
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const payload: SysUserPayload = {
      deptId: form.deptId,
      username: form.username.trim(),
      realName: form.realName.trim(),
      phone: form.phone?.trim() || undefined,
      email: form.email?.trim() || undefined,
      status: form.status,
      roleIds: form.roleIds
    }
    if (form.password) {
      payload.password = form.password
    }

    if (isEdit.value && form.id) {
      await systemApi.updateUser(form.id, payload)
      ElMessage.success('用户已更新')
    } else {
      if (!payload.password) {
        ElMessage.warning('新增用户请设置初始密码')
        submitting.value = false
        return
      }
      await systemApi.createUser(payload)
      ElMessage.success('用户创建成功')
    }
    dialogVisible.value = false
    fetchUsers()
  } finally {
    submitting.value = false
  }
}

async function handleResetPwd(row: SysUser) {
  try {
    const { value } = await ElMessageBox.prompt(
      `请输入用户「${row.realName} (${row.username})」的新密码（6~64位）`,
      '重置用户密码',
      {
        inputValue: 'Password@123',
        inputValidator: (val) => {
          if (!val || val.length < 6 || val.length > 64) {
            return '密码长度需在 6 到 64 个字符之间'
          }
          return true
        }
      }
    )
    await systemApi.resetUserPassword(row.id, value)
    ElMessage.success('密码重置成功')
  } catch {
    // cancelled
  }
}

async function handleDelete(row: SysUser) {
  try {
    await ElMessageBox.confirm(
      `确认删除用户「${row.realName} (${row.username})」吗？`,
      '删除确认',
      { type: 'warning' }
    )
    await systemApi.deleteUser(row.id)
    ElMessage.success('用户已删除')
    fetchUsers()
  } catch {
    // cancelled
  }
}

onMounted(async () => {
  await loadMeta()
  await fetchUsers()
})
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="用户管理"
      subtitle="按组织部门维护当前租户下的员工账号与角色归属（列表受当前角色 DataScope 范围过滤）"
    >
      <template #actions>
        <el-button
          v-perm="'system:user:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新增用户
        </el-button>
      </template>
    </PageHeader>

    <el-row :gutter="16">
      <el-col :xs="24" :md="6">
        <div class="nexus-card dept-panel">
          <div class="panel-head">
            <span>组织部门筛选</span>
            <el-button v-if="query.deptId" link type="primary" size="small" @click="handleReset">
              查看全部
            </el-button>
          </div>
          <el-tree
            :data="deptTree"
            node-key="id"
            :props="{ label: 'deptName', children: 'children' }"
            default-expand-all
            highlight-current
            :expand-on-click-node="false"
            @node-click="handleDeptClick"
          />
        </div>
      </el-col>

      <el-col :xs="24" :md="18">
        <div class="nexus-card">
          <div class="nexus-toolbar">
            <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
              <el-form-item>
                <el-input
                  v-model="query.keyword"
                  placeholder="搜索账号 / 姓名 / 手机号"
                  clearable
                  style="width: 240px"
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
            <el-table-column prop="username" label="登录账号" min-width="110" />
            <el-table-column prop="realName" label="姓名" min-width="100" />
            <el-table-column label="所属部门" min-width="130">
              <template #default="{ row }">
                {{ deptNameMap.get((row as SysUser).deptId) || `#${(row as SysUser).deptId}` }}
              </template>
            </el-table-column>
            <el-table-column label="角色" min-width="150">
              <template #default="{ row }">
                <el-space wrap :size="4">
                  <el-tag
                    v-for="rid in (row as SysUser).roleIds"
                    :key="rid"
                    size="small"
                    effect="plain"
                  >
                    {{ roleNameMap.get(rid) || `#${rid}` }}
                  </el-tag>
                </el-space>
              </template>
            </el-table-column>
            <el-table-column prop="phone" label="手机号" min-width="125" />
            <el-table-column label="状态" width="85" align="center">
              <template #default="{ row }">
                <StatusTag :status="(row as SysUser).status" />
              </template>
            </el-table-column>
            <el-table-column prop="createdAt" label="创建时间" width="168" />
            <el-table-column label="操作" width="200" fixed="right">
              <template #default="{ row }">
                <el-button
                  v-perm="'system:user:update'"
                  link
                  type="primary"
                  size="small"
                  @click="openEdit(row as SysUser)"
                >
                  编辑
                </el-button>
                <el-button
                  v-perm="'system:user:update'"
                  link
                  type="warning"
                  size="small"
                  @click="handleResetPwd(row as SysUser)"
                >
                  重置密码
                </el-button>
                <el-button
                  v-perm="'system:user:delete'"
                  link
                  type="danger"
                  size="small"
                  @click="handleDelete(row as SysUser)"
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
              @current-change="fetchUsers"
              @size-change="fetchUsers"
            />
          </div>
        </div>
      </el-col>
    </el-row>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" width="540px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="所属部门" prop="deptId">
          <el-tree-select
            v-model="form.deptId"
            :data="deptTree"
            node-key="id"
            :props="{ label: 'deptName', children: 'children' }"
            check-strictly
            default-expand-all
            placeholder="请选择部门"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="登录账号" prop="username">
          <el-input v-model="form.username" :disabled="isEdit" placeholder="例如 zhangsan" />
        </el-form-item>
        <el-form-item :label="isEdit ? '新密码' : '初始密码'" prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="isEdit ? '留空表示不修改密码' : '请输入初始密码（如 Password@123）'"
          />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input v-model="form.realName" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="分配角色" prop="roleIds">
          <el-select v-model="form.roleIds" multiple placeholder="请选择角色" style="width: 100%">
            <el-option
              v-for="r in activeRoles"
              :key="r.id"
              :label="`${r.roleName} (${r.dataScope})`"
              :value="r.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="账号状态" prop="status">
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

<style scoped>
.dept-panel {
  min-height: 480px;
}

.panel-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 14px;
  font-weight: 600;
  margin-bottom: 12px;
  padding-bottom: 10px;
  border-bottom: 1px solid var(--nexus-border);
}
</style>
