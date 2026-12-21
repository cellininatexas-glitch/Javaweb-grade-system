import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { get, post, put } from '@/api/http'

export interface MenuItem { id: number; code: string; name: string; type: string; path?: string; icon?: string; parentId?: number; sortNo?: number }
export interface UserInfo { id: number; username: string; realName: string; userType: string; phone?: string; email?: string; lastLoginAt?: string; permissions: string[]; menus: MenuItem[]; student?: any; teacher?: any }
function readSavedUser(): UserInfo | null {
  try { const raw = localStorage.getItem('grade_user'); return raw ? JSON.parse(raw) : null } catch { localStorage.removeItem('grade_user'); return null }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('grade_token') || '')
  const user = ref<UserInfo | null>(readSavedUser())
  const isLoggedIn = computed(() => !!token.value)
  const permissions = computed(() => new Set(user.value?.permissions || []))
  const has = (perm?: string) => !perm || permissions.value.has(perm)
  function persist() {
    token.value ? localStorage.setItem('grade_token', token.value) : localStorage.removeItem('grade_token')
    user.value ? localStorage.setItem('grade_user', JSON.stringify(user.value)) : localStorage.removeItem('grade_user')
  }
  async function login(username: string, password: string) {
    const data: any = await post('/auth/login', { username, password })
    token.value = data.token; user.value = data.user; persist()
    await fetchMe()
  }
  async function fetchMe() {
    if (!token.value) return null
    const data: any = await get('/auth/me')
    Object.assign(data, { permissions: data.permissions || [], menus: data.menus || [] })
    user.value = data; persist(); return data
  }
  async function updateProfile(payload: any) { await put('/auth/profile', payload); return fetchMe() }
  async function changePassword(payload: any) { await put('/auth/password', payload) }
  async function logout() { try { await post('/auth/logout') } catch { /* 本地退出仍继续 */ } token.value = ''; user.value = null; persist() }
  return { token, user, isLoggedIn, has, login, fetchMe, logout, updateProfile, changePassword }
})