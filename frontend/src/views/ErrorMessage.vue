<script setup lang="ts">
import { useRouter } from 'vue-router'
const props = defineProps<{ code?: string; title?: string }>()
const router = useRouter()
</script>

<template>
  <div class="error-page">
    <div class="error-card">
      <div class="code">{{ props.code || '404' }}</div>
      <h2>{{ props.title || '页面不存在' }}</h2>
      <p>{{ props.code === '403' ? '当前账号没有访问该功能的权限，如需使用请联系教务管理员授权。' : '您访问的页面不存在或已被移除，请检查地址后重试。' }}</p>
      <div><el-button type="primary" @click="router.push('/dashboard')">返回工作台</el-button><el-button @click="router.back()">返回上一页</el-button></div>
    </div>
  </div>
</template>

<style scoped>
.error-page { min-height: calc(100vh - 64px); display: grid; place-items: center; padding: 30px; }
.error-card { text-align: center; max-width: 520px; background: #fff; border-radius: 20px; padding: 48px 42px; box-shadow: var(--jx-shadow); }
.code { font-size: 86px; line-height: 1; font-weight: 800; letter-spacing: .06em; color: #d7e4ec; }
h2 { margin: 18px 0 10px; color: #203f55; }
p { color: var(--jx-muted); line-height: 1.8; margin: 0 0 24px; }
</style>