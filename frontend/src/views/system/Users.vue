<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { get, post, put } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { roleLabels } from '@/types'

const auth = useAuthStore()
const loading = ref(false); const list = ref<any[]>([]); const total = ref(0); const page = ref(1); const size = ref(10)
const filters = reactive({ keyword: '', userType: '', status: undefined as number | undefined })
const dialogVisible = ref(false); const saving = ref(false); const editingId = ref<number | null>(null); const formRef = ref<FormInstance>()
const form = reactive({ username: '', realName: '', userType: 'STUDENT', phone: '', email: '', status: 1 })
const canManage = () => auth.has('system:user:manage')
const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }, { pattern: /^[A-Za-z0-9_]{3,30}$/, message: '账号须为 3–30 位字母、数字或下划线', trigger: 'blur' }],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }, { max: 50, message: '姓名不能超过 50 个字符', trigger: 'blur' }],
  userType: [{ required: true, message: '请选择账号类型', trigger: 'change' }],
  phone: [{ pattern: /^$|^[0-9+\-]{6,20}$/, message: '联系电话格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}
let seq = 0
async function load() {
  const token = ++seq; loading.value = true
  try { const data: any = await get('/system/users', { page: page.value, size: size.value, keyword: filters.keyword.trim() || undefined, userType: filters.userType || undefined, status: filters.status }); if (token !== seq) return; list.value = data.records; total.value = data.total } catch { /* handled */ } finally { if (token === seq) loading.value = false }
}
function search() { page.value = 1; load() }
function reset() { Object.assign(filters, { keyword: '', userType: '', status: undefined }); search() }
function openCreate() { editingId.value = null; Object.assign(form, { username: '', realName: '', userType: 'STUDENT', phone: '', email: '', status: 1 }); dialogVisible.value = true; setTimeout(() => formRef.value?.clearValidate(), 0) }
function openEdit(row: any) { editingId.value = row.id; Object.assign(form, { username: row.username, realName: row.realName, userType: row.userType, phone: row.phone || '', email: row.email || '', status: row.status }); dialogVisible.value = true; setTimeout(() => formRef.value?.clearValidate(), 0) }
async function save() {
  const valid = await formRef.value?.validate().catch(() => false); if (!valid) return
  saving.value = true
  try {
    const payload = { ...form, username: form.username.trim(), realName: form.realName.trim(), phone: form.phone.trim(), email: form.email.trim() }
    if (editingId.value) { await put(`/system/users/${editingId.value}`, payload); ElMessage.success('用户信息已更新') }
    else { const data: any = await post('/system/users', payload); await ElMessageBox.alert(`账号 ${payload.username} 创建成功，初始密码为：${data.initialPassword}。请通知用户首次登录后及时修改密码。`, '用户创建成功', { confirmButtonText: '我知道了', type: 'success' }) }
    dialogVisible.value = false; await load()
  } catch { /* handled */ } finally { saving.value = false }
}
async function toggleStatus(row: any) {
  const next = row.status === 1 ? 0 : 1
  const ok = await ElMessageBox.confirm(`确定${next === 1 ? '启用' : '禁用'}账号“${row.username}”吗？${next === 0 ? '禁用后该用户的现有登录会话将立即失效。' : ''}`, '状态变更确认', { type: 'warning', confirmButtonText: '确认', cancelButtonText: '取消' }).catch(() => null)
  if (ok !== 'confirm') return
  try { await put(`/system/users/${row.id}/status`, { status: next }); ElMessage.success(next === 1 ? '账号已启用' : '账号已禁用'); await load() } catch { /* handled */ }
}
async function resetPassword(row: any) {
  const ok = await ElMessageBox.confirm(`确定将账号“${row.username}”的密码重置为初始密码吗？`, '重置密码', { type: 'warning', confirmButtonText: '确认重置', cancelButtonText: '取消' }).catch(() => null)
  if (ok !== 'confirm') return
  try { const data: any = await put(`/system/users/${row.id}/reset-password`); await ElMessageBox.alert(`账号 ${row.username} 的密码已重置为：${data.initialPassword}`, '重置成功', { confirmButtonText: '我知道了', type: 'success' }) } catch { /* handled */ }
}
onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-head"><div><h2>用户管理</h2><p>统一维护管理员、教师与学生账号；禁用账号后旧令牌会因状态校验立即失效。</p></div><div class="page-actions"><el-button v-if="canManage()" type="primary" @click="openCreate">新增用户</el-button></div></div>
    <div class="panel">
      <div class="toolbar">
        <el-input v-model="filters.keyword" class="wide" placeholder="搜索账号 / 姓名 / 电话" clearable @keyup.enter="search" @clear="search" />
        <el-select v-model="filters.userType" placeholder="账号类型" clearable @change="search"><el-option label="管理员" value="ADMIN" /><el-option label="教师" value="TEACHER" /><el-option label="学生" value="STUDENT" /></el-select>
        <el-select v-model="filters.status" placeholder="账号状态" clearable @change="search"><el-option label="启用" :value="1" /><el-option label="停用" :value="0" /></el-select>
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="reset">重置</el-button>
      </div>
      <el-table v-loading="loading" :data="list" stripe empty-text="暂无用户数据">
        <el-table-column prop="id" label="ID" width="65" align="center" />
        <el-table-column prop="username" label="登录账号" min-width="125"><template #default="{ row }"><strong class="mono">{{ row.username }}</strong><div v-if="row.id === auth.user?.id" class="cell-sub">当前登录</div></template></el-table-column>
        <el-table-column prop="realName" label="姓名" width="105" />
        <el-table-column prop="userType" label="账号类型" width="95" align="center"><template #default="{ row }"><el-tag size="small" :type="row.userType === 'ADMIN' ? 'danger' : row.userType === 'TEACHER' ? 'warning' : 'primary'" effect="light">{{ roleLabels[row.userType] || row.userType }}</el-tag></template></el-table-column>
        <el-table-column prop="roleName" label="所属角色" min-width="110" />
        <el-table-column prop="phone" label="联系电话" width="125" />
        <el-table-column prop="email" label="电子邮箱" min-width="185" show-overflow-tooltip />
        <el-table-column prop="status" label="状态" width="80" align="center"><template #default="{ row }"><el-tag size="small" :type="row.status === 1 ? 'success' : 'info'" effect="plain">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template></el-table-column>
        <el-table-column prop="lastLoginAt" label="最近登录" width="170"><template #default="{ row }">{{ row.lastLoginAt || '从未登录' }}</template></el-table-column>
        <el-table-column v-if="canManage()" label="操作" width="205" fixed="right" align="center">
          <template #default="{ row }"><el-button link type="primary" @click="openEdit(row)">编辑</el-button><el-button link :type="row.status === 1 ? 'warning' : 'success'" :disabled="row.id === auth.user?.id" @click="toggleStatus(row)">{{ row.status === 1 ? '禁用' : '启用' }}</el-button><el-button link type="danger" :disabled="row.id === auth.user?.id" @click="resetPassword(row)">重置密码</el-button></template>
        </el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" v-model:page-size="size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next, jumper" background @current-change="load" @size-change="() => { page = 1; load() }" /></div>
    </div>

    <el-dialog v-model="dialogVisible" :title="editingId ? '编辑用户' : '新增用户'" width="580px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top">
        <div class="form-grid">
          <el-form-item label="登录账号" prop="username"><el-input v-model="form.username" maxlength="30" :disabled="editingId === 1" placeholder="3–30 位字母、数字或下划线" /></el-form-item>
          <el-form-item label="姓名" prop="realName"><el-input v-model="form.realName" maxlength="50" /></el-form-item>
          <el-form-item label="账号类型" prop="userType"><el-select v-model="form.userType" style="width: 100%" :disabled="!!editingId"><el-option label="管理员" value="ADMIN" /><el-option label="教师" value="TEACHER" /><el-option label="学生" value="STUDENT" /></el-select><div class="cell-sub">账号创建后不可变更类型，以保证角色与业务档案一致</div></el-form-item>
          <el-form-item label="账号状态" prop="status"><el-radio-group v-model="form.status" :disabled="editingId === 1"><el-radio-button :value="1">启用</el-radio-button><el-radio-button :value="0">停用</el-radio-button></el-radio-group></el-form-item>
          <el-form-item label="联系电话" prop="phone"><el-input v-model="form.phone" maxlength="20" placeholder="可选" /></el-form-item>
          <el-form-item label="电子邮箱" prop="email"><el-input v-model="form.email" maxlength="100" placeholder="可选" /></el-form-item>
        </div>
        <div v-if="!editingId" class="hint-box">新账号将按所选类型自动绑定对应角色，初始密码为 <strong>Grade@123</strong>，创建成功后会再次提示。</div>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>