<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import SideNav from './SideNav.vue'
import { Fold, Expand, Menu as MenuIcon, ArrowDown, SwitchButton, Setting } from '@element-plus/icons-vue'
import { roleLabels } from '@/types'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const collapsed = ref(false)
const drawerOpen = ref(false)
const isMobile = ref(false)
let media: MediaQueryList | null = null
const syncMedia = () => { isMobile.value = !!media?.matches; if (!isMobile.value) drawerOpen.value = false }
const pageTitle = computed(() => String(route.meta.title || '工作台'))
const roleText = computed(() => roleLabels[auth.user?.userType || ''] || auth.user?.userType || '')
const initials = computed(() => (auth.user?.realName || auth.user?.username || '用户').slice(0, 1))

onMounted(() => { media = window.matchMedia('(max-width: 1024px)'); syncMedia(); media.addEventListener('change', syncMedia) })
onBeforeUnmount(() => media?.removeEventListener('change', syncMedia))
async function onCommand(cmd: string) {
  if (cmd === 'profile') await router.push('/profile')
  if (cmd === 'logout') { await auth.logout(); await router.replace('/login') }
}
</script>

<template>
  <div class="app-layout">
    <aside v-if="!isMobile" class="desktop-side" :class="{ collapsed }"><SideNav :collapsed="collapsed" /></aside>
    <el-drawer v-model="drawerOpen" direction="ltr" size="250px" :with-header="false" class="mobile-drawer">
      <SideNav @navigate="drawerOpen = false" />
    </el-drawer>
    <div class="app-main">
      <header class="topbar">
        <div class="topbar-left">
          <el-button v-if="isMobile" text circle class="menu-btn" aria-label="打开导航" @click="drawerOpen = true"><el-icon :size="21"><MenuIcon /></el-icon></el-button>
          <el-button v-else text circle class="menu-btn" :aria-label="collapsed ? '展开侧栏' : '收起侧栏'" @click="collapsed = !collapsed"><el-icon :size="19"><Expand v-if="collapsed" /><Fold v-else /></el-icon></el-button>
          <div class="breadcrumb"><span class="muted">教务管理平台</span><i>/</i><strong>{{ pageTitle }}</strong></div>
        </div>
        <div class="topbar-right">
          <el-dropdown trigger="click" @command="onCommand">
            <button class="user-chip" type="button">
              <span class="avatar">{{ initials }}</span>
              <span class="user-meta"><strong>{{ auth.user?.realName || auth.user?.username }}</strong><small>{{ roleText }} · {{ auth.user?.username }}</small></span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile" :icon="Setting">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" :icon="SwitchButton" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>
      <main class="content-area"><router-view /></main>
    </div>
  </div>
</template>

<style scoped>
.app-layout { min-height: 100vh; display: flex; background: var(--jx-bg); }
.desktop-side { width: 224px; flex: 0 0 224px; transition: width .2s ease, flex-basis .2s ease; position: sticky; top: 0; height: 100vh; }
.desktop-side.collapsed { width: 66px; flex-basis: 66px; }
.app-main { flex: 1; min-width: 0; min-height: 100vh; display: flex; flex-direction: column; }
.topbar { height: 64px; flex: 0 0 64px; padding: 0 24px; background: rgba(255,255,255,.92); backdrop-filter: blur(10px); border-bottom: 1px solid var(--jx-border); display: flex; align-items: center; justify-content: space-between; position: sticky; top: 0; z-index: 20; }
.topbar-left, .topbar-right { display: flex; align-items: center; gap: 10px; min-width: 0; }
.menu-btn { color: #4f687b; }
.breadcrumb { display: flex; align-items: center; gap: 10px; font-size: 13px; white-space: nowrap; overflow: hidden; }
.breadcrumb i { color: #c4d0d9; font-style: normal; }
.breadcrumb strong { color: #28485e; font-weight: 600; overflow: hidden; text-overflow: ellipsis; }
.user-chip { border: 0; background: transparent; display: flex; align-items: center; gap: 10px; padding: 6px 8px; border-radius: 12px; cursor: pointer; color: #314e62; }
.user-chip:hover { background: #f2f6f9; }
.avatar { width: 34px; height: 34px; border-radius: 10px; display: grid; place-items: center; color: #fff; background: linear-gradient(145deg, #246890, #154460); font-weight: 700; }
.user-meta { display: flex; flex-direction: column; align-items: flex-start; line-height: 1.2; }
.user-meta strong { font-size: 13px; }
.user-meta small { font-size: 10px; color: var(--jx-muted); margin-top: 3px; }
.content-area { flex: 1; min-width: 0; }
:global(.mobile-drawer .el-drawer__body) { padding: 0; background: #0d283c; }
@media (max-width: 768px) {
  .topbar { padding: 0 10px; }
  .breadcrumb .muted, .breadcrumb i { display: none; }
  .user-meta { display: none; }
  .user-chip { gap: 4px; padding: 4px; }
}
</style>