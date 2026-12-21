<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import ChartBox from '@/components/ChartBox.vue'
import { get } from '@/api/http'
import { auditActionLabels, formatScore, statusLabels, markLabels } from '@/types'
import { User, Reading, Grid, CircleCheck, Warning, Refresh, TrendCharts, Medal, Clock, School } from '@element-plus/icons-vue'

const auth = useAuthStore()
const router = useRouter()
const loading = ref(true)
const role = computed(() => auth.user?.userType || 'STUDENT')
const greeting = computed(() => {
  const h = new Date().getHours()
  return h < 6 ? '夜深了' : h < 12 ? '上午好' : h < 18 ? '下午好' : '晚上好'
})
const state = reactive<any>({ overview: {}, analysis: {}, trend: [], ranking: [], summary: {}, scores: [], classes: [], pendingReview: [], pendingChanges: [], audits: [] })

const cards = computed(() => {
  const o = state.overview || {}
  if (role.value === 'ADMIN') return [
    { label: '在册学生', value: o.studentCount ?? '—', unit: '人', sub: `教师 ${o.teacherCount ?? '—'} 人 · 课程 ${o.courseCount ?? '—'} 门`, icon: User, color: '#2d7ba5' },
    { label: '教学班总数', value: o.teachingClassCount ?? '—', unit: '个', sub: `行政班 ${o.classCount ?? '—'} 个 · 当前学期 ${o.currentSemesterCount ?? '—'} 个`, icon: Grid, color: '#488e7a' },
    { label: '已通过成绩', value: o.approvedScoreCount ?? '—', unit: '条', sub: `待审核教学班 ${o.pendingReviewCount ?? '—'} 个`, icon: CircleCheck, color: '#c18a3e' },
    { label: '待处理事项', value: (Number(o.pendingReviewCount || 0) + Number(o.pendingChangeCount || 0)), unit: '项', sub: `成绩审核 ${o.pendingReviewCount ?? 0} · 变更审批 ${o.pendingChangeCount ?? 0}`, icon: Warning, color: '#ba6058' }
  ]
  if (role.value === 'TEACHER') return [
    { label: '本人教学班', value: o.teachingClassCount ?? '—', unit: '个', sub: `草稿 ${o.draftClassCount ?? 0} 个 · 名单学生 ${o.studentCount ?? 0} 人`, icon: Grid, color: '#2d7ba5' },
    { label: '待审核成绩', value: o.submittedScoreCount ?? '—', unit: '条', sub: '已提交并锁定，等待教务审核', icon: Clock, color: '#c18a3e' },
    { label: '已通过成绩', value: o.approvedScoreCount ?? '—', unit: '条', sub: '审核通过后学生方可查询', icon: CircleCheck, color: '#488e7a' },
    { label: '待审批变更', value: o.pendingChangeCount ?? '—', unit: '项', sub: '本人提交的成绩变更申请', icon: Refresh, color: '#ba6058' }
  ]
  return [
    { label: '已出成绩课程', value: o.scoredCourseCount ?? '—', unit: '门', sub: `已选课程 ${o.courseCount ?? 0} 门`, icon: Reading, color: '#2d7ba5' },
    { label: '平均学分绩点', value: state.summary.gpa ?? '—', unit: 'GPA', sub: `加权平均分 ${formatScore(state.summary.weightedAverage)}`, icon: Medal, color: '#c18a3e' },
    { label: '平均成绩', value: o.averageScore ?? '—', unit: '分', sub: `已获学分 ${state.summary.earnedCredits ?? 0}`, icon: TrendCharts, color: '#488e7a' },
    { label: '课程通过率', value: o.passRate ?? '—', unit: '%', sub: `通过 ${o.passCount ?? 0} / 计分 ${o.countForPass ?? 0} 门`, icon: CircleCheck, color: '#6b72af' }
  ]
})

