<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { get, downloadFile } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import ChartBox from '@/components/ChartBox.vue'

const auth = useAuthStore()
const role = computed(() => auth.user?.userType || 'STUDENT')
const isAdmin = computed(() => role.value === 'ADMIN')
const isTeacher = computed(() => role.value === 'TEACHER')
const isStudent = computed(() => role.value === 'STUDENT')
const loading = ref(false), exporting = ref(false)
const options = reactive<any>({ semesters: [], courses: [], teachers: [], classes: [] })
const teachingClasses = ref<any[]>([])
const filters = reactive<any>({ semesterId: undefined, courseId: undefined, teacherId: undefined, classId: undefined, teachingClassId: undefined })
const overview = ref<any>({})
const analysis = ref<any>({ bins: [], marks: [] })
const ranking = ref<any[]>([])
const trend = ref<any[]>([])
const params = computed(() => ({
  semesterId: filters.semesterId || undefined,
  courseId: filters.courseId || undefined,
  teacherId: isAdmin.value ? (filters.teacherId || undefined) : undefined,
  classId: isAdmin.value ? (filters.classId || undefined) : undefined,
  teachingClassId: isStudent.value ? undefined : (filters.teachingClassId || undefined)
}))

const statCards = computed(() => {
  const o = overview.value
  if (isAdmin.value) return [
    { label: '学生总数', value: o.studentCount, sub: '在册学生' },
    { label: '教师总数', value: o.teacherCount, sub: '任课教师' },
    { label: '课程总数', value: o.courseCount, sub: '必修与选修' },
    { label: '教学班总数', value: o.teachingClassCount, sub: `${o.currentSemesterCount ?? 0} 个当前学期` },
    { label: '已通过成绩', value: o.approvedScoreCount, sub: '纳入统计口径' },
    { label: '待审核批次', value: o.pendingReviewCount, sub: '需教务审核' },
    { label: '待审变更', value: o.pendingChangeCount, sub: '成绩变更申请' }
  ]
  if (isTeacher.value) return [
    { label: '我的教学班', value: o.teachingClassCount, sub: '全部学期' },
    { label: '草稿/待完善', value: o.draftClassCount, sub: '尚未完成成绩提交' },
    { label: '覆盖学生', value: o.studentCount, sub: '本人教学班名单' },
    { label: '待审核成绩', value: o.submittedScoreCount, sub: '已提交待教务审核' },
    { label: '已通过成绩', value: o.approvedScoreCount, sub: '已生效成绩' },
    { label: '待审变更', value: o.pendingChangeCount, sub: '本人发起申请' }
  ]
  return [
    { label: '已出成绩课程', value: o.courseCount, sub: '已审核通过' },
    { label: '纳入统计课程', value: o.scoredCourseCount, sub: '不含缓考' },
    { label: '平均成绩', value: o.averageScore == null ? '—' : Number(o.averageScore).toFixed(2), sub: '百分制均分' },
    { label: '及格门数', value: `${o.passCount ?? 0} / ${o.countForPass ?? 0}`, sub: '正常成绩 ≥ 60' },
    { label: '及格率', value: `${o.passRate ?? 0}%`, sub: '及格门数 / 计分门数' }
  ]
})

