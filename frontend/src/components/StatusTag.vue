<script setup lang="ts">
import { computed } from 'vue'

const props = defineProps<{
  status: string
}>()

const STATUS_MAP: Record<string, { label: string; type: 'success' | 'info' | 'warning' | 'danger' | 'primary' }> = {
  ACTIVE: { label: '启用', type: 'success' },
  DISABLED: { label: '停用', type: 'info' },
  SUSPENDED: { label: '已冻结', type: 'danger' },
  SUCCESS: { label: '成功', type: 'success' },
  FAILED: { label: '失败', type: 'danger' },
  FAIL: { label: '失败', type: 'danger' },
  RUNNING: { label: '运行中', type: 'success' },
  IDLE: { label: '空闲', type: 'info' },
  MAINTENANCE: { label: '维保中', type: 'warning' },
  FAULT: { label: '故障', type: 'danger' },
  DRAFT: { label: '草稿', type: 'info' },
  PENDING_APPROVAL: { label: '待审批', type: 'warning' },
  APPROVED: { label: '已审批', type: 'success' },
  REJECTED: { label: '已驳回', type: 'danger' },
  PARTIAL_RECEIVED: { label: '部分入库', type: 'primary' },
  PARTIAL_SHIPPED: { label: '部分发货', type: 'primary' },
  SHIPPED: { label: '已发货', type: 'primary' },
  SIGNED: { label: '已签收', type: 'success' },
  UNPAID: { label: '未结清', type: 'warning' },
  PARTIAL_PAID: { label: '部分核销', type: 'primary' },
  PAID: { label: '已结清', type: 'success' },
  RELEASED: { label: '已下发', type: 'primary' },
  IN_PROGRESS: { label: '生产中', type: 'primary' },
  PAUSED: { label: '已暂停', type: 'danger' },
  QC_PENDING: { label: '待质检', type: 'warning' },
  CANCELLED: { label: '已取消', type: 'info' },
  COMPLETED: { label: '已完成', type: 'success' },
  OPEN: { label: '未处理', type: 'danger' },
  RESOLVED: { label: '已解除', type: 'success' },
  INFO: { label: '提示', type: 'info' },
  WARN: { label: '告警', type: 'warning' },
  CRITICAL: { label: '严重', type: 'danger' }
}

const config = computed(() => STATUS_MAP[props.status] || { label: props.status, type: 'info' as const })
</script>

<template>
  <el-tag :type="config.type" size="small" effect="light">
    {{ config.label }}
  </el-tag>
</template>
