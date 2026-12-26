<script setup lang="ts">
import { computed } from 'vue'
import type { DataScope } from '@/types/auth'

const props = defineProps<{
  scope: DataScope
}>()

const SCOPE_META: Record<DataScope, { label: string; type: 'danger' | 'warning' | 'primary' | 'info' }> = {
  ALL: { label: '全租户数据 (ALL)', type: 'danger' },
  DEPT_AND_SUB: { label: '本部门及下级', type: 'warning' },
  DEPT_ONLY: { label: '仅本部门', type: 'primary' },
  SELF: { label: '仅本人数据', type: 'info' }
}

const meta = computed(() => SCOPE_META[props.scope] || { label: props.scope, type: 'info' as const })
</script>

<template>
  <el-tag :type="meta.type" size="small" effect="plain">
    {{ meta.label }}
  </el-tag>
</template>