const hasAnalysis = computed(() => Number(analysis.value.studentCount || 0) > 0)
const hasMarks = computed(() => (analysis.value.marks || []).some((x: any) => Number(x.value) > 0))
const scoreBarOption = computed<any>(() => ({
  color: ['#2b739b'],
  tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
  grid: { left: 42, right: 20, top: 20, bottom: 54 },
  xAxis: { type: 'category', data: (analysis.value.bins || []).map((x: any) => x.label), axisLabel: { interval: 0, rotate: 18, color: '#617686', fontSize: 11 } },
  yAxis: { type: 'value', name: '人数', minInterval: 1, splitLine: { lineStyle: { color: '#edf1f4' } } },
  series: [{ type: 'bar', barMaxWidth: 46, data: (analysis.value.bins || []).map((x: any) => x.count), itemStyle: { borderRadius: [7, 7, 0, 0] }, label: { show: true, position: 'top', color: '#39566a' } }]
}))
const markPieOption = computed<any>(() => ({
  color: ['#3d8b72', '#d99a45', '#7a91a5', '#c65852'],
  tooltip: { trigger: 'item', formatter: '{b}<br/>{c} 条（{d}%）' },
  legend: { bottom: 0, icon: 'circle' },
  series: [{ type: 'pie', radius: ['42%', '68%'], center: ['50%', '44%'], avoidLabelOverlap: true, label: { formatter: '{b}\n{c} 条' }, data: (analysis.value.marks || []).filter((x: any) => Number(x.value) > 0) }]
}))
const trendOption = computed<any>(() => ({
  color: ['#25678e', '#2f9b6a', '#d2923e'],
  tooltip: { trigger: 'axis' },
  legend: { top: 0 },
  grid: { left: 46, right: 28, top: 42, bottom: 34 },
  xAxis: { type: 'category', boundaryGap: false, data: trend.value.map((x: any) => x.semesterName), axisLabel: { color: '#617686' } },
  yAxis: [{ type: 'value', name: '分数', min: 0, max: 100, splitLine: { lineStyle: { color: '#edf1f4' } } }, { type: 'value', name: '比例%', min: 0, max: 100, splitLine: { show: false } }],
  series: [
    { name: '平均分', type: 'line', smooth: true, symbolSize: 7, data: trend.value.map((x: any) => Number(x.avgScore || 0)), areaStyle: { opacity: .08 } },
    { name: '及格率', type: 'line', yAxisIndex: 1, smooth: true, symbolSize: 7, data: trend.value.map((x: any) => Number(x.passRate || 0)) },
    { name: '优秀率', type: 'line', yAxisIndex: 1, smooth: true, symbolSize: 7, data: trend.value.map((x: any) => Number(x.excellentRate || 0)) }
  ]
}))

