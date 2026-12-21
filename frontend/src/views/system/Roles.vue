<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, put } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { roleLabels } from '@/types'

const auth = useAuthStore()
const roles = ref<any[]>([]); const selectedId = ref<number | undefined>(); const tree = ref<any[]>([]); const treeRef = ref<any>(); const loading = ref(false); const saving = ref(false)
const canManage = computed(() => auth.has('system:role:manage'))
const selectedRole = computed(() => roles.value.find(r => r.id === selectedId.value))
const treeProps = computed(() => ({ label: 'name', children: 'children', disabled: () => selectedRole.value?.code === 'ADMIN' }))
let seq = 0
async function loadPermissions() {
  if (!selectedId.value) return
  const token = ++seq; loading.value = true
  try { const ids = await get<number[]>(`/system/roles/${selectedId.value}/permissions`); if (token !== seq) return; await nextTick(); treeRef.value?.setCheckedKeys(ids || [], false) } catch { /* handled */ } finally { if (token === seq) loading.value = false }
}
async function selectRole(id: number) { selectedId.value = id; await loadPermissions() }
async function load() {
  try { roles.value = await get('/system/roles'); if (!selectedId.value && roles.value.length) selectedId.value = roles.value[0].id; await nextTick(); await loadPermissions() } catch { /* handled */ }
}
async function save() {
  if (!selectedId.value || !selectedRole.value) return
  const ok = await ElMessageBox.confirm(`确定保存“${selectedRole.value.name}”角色的权限配置吗？权限变更将在用户下次进入或刷新页面后生效。`, '保存角色权限', { type: 'warning', confirmButtonText: '确认保存', cancelButtonText: '取消' }).catch(() => null)
  if (ok !== 'confirm') return
  saving.value = true
  try {
    const ids: number[] = treeRef.value?.getCheckedKeys(false) || []
    await put(`/system/roles/${selectedId.value}/permissions`, { permissionIds: ids }); ElMessage.success('角色权限已更新'); await load(); await auth.fetchMe()
  } catch { /* handled */ } finally { saving.value = false }
}
onMounted(async () => { try { tree.value = await get('/system/permissions/tree') } catch { /* handled */ }; await load() })
</script>

<template>
  <div class="page">
    <div class="page-head"><div><h2>角色与权限</h2><p>基于 RBAC 配置菜单与按钮权限。后端接口仍会强制校验权限与数据范围，前端隐藏仅用于交互体验。</p></div></div>
    <div class="roles-layout">
      <aside class="panel role-list">
        <h3>系统角色</h3>
        <button v-for="r in roles" :key="r.id" class="role-card" :class="{ active: r.id === selectedId }" @click="selectRole(r.id)">
          <span class="role-icon">{{ (roleLabels[r.code] || r.name).slice(0, 1) }}</span>
          <div><strong>{{ r.name }}</strong><small>{{ r.code }} · {{ r.userCount }} 名用户 · {{ r.permissionCount }} 项权限</small></div>
        </button>
        <div class="hint-box">内置管理员角色默认拥有全部 37 项权限，不允许收窄；教师与学生角色可按需调整。</div>
      </aside>
      <section class="panel permission-panel" v-loading="loading">
        <div class="perm-head">
          <div><h3>{{ selectedRole?.name || '选择角色' }} · 权限配置</h3><p>{{ selectedRole?.description || '从左侧选择角色查看并配置权限' }}；菜单权限与按钮权限独立勾选。</p></div>
          <el-button v-if="canManage && selectedRole" type="primary" :loading="saving" :disabled="selectedRole.code === 'ADMIN'" @click="save">保存权限配置</el-button>
        </div>
        <el-tree ref="treeRef" :data="tree" node-key="id" show-checkbox check-strictly default-expand-all :props="treeProps" class="perm-tree">
          <template #default="{ data }">
            <div class="perm-node"><el-tag size="small" :type="data.type === 'MENU' ? 'primary' : 'info'" effect="plain">{{ data.type === 'MENU' ? '菜单' : '按钮' }}</el-tag><span>{{ data.name }}</span><code>{{ data.code }}</code><span v-if="data.path" class="path">{{ data.path }}</span></div>
          </template>
        </el-tree>
      </section>
    </div>
  </div>
</template>

<style scoped>
.roles-layout { display: grid; grid-template-columns: 310px minmax(0, 1fr); gap: 18px; align-items: start; }
.role-list h3 { margin: 0 0 14px; font-size: 15px; color: #24465d; }
.role-card { width: 100%; display: flex; gap: 11px; align-items: center; text-align: left; border: 1px solid #e4ebf0; background: #fafcfd; border-radius: 12px; padding: 12px; margin-bottom: 9px; cursor: pointer; color: inherit; transition: .18s; }
.role-card:hover { border-color: #b8d4e3; background: #f4f9fc; }
.role-card.active { border-color: #6da4c1; background: #edf6fa; box-shadow: inset 3px 0 0 var(--jx-primary); }
.role-icon { width: 36px; height: 36px; flex: 0 0 36px; border-radius: 10px; display: grid; place-items: center; background: #e3eff6; color: #25698f; font-weight: 700; }
.role-card strong { display: block; font-size: 13px; }
.role-card small { display: block; margin-top: 4px; font-size: 10px; color: var(--jx-muted); }
.role-list .hint-box { margin-top: 15px; font-size: 11px; }
.perm-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 18px; padding-bottom: 14px; border-bottom: 1px solid var(--jx-border); margin-bottom: 10px; }
.perm-head h3 { margin: 0; font-size: 17px; color: #24465d; }
.perm-head p { margin: 5px 0 0; color: var(--jx-muted); font-size: 12px; }
.perm-tree { --el-tree-node-hover-bg-color: #f4f9fc; }
.perm-tree :deep(.el-tree-node__content) { height: 38px; border-radius: 8px; }
.perm-node { display: flex; align-items: center; gap: 9px; font-size: 13px; min-width: 0; }
.perm-node code { color: #7b8d9a; font-size: 11px; font-family: Consolas, monospace; }
.perm-node .path { color: #9baab4; font-size: 11px; margin-left: 6px; }
@media (max-width: 900px) { .roles-layout { grid-template-columns: 1fr; } .role-list { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; } .role-list h3, .role-list .hint-box { grid-column: 1 / -1; } .role-card { margin: 0; } .perm-node .path { display: none; } }
@media (max-width: 650px) { .role-list { grid-template-columns: 1fr; } .perm-head { flex-direction: column; } .perm-node code { display: none; } }
</style>