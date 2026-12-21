<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import { roleLabels } from '@/types'

const auth = useAuthStore()
const profileRef = ref<FormInstance>()
const passwordRef = ref<FormInstance>()
const saving = ref(false)
const changing = ref(false)
const profile = reactive({ realName: '', phone: '', email: '' })
const password = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })

watch(() => auth.user, (u) => { if (u) { profile.realName = u.realName || ''; profile.phone = u.phone || ''; profile.email = u.email || '' } }, { immediate: true })
const profileRules: FormRules = {
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }, { max: 50, message: '姓名不能超过 50 个字符', trigger: 'blur' }],
  phone: [{ pattern: /^$|^[0-9+\-]{6,20}$/, message: '联系电话格式不正确', trigger: 'blur' }],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }]
}
const passwordRules: FormRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [{ required: true, message: '请输入新密码', trigger: 'blur' }, { pattern: /^(?=.*[A-Za-z])(?=.*\d).{8,32}$/, message: '须为 8–32 位且同时包含字母和数字', trigger: 'blur' }],
  confirmPassword: [{ required: true, message: '请再次输入新密码', trigger: 'blur' }, { validator: (_r: any, v: string, cb: any) => v === password.newPassword ? cb() : cb(new Error('两次输入的新密码不一致')), trigger: 'blur' }]
}
const role = computed(() => roleLabels[auth.user?.userType || ''] || '')
const linked = computed(() => auth.user?.student || auth.user?.teacher || null)
async function saveProfile() {
  const ok = await profileRef.value?.validate().catch(() => false); if (!ok) return
  saving.value = true
  try { await auth.updateProfile({ realName: profile.realName.trim(), phone: profile.phone.trim(), email: profile.email.trim() }); ElMessage.success('个人资料已更新') } catch { /* handled */ } finally { saving.value = false }
}
async function savePassword() {
  const ok = await passwordRef.value?.validate().catch(() => false); if (!ok) return
  changing.value = true
  try { await auth.changePassword({ oldPassword: password.oldPassword, newPassword: password.newPassword }); ElMessage.success('密码修改成功，下次登录请使用新密码'); passwordRef.value?.resetFields() } catch { /* handled */ } finally { changing.value = false }
}
</script>

<template>
  <div class="page">
    <div class="page-head"><div><h2>个人中心</h2><p>维护联系方式与登录密码，姓名修改后将同步到学生或教师业务档案。</p></div></div>
    <div class="profile-grid">
      <section class="panel identity">
        <div class="avatar-xl">{{ (auth.user?.realName || '用').slice(0, 1) }}</div>
        <h3>{{ auth.user?.realName }}</h3>
        <div class="role-pill">{{ role }}</div>
        <div class="identity-list">
          <div><span>登录账号</span><strong>{{ auth.user?.username }}</strong></div>
          <div><span>用户编号</span><strong>#{{ auth.user?.id }}</strong></div>
          <div><span>最近登录</span><strong>{{ auth.user?.lastLoginAt || '—' }}</strong></div>
          <template v-if="auth.user?.userType === 'STUDENT' && linked"><div><span>学号</span><strong>{{ linked.studentNo }}</strong></div><div><span>专业班级</span><strong>{{ linked.majorName }} · {{ linked.className }}</strong></div><div><span>入学年份</span><strong>{{ linked.enrollmentYear }} 年</strong></div></template>
          <template v-if="auth.user?.userType === 'TEACHER' && linked"><div><span>工号</span><strong>{{ linked.teacherNo }}</strong></div><div><span>所属学院</span><strong>{{ linked.collegeName }}</strong></div><div><span>职称</span><strong>{{ linked.title }}</strong></div></template>
        </div>
      </section>
      <div class="forms">
        <section class="panel">
          <div class="section-title"><h3>基本资料</h3><span>用于系统内展示与联系</span></div>
          <el-form ref="profileRef" :model="profile" :rules="profileRules" label-position="top">
            <div class="form-grid">
              <el-form-item label="姓名" prop="realName"><el-input v-model="profile.realName" maxlength="50" /></el-form-item>
              <el-form-item label="联系电话" prop="phone"><el-input v-model="profile.phone" maxlength="20" placeholder="可选" /></el-form-item>
              <el-form-item label="电子邮箱" prop="email" class="span-2"><el-input v-model="profile.email" maxlength="100" placeholder="可选" /></el-form-item>
            </div>
            <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
          </el-form>
        </section>
        <section v-if="auth.has('profile:password')" class="panel">
          <div class="section-title"><h3>修改密码</h3><span>新密码须为 8–32 位并同时包含字母和数字</span></div>
          <el-form ref="passwordRef" :model="password" :rules="passwordRules" label-position="top">
            <div class="form-grid">
              <el-form-item label="原密码" prop="oldPassword" class="span-2"><el-input v-model="password.oldPassword" type="password" show-password autocomplete="current-password" /></el-form-item>
              <el-form-item label="新密码" prop="newPassword"><el-input v-model="password.newPassword" type="password" show-password autocomplete="new-password" /></el-form-item>
              <el-form-item label="确认新密码" prop="confirmPassword"><el-input v-model="password.confirmPassword" type="password" show-password autocomplete="new-password" /></el-form-item>
            </div>
            <el-button type="primary" plain :loading="changing" @click="savePassword">确认修改密码</el-button>
          </el-form>
        </section>
      </div>
    </div>
  </div>
</template>

<style scoped>
.profile-grid { display: grid; grid-template-columns: 290px minmax(0, 1fr); gap: 18px; align-items: start; }
.identity { text-align: center; padding: 30px 22px; }
.avatar-xl { width: 78px; height: 78px; margin: 0 auto 14px; border-radius: 24px; display: grid; place-items: center; background: linear-gradient(145deg, #286e96, #143f5c); color: #fff; font-size: 32px; font-weight: 700; box-shadow: 0 10px 24px rgba(29,95,138,.22); }
.identity h3 { margin: 0 0 8px; font-size: 20px; color: #1d3c51; }
.role-pill { display: inline-block; padding: 4px 12px; border-radius: 99px; color: #1d5f8a; background: #e7f1f7; font-size: 12px; }
.identity-list { margin-top: 24px; text-align: left; border-top: 1px solid var(--jx-border); padding-top: 16px; display: flex; flex-direction: column; gap: 13px; }
.identity-list div { display: flex; flex-direction: column; gap: 3px; }
.identity-list span { color: var(--jx-muted); font-size: 11px; }
.identity-list strong { font-size: 13px; font-weight: 500; word-break: break-word; }
.forms { display: flex; flex-direction: column; gap: 18px; }
.section-title { display: flex; align-items: baseline; gap: 12px; margin-bottom: 16px; }
.section-title h3 { margin: 0; font-size: 16px; color: #25465c; }
.section-title span { color: var(--jx-muted); font-size: 12px; }
@media (max-width: 900px) { .profile-grid { grid-template-columns: 1fr; } .identity { text-align: left; } .avatar-xl { margin-left: 0; } }
</style>