const bins = computed(() => state.analysis?.bins || [])
const distributionOption = computed(() => ({
  color: ['#2e789f'],
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 42, right: 22, top: 28, bottom: 42 },
  xAxis: { type: 'category', data: bins.value.map((b: any) => b.label.replace(/（.*）/, '')), axisLine: { lineStyle: { color: '#d8e2e9' } }, axisLabel: { color: '#62788a', fontSize: 11 } },
  yAxis: { type: 'value', name: '人次', nameTextStyle: { color: '#8797a4' }, splitLine: { lineStyle: { color: '#edf2f5' } }, axisLabel: { color: '#7c8d9a' } },
  series: [{ type: 'bar', data: bins.value.map((b: any) => b.count), barMaxWidth: 44, itemStyle: { borderRadius: [7, 7, 0, 0], color: { type: 'linear', x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: '#3a88b0' }, { offset: 1, color: '#9bc4d9' }] } }, label: { show: true, position: 'top', color: '#3d5c72', fontWeight: 600 } }]
}))
const trendOption = computed(() => ({
  color: ['#2d7ba5', '#c18a3e'],
  tooltip: { trigger: 'axis' },
  legend: { top: 2, right: 8, itemWidth: 14, textStyle: { color: '#63798a' } },
  grid: { left: 44, right: 20, top: 42, bottom: 44 },
  xAxis: { type: 'category', data: state.trend.map((x: any) => x.semesterName.replace('学年', '\n')), axisLabel: { color: '#657b8c', fontSize: 11, lineHeight: 15 }, axisLine: { lineStyle: { color: '#d8e2e9' } } },
  yAxis: [{ type: 'value', name: '均分', min: 0, max: 100, splitLine: { lineStyle: { color: '#edf2f5' } }, axisLabel: { color: '#7c8d9a' } }, { type: 'value', name: '比例%', min: 0, max: 100, splitLine: { show: false }, axisLabel: { color: '#7c8d9a' } }],
  series: [
    { name: '平均分', type: 'line', smooth: true, symbolSize: 8, data: state.trend.map((x: any) => x.avgScore), lineStyle: { width: 3 }, areaStyle: { opacity: .08 } },
    { name: '及格率', type: 'line', yAxisIndex: 1, smooth: true, symbolSize: 7, data: state.trend.map((x: any) => x.passRate), lineStyle: { width: 2, type: 'dashed' } }
  ]
}))
const marksOption = computed(() => ({
  color: ['#3e82a7', '#d09b50', '#9aa8b3', '#c4635b'],
  tooltip: { trigger: 'item', formatter: '{b}：{c} 人次（{d}%）' },
  legend: { bottom: 0, itemWidth: 12, textStyle: { color: '#657b8c' } },
  series: [{ type: 'pie', radius: ['48%', '70%'], center: ['50%', '44%'], avoidLabelOverlap: true, padAngle: 2, itemStyle: { borderRadius: 5 }, label: { formatter: '{b}\n{c}', color: '#536b7d', fontSize: 11 }, data: (state.analysis?.marks || []).filter((m: any) => Number(m.value) > 0) }]
}))
const hasTrend = computed(() => state.trend.length > 0)
const hasDist = computed(() => bins.value.some((b: any) => Number(b.count) > 0))
const hasMarks = computed(() => (state.analysis?.marks || []).some((m: any) => Number(m.value) > 0))

async function load() {
  loading.value = true
  try {
    if (role.value === 'ADMIN') {
      const [overview, analysis, trend, pendingReview, pendingChanges, audits] = await Promise.all([
        get('/statistics/overview'), get('/statistics/analysis'), get('/statistics/trend'),
        get('/scores/review/pending', { page: 1, size: 5 }), get('/change-requests', { page: 1, size: 5, status: 'PENDING' }), get('/logs/audit', { page: 1, size: 5 })
      ])
      Object.assign(state, { overview, analysis, trend, pendingReview: pendingReview.records || [], pendingChanges: pendingChanges.records || [], audits: audits.records || [] })
    } else if (role.value === 'TEACHER') {
      const [overview, analysis, trend, classes, pendingChanges] = await Promise.all([
        get('/statistics/overview'), get('/statistics/analysis'), get('/statistics/trend'),
        get('/teaching-classes', { page: 1, size: 6 }), get('/change-requests', { page: 1, size: 5, status: 'PENDING' })
      ])
      Object.assign(state, { overview, analysis, trend, classes: classes.records || [], pendingChanges: pendingChanges.records || [] })
    } else {
      const [overview, analysis, trend, summary, scores] = await Promise.all([
        get('/statistics/overview'), get('/statistics/analysis'), get('/statistics/trend'), get('/scores/my/summary'), get('/scores/my', { page: 1, size: 6 })
      ])
      Object.assign(state, { overview, analysis, trend, summary, scores: scores.records || [] })
    }
  } catch { /* 错误由拦截器提示 */ } finally { loading.value = false }
}
onMounted(load)
</script>

