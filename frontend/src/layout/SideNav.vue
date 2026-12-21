<script setup lang="ts">
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { DataBoard, User, UserFilled, School, Collection, OfficeBuilding, Avatar, Postcard, Reading, Calendar, Grid, EditPen, Finished, Search, TrendCharts, Refresh, Document, Tickets, Setting } from '@element-plus/icons-vue'

defineProps<{ collapsed?: boolean }>()
const emit = defineEmits<{ (e: 'navigate'): void }>()
const auth = useAuthStore()
const route = useRoute()
const iconMap: Record<string, any> = { DataBoard, User, UserFilled, School, Collection, OfficeBuilding, Avatar, Postcard, Reading, Calendar, Grid, EditPen, Finished, Search, TrendCharts, Refresh, Document, Tickets, Setting }
const menus = computed(() => (auth.user?.menus || [])
  .filter((m) => m.type === 'MENU' && m.path)
  .filter((m) => !(m.code === 'score:entry' && auth.user?.userType !== 'TEACHER'))
  .sort((a, b) => (a.sortNo || 0) - (b.sortNo || 0)))
</script>

<template>
  <div class="side-nav" :class="{ collapsed }">
    <router-link to="/dashboard" class="brand" @click="emit('navigate')">
      <div class="brand-seal">成</div>
      <div v-show="!collapsed" class="brand-text">
        <strong>教务平台</strong>
        <span>GRADE SYSTEM</span>
      </div>
    </router-link>
    <div v-if="!collapsed" class="nav-caption">功能导航</div>
    <nav class="nav-list">
      <router-link v-for="m in menus" :key="m.code" :to="m.path!" class="nav-item" :class="{ active: route.path === m.path }" :title="collapsed ? m.name : ''" @click="emit('navigate')">
        <el-icon :size="18"><component :is="iconMap[m.icon || ''] || DataBoard" /></el-icon>
        <span v-show="!collapsed">{{ m.name }}</span>
      </router-link>
    </nav>
    <div v-show="!collapsed" class="nav-foot">
      <div class="dot" />
      <div>
        <strong>2026—2027 学年</strong>
        <span>第一学期 · 教务运行中</span>
      </div>
    </div>
  </div>
</template>

<style scoped>
.side-nav { height: 100%; min-height: 100vh; background: linear-gradient(180deg, #102f46 0%, #0d283c 100%); color: #fff; display: flex; flex-direction: column; padding: 0 12px 18px; overflow: hidden; }
.brand { height: 74px; display: flex; align-items: center; gap: 12px; padding: 0 10px; flex-shrink: 0; }
.brand-seal { width: 36px; height: 36px; flex: 0 0 36px; border-radius: 11px; background: linear-gradient(145deg, #d7a35e, #b5792d); display: grid; place-items: center; font-family: Georgia, "STSong", serif; font-size: 20px; font-weight: 700; box-shadow: 0 6px 16px rgba(0,0,0,.2); }
.brand-text { display: flex; flex-direction: column; white-space: nowrap; overflow: hidden; }
.brand-text strong { font-size: 17px; letter-spacing: .12em; }
.brand-text span { margin-top: 3px; color: rgba(255,255,255,.42); font-size: 9px; letter-spacing: .14em; }
.nav-caption { padding: 15px 14px 8px; font-size: 11px; color: rgba(255,255,255,.36); letter-spacing: .18em; white-space: nowrap; }
.nav-list { flex: 1; overflow-y: auto; overflow-x: hidden; display: flex; flex-direction: column; gap: 4px; scrollbar-width: none; }
.nav-list::-webkit-scrollbar { display: none; }
.nav-item { min-height: 44px; border-radius: 10px; display: flex; align-items: center; gap: 12px; padding: 0 13px; color: rgba(220,235,244,.72); transition: .18s; white-space: nowrap; font-size: 14px; }
.nav-item:hover { color: #fff; background: rgba(255,255,255,.07); }
.nav-item.active { color: #fff; background: linear-gradient(90deg, rgba(46,132,180,.72), rgba(46,132,180,.28)); box-shadow: inset 3px 0 0 #e1ae67; }
.collapsed .nav-item { justify-content: center; padding: 0; }
.nav-foot { margin-top: 12px; border-top: 1px solid rgba(255,255,255,.09); padding: 15px 10px 2px; display: flex; gap: 9px; align-items: flex-start; white-space: nowrap; }
.nav-foot .dot { margin-top: 5px; width: 7px; height: 7px; border-radius: 50%; background: #58c996; box-shadow: 0 0 0 4px rgba(88,201,150,.12); }
.nav-foot strong { display: block; font-size: 11px; font-weight: 500; color: rgba(255,255,255,.68); }
.nav-foot span { display: block; font-size: 10px; color: rgba(255,255,255,.34); margin-top: 4px; }
</style>