async function loadMeta() {
  Object.assign(options, await get('/base/options'))
  if (!isStudent.value) {
    const res: any = await get('/teaching-classes', { page: 1, size: 100 })
    teachingClasses.value = res.records || []
  }
}
async function loadStats() {
  loading.value = true
  try {
    const [ov, an, rk, tr]: any[] = await Promise.all([
      get('/statistics/overview'),
      get('/statistics/analysis', params.value),
      get('/statistics/ranking', params.value),
      get('/statistics/trend', params.value)
    ])
    overview.value = ov || {}; analysis.value = an || { bins: [], marks: [] }
    ranking.value = Array.isArray(rk) ? rk : (rk?.records || [])
    trend.value = Array.isArray(tr) ? tr : (tr?.records || [])
  } finally { loading.value = false }
}
function resetFilters() { Object.assign(filters, { semesterId: undefined, courseId: undefined, teacherId: undefined, classId: undefined, teachingClassId: undefined }); loadStats() }
async function exportReport() {
  exporting.value = true
  try {
    await downloadFile('/statistics/export', params.value, '统计报表.xlsx')
  } finally { exporting.value = false }
}
onMounted(async () => { await loadMeta(); await loadStats() })
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>统计分析</h2><p>{{ isStudent ? '查看本人已通过成绩的分数段、均分与学期变化趋势。' : (isTeacher ? '统计本人教学班已审核通过的成绩，可按学期、课程和教学班联动筛选。' : '汇总全校已审核通过的成绩，支持多维筛选、趋势对比与统计报表导出。') }}</p></div>
      <div class="page-actions">
        <el-button :loading="loading" @click="loadStats">刷新数据</el-button>
        <el-button v-if="isAdmin && auth.has('statistics:export')" type="primary" :loading="exporting" @click="exportReport">导出当前统计报表</el-button>
      </div>
    </div>

    <div class="stat-grid" :class="{ compact: isStudent }">
      <div v-for="card in statCards" :key="card.label" class="stat-card">
        <span>{{ card.label }}</span><strong>{{ card.value ?? '—' }}</strong><small>{{ card.sub }}</small>
      </div>
    </div>

    <div class="panel filter-panel">
      <div class="toolbar">
        <el-select v-model="filters.semesterId" placeholder="全部学期" clearable @change="loadStats"><el-option v-for="s in options.semesters" :key="s.id" :label="s.name" :value="s.id" /></el-select>
        <template v-if="!isStudent">
          <el-select v-model="filters.courseId" placeholder="全部课程" clearable filterable @change="loadStats"><el-option v-for="c in options.courses" :key="c.id" :label="`${c.code} · ${c.name}`" :value="c.id" /></el-select>
          <el-select v-if="isAdmin" v-model="filters.teacherId" placeholder="全部教师" clearable filterable @change="loadStats"><el-option v-for="t in options.teachers" :key="t.id" :label="`${t.name}（${t.teacherNo}）`" :value="t.id" /></el-select>
          <el-select v-if="isAdmin" v-model="filters.classId" placeholder="全部行政班" clearable filterable @change="loadStats"><el-option v-for="c in options.classes" :key="c.id" :label="`${c.code} · ${c.name}`" :value="c.id" /></el-select>
          <el-select v-model="filters.teachingClassId" placeholder="全部教学班" clearable filterable @change="loadStats"><el-option v-for="c in teachingClasses" :key="c.id" :label="`${c.code} · ${c.courseName}`" :value="c.id" /></el-select>
        </template>
        <el-button @click="resetFilters">重置筛选</el-button>
      </div>
      <div class="hint-box">统计口径：仅纳入已审核通过的成绩；缺考、作弊按 0 分计入；缓考不参与均分、分数段和通过率计算；及格与优秀仅统计“正常”标记且分别不低于 60 分、90 分。</div>
    </div>

    <div v-if="!isStudent" class="metric-row">
      <div><span>纳入统计人次</span><strong>{{ analysis.counted ?? 0 }}</strong></div>
      <div><span>平均分</span><strong>{{ Number(analysis.average || 0).toFixed(2) }}</strong></div>
      <div><span>最高 / 最低分</span><strong>{{ Number(analysis.max || 0).toFixed(1) }} / {{ Number(analysis.min || 0).toFixed(1) }}</strong></div>
      <div><span>及格率</span><strong>{{ analysis.passRate ?? 0 }}%</strong></div>
      <div><span>优秀率</span><strong>{{ analysis.excellentRate ?? 0 }}%</strong></div>
      <div><span>缓考排除</span><strong>{{ analysis.excludedDeferred ?? 0 }}</strong></div>
    </div>

    <div class="chart-grid" v-loading="loading">
      <div class="panel chart-panel">
        <div class="panel-title"><div><h3>成绩分数段分布</h3><p>按总评成绩划分五个区间</p></div><span class="badge">{{ analysis.counted ?? 0 }} 人次</span></div>
        <ChartBox :option="scoreBarOption" :empty="!hasAnalysis" height="290px" />
      </div>
      <div class="panel chart-panel">
        <div class="panel-title"><div><h3>成绩标记构成</h3><p>正常、缺考、缓考与作弊记录</p></div></div>
        <ChartBox :option="markPieOption" :empty="!hasMarks" height="290px" />
      </div>
    </div>

    <div class="panel chart-panel" style="margin-bottom: 16px">
      <div class="panel-title"><div><h3>学期成绩趋势</h3><p>跨学期对比平均分、及格率与优秀率</p></div></div>
      <ChartBox :option="trendOption" :empty="!trend.length" height="300px" />
    </div>

    <div class="panel">
      <div class="panel-title"><div><h3>教学班成绩排名</h3><p>按平均分从高到低排列，当前共 {{ ranking.length }} 个有成绩的教学班</p></div></div>
      <el-table :data="ranking" stripe :empty-text="loading ? '正在加载…' : '当前筛选条件下暂无已通过成绩'" max-height="520">
        <el-table-column type="index" label="排名" width="66" align="center" />
        <el-table-column label="教学班 / 课程" min-width="230"><template #default="{ row }"><strong>{{ row.teachingClassCode }}</strong><div class="cell-sub">{{ row.courseCode }} · {{ row.courseName }}</div></template></el-table-column>
        <el-table-column prop="semesterName" label="学期" min-width="145" />
        <el-table-column prop="teacherName" label="任课教师" width="100" />
        <el-table-column prop="studentCount" label="计分人数" width="90" align="center" />
        <el-table-column label="平均分" width="95" align="center"><template #default="{ row }"><strong class="score-main">{{ Number(row.avgScore || 0).toFixed(2) }}</strong></template></el-table-column>
        <el-table-column label="最高 / 最低" width="125" align="center"><template #default="{ row }">{{ Number(row.maxScore || 0).toFixed(1) }} / {{ Number(row.minScore || 0).toFixed(1) }}</template></el-table-column>
        <el-table-column label="及格率" width="95" align="center"><template #default="{ row }"><el-progress :percentage="Number(row.passRate || 0)" :stroke-width="7" :show-text="false" /><span class="rate-text">{{ row.passRate ?? 0 }}%</span></template></el-table-column>
        <el-table-column label="优秀率" width="95" align="center"><template #default="{ row }">{{ row.excellentRate ?? 0 }}%</template></el-table-column>
      </el-table>
    </div>
  </div>