<template>
  <div class="page dashboard">
    <section class="welcome">
      <div>
        <div class="eyebrow">WORKBENCH · {{ role }}</div>
        <h2>{{ greeting }}，{{ auth.user?.realName }}</h2>
        <p v-if="role === 'ADMIN'">全局教务数据与待办一览。今天有 <strong>{{ state.overview.pendingReviewCount || 0 }}</strong> 个教学班等待成绩审核，<strong>{{ state.overview.pendingChangeCount || 0 }}</strong> 条成绩变更申请等待审批。</p>
        <p v-else-if="role === 'TEACHER'">欢迎回到教学工作台。请关注成绩录入窗口与退回整改任务，所有已通过成绩的修改均须发起变更申请。</p>
        <p v-else>这里汇总你的已发布成绩与学业表现。统计结果仅基于审核通过且已发布的课程成绩。</p>
      </div>
      <div class="welcome-date"><span>2026—2027 学年</span><strong>第一学期</strong><small>数据实时来自教务数据库</small></div>
    </section>

    <div class="metric-grid" v-loading="loading">
      <article v-for="c in cards" :key="c.label" class="metric-card">
        <div class="metric-icon" :style="{ background: c.color + '18', color: c.color }"><el-icon :size="23"><component :is="c.icon" /></el-icon></div>
        <div class="metric-body"><span>{{ c.label }}</span><div><strong>{{ c.value }}</strong><em>{{ c.unit }}</em></div><small>{{ c.sub }}</small></div>
      </article>
    </div>

    <div class="dash-grid">
      <section class="panel chart-panel">
        <div class="panel-head"><div><h3>成绩分布</h3><p>已通过且非缓考成绩的分数段人次</p></div><el-tag round effect="plain">计分 {{ state.analysis.counted ?? '—' }} 人次</el-tag></div>
        <ChartBox :option="distributionOption" :loading="loading" :empty="!hasDist" height="270px" />
      </section>
      <section class="panel chart-panel">
        <div class="panel-head"><div><h3>学期成绩趋势</h3><p>平均分与及格率跨学期变化</p></div></div>
        <ChartBox :option="trendOption" :loading="loading" :empty="!hasTrend" height="270px" />
      </section>
    </div>

    <div class="dash-grid lower">
      <section class="panel chart-panel marks-panel">
        <div class="panel-head"><div><h3>成绩标记构成</h3><p>正常、缺考、缓考与作弊记录</p></div></div>
        <ChartBox :option="marksOption" :loading="loading" :empty="!hasMarks" height="245px" />
      </section>

      <section v-if="role === 'ADMIN'" class="panel list-panel">
        <div class="panel-head"><div><h3>待办与动态</h3><p>需要及时处理的教务事项</p></div><el-button text type="primary" @click="router.push('/teaching/review')">进入审核</el-button></div>
        <div v-if="state.pendingReview.length" class="todo-list">
          <button v-for="r in state.pendingReview" :key="'r'+r.id" class="todo-item" @click="router.push('/teaching/review')"><span class="todo-mark orange">审</span><div><strong>{{ r.courseName }} · {{ r.teacherName }}</strong><small>{{ r.code }} · 提交 {{ r.submittedCount }} 条 · {{ r.submittedAt || '—' }}</small></div><el-tag size="small" type="warning" effect="light">待审核</el-tag></button>
        </div>
        <div v-if="state.pendingChanges.length" class="todo-list">
          <button v-for="r in state.pendingChanges" :key="'c'+r.id" class="todo-item" @click="router.push('/change-requests')"><span class="todo-mark blue">变</span><div><strong>{{ r.studentName }} · {{ r.courseName }}</strong><small>{{ r.oldTotalScore }} → {{ r.newTotalScore }} 分 · {{ r.reason }}</small></div><el-tag size="small" type="warning" effect="light">待审批</el-tag></button>
        </div>
        <el-empty v-if="!state.pendingReview.length && !state.pendingChanges.length" description="当前没有待办事项" :image-size="66" />
      </section>

      <section v-if="role === 'TEACHER'" class="panel list-panel">
        <div class="panel-head"><div><h3>我的教学班</h3><p>最近的教学班与进度</p></div><el-button text type="primary" @click="router.push('/teaching/classes')">查看全部</el-button></div>
        <div class="class-list">
          <div v-for="c in state.classes" :key="c.id" class="class-row">
            <div class="class-badge">{{ c.courseName.slice(0, 1) }}</div>
            <div class="class-info"><strong>{{ c.courseName }}</strong><small>{{ c.code }} · {{ c.semesterName }}</small><div class="progress-line"><i :style="{ width: Math.min(100, c.rosterCount ? c.scoreCount / c.rosterCount * 100 : 0) + '%' }" /></div></div>
            <div class="class-action"><span>{{ c.scoreCount }}/{{ c.rosterCount }} 已录</span><el-button v-if="c.status === 'PUBLISHED'" size="small" type="primary" plain @click="router.push({ path: '/teaching/entry', query: { tc: c.id } })">进入录入</el-button></div>
          </div>
          <el-empty v-if="!state.classes.length" description="暂无教学班" :image-size="66" />
        </div>
      </section>

      <section v-if="role === 'STUDENT'" class="panel list-panel">
        <div class="panel-head"><div><h3>最近成绩</h3><p>已审核通过并发布的课程</p></div><el-button text type="primary" @click="router.push('/scores')">查看全部</el-button></div>
        <el-table :data="state.scores" size="small" empty-text="暂无已发布成绩">
          <el-table-column prop="courseName" label="课程" min-width="140"><template #default="{ row }"><strong>{{ row.courseName }}</strong><div class="cell-sub">{{ row.courseCode }} · {{ row.credit }} 学分</div></template></el-table-column>
          <el-table-column prop="totalScore" label="总评" width="78" align="center"><template #default="{ row }"><span class="amount">{{ formatScore(row.totalScore) }}</span></template></el-table-column>
          <el-table-column prop="gradePoint" label="绩点" width="70" align="center" />
          <el-table-column label="结果" width="74" align="center"><template #default="{ row }"><el-tag size="small" :type="row.passed ? 'success' : 'danger'" effect="light">{{ row.passed ? '通过' : markLabels[row.mark] || '未通过' }}</el-tag></template></el-table-column>
        </el-table>
      </section>
    </div>

    <section v-if="role === 'ADMIN'" class="panel audit-panel">
      <div class="panel-head"><div><h3>最近成绩审计</h3><p>成绩状态流转与变更留痕</p></div><el-button text type="primary" @click="router.push('/logs/audit')">全部审计日志</el-button></div>
      <el-table :data="state.audits" size="small" empty-text="暂无审计记录">
        <el-table-column prop="createdAt" label="时间" width="170" />
        <el-table-column prop="studentName" label="学生" width="110"><template #default="{ row }">{{ row.studentName }}<div class="cell-sub">{{ row.studentNo }}</div></template></el-table-column>
        <el-table-column prop="action" label="动作" width="110"><template #default="{ row }"><el-tag size="small" effect="plain">{{ auditActionLabels[row.action] || row.action }}</el-tag></template></el-table-column>
        <el-table-column prop="afterValue" label="变更后内容" min-width="250" show-overflow-tooltip />
        <el-table-column prop="operatorName" label="操作人" width="110" />
        <el-table-column prop="reason" label="原因/说明" min-width="160" show-overflow-tooltip />
      </el-table>
    </section>
    <section v-if="role === 'TEACHER' && state.pendingChanges.length" class="panel audit-panel">
      <div class="panel-head"><div><h3>成绩变更申请进度</h3><p>待审批申请不会改变当前成绩</p></div><el-button text type="primary" @click="router.push('/change-requests')">查看全部</el-button></div>
      <el-table :data="state.pendingChanges" size="small">
        <el-table-column prop="studentName" label="学生" width="120" />
        <el-table-column prop="courseName" label="课程" min-width="150" />
        <el-table-column label="总分变化" width="130"><template #default="{ row }">{{ row.oldTotalScore }} → {{ row.newTotalScore }}</template></el-table-column>
        <el-table-column prop="reason" label="申请理由" min-width="220" show-overflow-tooltip />
        <el-table-column prop="createdAt" label="申请时间" width="170" />
      </el-table>
    </section>
  </div>
