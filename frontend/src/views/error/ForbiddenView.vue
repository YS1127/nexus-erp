<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <div class="error-wrap">
    <el-result
      icon="warning"
      title="403 无访问权限"
      sub-title="您当前的角色未授予访问该页面的权限，请联系租户管理员授权。"
    >
      <template #extra>
        <el-button type="primary" @click="router.push('/dashboard')">返回工作台</el-button>
      </template>
    </el-result>
  </div>
</template>

<style scoped>
.error-wrap {
  padding: 64px 0;
}
</style>
