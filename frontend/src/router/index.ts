import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const basePermissions: Record<string, string> = {
  colleges: 'base:college:list', majors: 'base:major:list', classes: 'base:class:list',
  students: 'base:student:list', teachers: 'base:teacher:list', courses: 'base:course:list', semesters: 'base:semester:list'
}
const routes = [
  { path: '/login', name: 'Login', component: () => import('@/views/Login.vue'), meta: { public: true, title: '登录' } },
  {
    path: '/', component: () => import('@/layout/MainLayout.vue'), redirect: '/dashboard',
    children: [
      { path: 'dashboard', component: () => import('@/views/Dashboard.vue'), meta: { title: '工作台', permission: 'dashboard:view' } },
      { path: 'system/users', component: () => import('@/views/system/Users.vue'), meta: { title: '用户管理', permission: 'system:user:list' } },
      { path: 'system/roles', component: () => import('@/views/system/Roles.vue'), meta: { title: '角色管理', permission: 'system:role:list' } },
      { path: 'base/:resource(colleges|majors|classes|students|teachers|courses|semesters)', component: () => import('@/views/base/CrudView.vue'), meta: { title: '基础数据' } },
      { path: 'teaching/classes', component: () => import('@/views/teaching/TeachingClasses.vue'), meta: { title: '教学班管理', permission: 'teaching:class:list' } },
      { path: 'teaching/entry', component: () => import('@/views/teaching/ScoreEntry.vue'), meta: { title: '成绩录入', permission: 'score:entry' } },
      { path: 'teaching/review', component: () => import('@/views/teaching/ScoreReview.vue'), meta: { title: '成绩审核', permission: 'score:review' } },
      { path: 'scores', component: () => import('@/views/scores/Scores.vue'), meta: { title: '成绩查询', permission: 'score:query' } },
      { path: 'statistics', component: () => import('@/views/stats/Statistics.vue'), meta: { title: '统计分析', permission: 'statistics:view' } },
      { path: 'change-requests', component: () => import('@/views/scores/ChangeRequests.vue'), meta: { title: '成绩变更', permission: 'score:change:list' } },
      { path: 'logs/operation', component: () => import('@/views/logs/OperationLogs.vue'), meta: { title: '操作日志', permission: 'log:operation:list' } },
      { path: 'logs/audit', component: () => import('@/views/logs/AuditLogs.vue'), meta: { title: '成绩审计', permission: 'log:audit:list' } },
      { path: 'profile', component: () => import('@/views/Profile.vue'), meta: { title: '个人中心', permission: 'profile:view' } },
      { path: '403', component: () => import('@/views/ErrorMessage.vue'), props: { code: '403', title: '暂无访问权限' }, meta: { title: '无权访问' } },
      { path: '404', component: () => import('@/views/ErrorMessage.vue'), props: { code: '404', title: '页面不存在' }, meta: { title: '页面不存在' } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/404' }
]
const router = createRouter({ history: createWebHistory(), routes, scrollBehavior: () => ({ top: 0 }) })
router.beforeEach(async (to) => {
  const auth = useAuthStore()
  document.title = `${to.meta.title || '大学成绩管理系统'} · 大学成绩管理系统`
  if (to.meta.public) return auth.isLoggedIn && to.path === '/login' ? '/dashboard' : true
  if (!auth.isLoggedIn) return { path: '/login', query: { redirect: to.fullPath } }
  if (!auth.user) { try { await auth.fetchMe() } catch { return '/login' } }
  const required = to.meta.permission ? String(to.meta.permission) : (to.params.resource ? basePermissions[String(to.params.resource)] : '')
  if (required && !auth.has(required)) return '/403'
  return true
})
export default router