</template>

<style scoped>
.welcome { display: flex; justify-content: space-between; align-items: center; gap: 24px; padding: 25px 28px; border-radius: 18px; color: #fff; background: linear-gradient(120deg, #133e5b 0%, #236a91 68%, #3583a5 100%); box-shadow: 0 12px 32px rgba(25,72,102,.16); position: relative; overflow: hidden; margin-bottom: 18px; }
.welcome::after { content: ""; position: absolute; width: 260px; height: 260px; right: -80px; top: -120px; border-radius: 50%; border: 48px solid rgba(255,255,255,.07); }
.welcome > * { position: relative; z-index: 1; }
.eyebrow { font-size: 10px; letter-spacing: .18em; color: rgba(255,255,255,.5); margin-bottom: 8px; }
.welcome h2 { margin: 0 0 8px; font-size: 24px; letter-spacing: .02em; }
.welcome p { margin: 0; color: rgba(255,255,255,.76); font-size: 13px; line-height: 1.7; max-width: 800px; }
.welcome p strong { color: #f3ca8d; }
.welcome-date { text-align: right; padding-left: 22px; border-left: 1px solid rgba(255,255,255,.2); white-space: nowrap; }
.welcome-date span, .welcome-date small { display: block; color: rgba(255,255,255,.62); font-size: 11px; }
.welcome-date strong { display: block; font-size: 19px; margin: 5px 0; }
.metric-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; margin-bottom: 18px; }
.metric-card { background: #fff; border: 1px solid rgba(226,233,239,.86); border-radius: 14px; padding: 18px; display: flex; gap: 13px; box-shadow: 0 6px 20px rgba(29,62,88,.055); min-width: 0; }
.metric-icon { width: 43px; height: 43px; border-radius: 12px; display: grid; place-items: center; flex: 0 0 43px; }
.metric-body { min-width: 0; }
.metric-body > span { color: #6f8291; font-size: 12px; }
.metric-body div { display: flex; align-items: baseline; gap: 4px; margin: 3px 0 4px; }
.metric-body strong { font-size: 27px; line-height: 1; color: #183c54; font-variant-numeric: tabular-nums; }
.metric-body em { font-style: normal; font-size: 11px; color: #7c8e9b; }
.metric-body small { display: block; color: #8a9aa6; font-size: 10px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.dash-grid { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 18px; margin-bottom: 18px; }
.dash-grid.lower { grid-template-columns: minmax(300px, .78fr) minmax(0, 1.22fr); }
.panel-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 10px; margin-bottom: 8px; }
.panel-head h3 { margin: 0; font-size: 15px; color: #24465d; }
.panel-head p { margin: 4px 0 0; color: var(--jx-muted); font-size: 11px; }
.todo-list { display: flex; flex-direction: column; gap: 7px; }
.todo-item { width: 100%; border: 1px solid #e7edf2; background: #fafcfd; border-radius: 10px; padding: 9px 10px; display: flex; align-items: center; gap: 10px; text-align: left; cursor: pointer; color: inherit; }
.todo-item:hover { border-color: #b9d5e5; background: #f5fafc; }
.todo-mark { width: 30px; height: 30px; border-radius: 9px; display: grid; place-items: center; font-size: 12px; font-weight: 700; flex: 0 0 30px; }
.todo-mark.orange { background: #fff2dd; color: #bf7b2c; }
.todo-mark.blue { background: #e8f2f8; color: #2a7098; }
.todo-item div { flex: 1; min-width: 0; }
.todo-item strong { display: block; font-size: 12px; color: #304f63; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.todo-item small { display: block; margin-top: 3px; font-size: 10px; color: #8393a0; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.class-list { display: flex; flex-direction: column; gap: 10px; max-height: 285px; overflow-y: auto; padding-right: 3px; }
.class-row { display: flex; align-items: center; gap: 11px; padding: 10px; border-radius: 11px; background: #f8fafc; border: 1px solid #e9eff3; }
.class-badge { width: 36px; height: 36px; flex: 0 0 36px; border-radius: 10px; background: #e3eff6; color: #23698f; display: grid; place-items: center; font-weight: 700; }
.class-info { flex: 1; min-width: 0; }
.class-info strong { display: block; font-size: 13px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.class-info small { display: block; font-size: 10px; color: #8495a2; margin: 3px 0 6px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.progress-line { height: 4px; background: #e6edf1; border-radius: 9px; overflow: hidden; }
.progress-line i { display: block; height: 100%; background: linear-gradient(90deg, #2b769e, #64a9c7); border-radius: 9px; }
.class-action { display: flex; flex-direction: column; align-items: flex-end; gap: 5px; font-size: 10px; color: #8293a0; white-space: nowrap; }
.audit-panel { margin-top: 0; }
@media (max-width: 1200px) { .metric-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 960px) { .dash-grid, .dash-grid.lower { grid-template-columns: 1fr; } }
@media (max-width: 700px) { .welcome { align-items: flex-start; padding: 20px; } .welcome-date { display: none; } .metric-grid { grid-template-columns: 1fr 1fr; gap: 10px; } .metric-card { padding: 13px; gap: 9px; } .metric-icon { width: 36px; height: 36px; flex-basis: 36px; } .metric-body strong { font-size: 22px; } .metric-body small { display: none; } }
</style>