</template>

<style scoped>
.stat-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(165px, 1fr)); gap: 12px; margin-bottom: 16px; }
.stat-card { background: #fff; border: 1px solid #e2eaf0; border-radius: 13px; padding: 15px 16px; box-shadow: 0 7px 22px rgba(26,58,82,.05); min-width: 0; }
.stat-card span { display: block; color: var(--jx-muted); font-size: 12px; }
.stat-card strong { display: block; margin: 8px 0 5px; color: #173a52; font-size: 26px; line-height: 1.1; font-variant-numeric: tabular-nums; }
.stat-card small { color: #8695a0; font-size: 11px; }
.filter-panel { margin-bottom: 16px; }
.filter-panel .toolbar { margin-bottom: 12px; }
.metric-row { display: grid; grid-template-columns: repeat(6, minmax(0, 1fr)); gap: 1px; background: #dfe8ee; border: 1px solid #dfe8ee; border-radius: 13px; overflow: hidden; margin-bottom: 16px; }
.metric-row > div { background: #fff; padding: 14px 15px; }
.metric-row span { display: block; font-size: 12px; color: var(--jx-muted); margin-bottom: 6px; }
.metric-row strong { font-size: 19px; color: #21465e; font-variant-numeric: tabular-nums; }
.chart-grid { display: grid; grid-template-columns: minmax(0, 1.45fr) minmax(280px, .8fr); gap: 16px; margin-bottom: 16px; }
.chart-panel { min-width: 0; }
.panel-title { display: flex; justify-content: space-between; align-items: flex-start; gap: 12px; margin-bottom: 8px; }
.panel-title h3 { margin: 0; font-size: 15px; color: #24465d; }
.panel-title p { margin: 5px 0 0; color: var(--jx-muted); font-size: 12px; }
.badge { font-size: 12px; padding: 5px 10px; border-radius: 99px; color: #276186; background: #eaf4f9; }
.score-main { color: #1d668e; font-size: 15px; }
.rate-text { display: block; margin-top: 4px; font-size: 11px; color: #617686; }
@media (max-width: 1050px) { .metric-row { grid-template-columns: repeat(3, 1fr); } .chart-grid { grid-template-columns: 1fr; } }
@media (max-width: 600px) { .metric-row { grid-template-columns: repeat(2, 1fr); } .stat-grid { grid-template-columns: repeat(2, 1fr); } }
</style>