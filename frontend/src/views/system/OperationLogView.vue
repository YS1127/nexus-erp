<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Refresh, Search } from '@element-plus/icons-vue'
import { systemApi } from '@/api/system'
import type { SysOperationLog } from '@/types/system'
import PageHeader from '@/components/PageHeader.vue'
import StatusTag from '@/components/StatusTag.vue'

const loading = ref(false)
const tableData = ref<SysOperationLog[]>([])
const total = ref(0)

const query = reactive({
  module: '',
  status: '' as '' | 'SUCCESS' | 'FAILED',
  pageNum: 1,
  pageSize: 20
})

const detailVisible = ref(false)
const currentLog = ref<SysOperationLog | null>(null)

async function fetchLogs() {
  loading.value = true
  try {
    const res = await systemApi.getOperationLogs({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      module: query.module || undefined,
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
  fetchLogs()
}

function handleReset() {
  query.module = ''
  query.status = ''
  query.pageNum = 1
  fetchLogs()
}

function openDetail(row: SysOperationLog) {
  currentLog.value = row
  detailVisible.value = true
}

function formatJson(raw?: string): string {
  if (!raw) return '{}'
  try {
    return JSON.stringify(JSON.parse(raw), null, 2)
  } catch {
    return raw
  }
}

onMounted(fetchLogs)
</script>

<template>
  <div class="nexus-page">
    <PageHeader
      title="操作审计日志"
      subtitle="记录租户内关键写操作与审批动作（对应 @OperationLog 切面写入的 sys_operation_log）"
    />

    <div class="nexus-card">
      <div class="nexus-toolbar">
        <el-form :inline="true" class="nexus-search-form" @submit.prevent="handleSearch">
          <el-form-item>
            <el-select
              v-model="query.module"
              placeholder="所属模块"
              clearable
              filterable
              allow-create
              style="width: 160px"
            >
              <el-option label="认证 (auth)" value="auth" />
              <el-option label="系统 (system)" value="system" />
              <el-option label="工厂主数据 (master)" value="master" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-select v-model="query.status" placeholder="执行结果" clearable style="width: 130px">
              <el-option label="成功 (SUCCESS)" value="SUCCESS" />
              <el-option label="失败 (FAILED)" value="FAILED" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
            <el-button :icon="Refresh" @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="tableData" border stripe>
        <el-table-column prop="createdAt" label="操作时间" width="170" />
        <el-table-column prop="userId" label="用户 ID" width="110">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysOperationLog).userId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="deptId" label="部门 ID" width="110">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysOperationLog).deptId }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="module" label="模块" width="100">
          <template #default="{ row }">
            <el-tag size="small" type="info" effect="plain">{{ (row as SysOperationLog).module }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="action" label="动作" min-width="130" />
        <el-table-column prop="method" label="请求方法" min-width="210" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysOperationLog).method }}</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="85" align="center">
          <template #default="{ row }">
            <StatusTag :status="(row as SysOperationLog).status" />
          </template>
        </el-table-column>
        <el-table-column label="耗时" width="85" align="right">
          <template #default="{ row }">
            <span class="mono-text">{{ (row as SysOperationLog).costMs }}ms</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="80" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row as SysOperationLog)">详情</el-button>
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
          @current-change="fetchLogs"
          @size-change="fetchLogs"
        />
      </div>
    </div>

    <el-drawer v-model="detailVisible" title="审计日志详情" size="500px">
      <template v-if="currentLog">
        <el-descriptions :column="1" border>
          <el-descriptions-item label="日志 ID">
            <span class="mono-text">{{ currentLog.id }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="操作时间">{{ currentLog.createdAt }}</el-descriptions-item>
          <el-descriptions-item label="用户 ID / 部门 ID">
            <span class="mono-text">{{ currentLog.userId }} / {{ currentLog.deptId }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="模块 / 动作">
            {{ currentLog.module }} / {{ currentLog.action }}
          </el-descriptions-item>
          <el-descriptions-item label="接口路径">
            <span class="mono-text">{{ currentLog.method }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="客户端 IP">
            <span class="mono-text">{{ currentLog.ip }}</span>
          </el-descriptions-item>
          <el-descriptions-item label="耗时 / 状态">
            <el-space>
              <span class="mono-text">{{ currentLog.costMs }} ms</span>
              <StatusTag :status="currentLog.status" />
            </el-space>
          </el-descriptions-item>
          <el-descriptions-item v-if="currentLog.errorMsg" label="错误信息">
            <span class="error-text">{{ currentLog.errorMsg }}</span>
          </el-descriptions-item>
        </el-descriptions>

        <div class="json-block">
          <div class="json-title">脱敏请求参数</div>
          <pre class="mono-text">{{ formatJson(currentLog.requestParams) }}</pre>
        </div>
      </template>
    </el-drawer>
  </div>
</template>

<style scoped>
.error-text {
  color: #dc2626;
  font-size: 13px;
}

.json-block {
  margin-top: 18px;
}

.json-title {
  font-size: 13px;
  font-weight: 600;
  margin-bottom: 8px;
  color: var(--nexus-text);
}

.json-block pre {
  margin: 0;
  padding: 12px;
  border-radius: 8px;
  background: #0f172a;
  color: #e2e8f0;
  overflow-x: auto;
  line-height: 1.5;
}
</style>
