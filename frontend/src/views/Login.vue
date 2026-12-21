<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const router = useRouter()
const route = useRoute()
const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ username: '', password: '' })
const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}
const demos = [
  { label: '管理员', username: 'admin', password: 'Admin@123' },
  { label: '教师', username: 'teacher1', password: 'Teacher@123' },
  { label: '学生', username: 'student1', password: 'Student@123' }
]
function fillDemo(item: typeof demos[number]) { form.username = item.username; form.password = item.password }
async function submit() {
  if (loading.value) return
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  loading.value = true
  try {
    await auth.login(form.username.trim(), form.password)
    ElMessage.success('登录成功，欢迎回来')
    const redirect = typeof route.query.redirect === 'string' && route.query.redirect.startsWith('/') && !route.query.redirect.startsWith('//') ? route.query.redirect : '/dashboard'
    await router.replace(redirect)
  } catch { /* 统一错误提示已由拦截器处理 */ } finally { loading.value = false }
}
</script>

<template>
  <div class="login-shell">
    <section class="login-brand">
      <div>
        <div class="login-mark"><span class="seal">成</span><span>课程设计项目组</span></div>
        <div style="margin-top: 86px">
          <h1>让每一份成绩<br><span>有据可查，有序流转</span></h1>
          <p>面向教务管理人员、任课教师与在校学生的成绩管理平台，覆盖教学班名单、成绩录入审核、变更留痕、统计分析与可信导出。</p>
          <div class="login-features"><span>角色与数据范围隔离</span><span>总评自动计算</span><span>全过程审计留痕</span><span>多维度统计分析</span></div>
        </div>
      </div>
      <footer>《Java Web 应用》课程设计 · 2026—2027 学年第一学期<br>指导教师：课程指导教师　负责人：课程设计项目组</footer>
    </section>
    <section class="login-panel">
      <div class="login-card">
        <h2>登录教务平台</h2>
        <p class="lead">请使用分配的账号进入对应工作空间</p>
        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @keyup.enter="submit">
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" size="large" placeholder="请输入账号" :prefix-icon="User" autocomplete="username" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input v-model="form.password" size="large" type="password" placeholder="请输入密码" :prefix-icon="Lock" autocomplete="current-password" show-password />
          </el-form-item>
          <el-button type="primary" :loading="loading" @click="submit">{{ loading ? '正在验证身份…' : '登 录' }}</el-button>
        </el-form>
        <div class="demo-accounts">
          <div class="title">演示账号快速填充（仅供课程验收）</div>
          <div class="accounts"><button v-for="item in demos" :key="item.username" type="button" @click="fillDemo(item)">{{ item.label }}</button></div>
        </div>
      </div>
    </section>
  </div>
</template>