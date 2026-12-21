<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { get, downloadFile } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { formatScore, markLabels, statusLabels } from '@/types'

const auth = useAuthStore(), router = useRouter()
const role = computed(() => auth.user?.userType || 'STUDENT')
const isStudent = computed(() => role.value === 'STUDENT')
const canExport = computed(() => auth.has('score:export'))
const loading = ref(false), exporting = ref(false), list = ref<any[]>([]), total = ref(0), page = ref(1), size = ref(isStudent.value ? 10 : 20)
const options = reactive<any>({ semesters: [], courses: [], classes: [], teachers: [] })
const classes = ref<any[]>([])
const summary = ref<any>({})
const filters = reactive<any>({ semesterId: undefined, teachingClassId: undefined, keyword: '', status: '', mark: '' })
const detail = ref<any>({}), detailVisible = ref(false)
const queryParams = computed(() => ({
  page: page.value, size: size.value, semesterId: filters.semesterId || undefined,
  teachingClassId: isStudent.value ? undefined : (filters.teachingClassId || undefined),
  keyword: filters.keyword || undefined, status: isStudent.value ? undefined : (filters.status || undefined), mark: isStudent.value ? undefined : (filters.mark || undefined)
}))
const tagType = (s: string) => s === 'APPROVED' ? 'success' : s === 'REJECTED' ? 'danger' : s === 'SUBMITTED' ? 'warning' : 'info'
const markType = (m: string) => m === 'NORMAL' ? 'success' : m === 'DEFERRED' ? 'warning' : 'danger'

async function load() {
  loading.value = true
  try {
    const res: any = await get(isStudent.value ? '/scores/my' : '/scores', queryParams.value)
    list.value = res.records || []; total.value = res.total || 0
    if (isStudent.value) {
      const sid = auth.user?.student?.id
      if (!sid) { summary.value = {}; return }
      summary.value = await get('/scores/my/summary', { semesterId: filters.semesterId || undefined })
    }
  } finally { loading.value = false }
}
async function loadMeta() {
  const [opt, tcs]: any[] = await Promise.all([get('/base/options'), isStudent.value ? Promise.resolve(null) : get('/teaching-classes', { page: 1, size: 100 })])
  Object.assign(options, opt || {})
  classes.value = tcs?.records || []
}
function search() { page.value = 1; load() }
function resetFilters() { Object.assign(filters, { semesterId: undefined, teachingClassId: undefined, keyword: '', status: '', mark: '' }); search() }
function showDetail(row: any) { detail.value = row; detailVisible.value = true }
async function exportExcel() {
  exporting.value = true
  try {
    if (isStudent.value) await downloadFile('/scores/my/export', { semesterId: filters.semesterId || undefined }, '个人成绩单.xlsx')
    else await downloadFile('/scores/export', { ...queryParams.value, page: undefined, size: undefined }, '成绩明细.xlsx')
    ElMessage.success('成绩文件已生成并开始下载')
  } finally { exporting.value = false }
}
function applyChange(row: any) { router.push({ path: '/change-requests', query: { applyScore: String(row.id) } }) }
onMounted(async () => { await loadMeta(); await load() })
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>{{ isStudent ? '我的成绩' : '成绩查询' }}</h2><p>{{ isStudent ? '查询已审核通过的本人课程成绩、绩点与学分汇总，并可导出个人成绩单。' : (role === 'TEACHER' ? '查询本人教学班全部状态成绩，已通过成绩可发起变更申请。' : '按条件检索全校成绩明细，支持成绩导出与异常标记筛选。') }}</p></div>
      <div class="page-actions"><el-button v-if="canExport" type="primary" plain :loading="exporting" @click="exportExcel">{{ isStudent ? '导出个人成绩单' : '导出当前筛选结果' }}</el-button></div>
    </div>

    <div v-if="isStudent" class="summary-grid">
      <div class="summary-card"><span>平均学分绩点</span><strong>{{ summary.gpa ?? '—' }}</strong><small>GPA · 4.0 制</small></div>
      <div class="summary-card"><span>加权平均分</span><strong>{{ formatScore(summary.weightedAverage) }}</strong><small>按课程学分加权</small></div>
      <div class="summary-card"><span>已获学分</span><strong>{{ summary.earnedCredits ?? '—' }}</strong><small>已通过课程学分</small></div>
      <div class="summary-card"><span>已出成绩课程</span><strong>{{ summary.courseCount ?? '—' }}</strong><small>门</small></div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-select v-model="filters.semesterId" placeholder="全部学期" clearable @change="search"><el-option v-for="s in options.semesters" :key="s.id" :label="s.name" :value="s.id" /></el-select>
        <el-select v-if="!isStudent && role === 'ADMIN'" v-model="filters.teachingClassId" placeholder="全部教学班" clearable filterable @change="search"><el-option v-for="c in classes" :key="c.id" :label="`${c.code} · ${c.courseName}`" :value="c.id" /></el-select>
        <el-input v-model="filters.keyword" class="wide" :placeholder="isStudent ? '课程名称 / 课程代码' : '学号 / 姓名 / 课程 / 教学班'" clearable @keyup.enter="search" @clear="search" />
        <el-select v-if="!isStudent" v-model="filters.mark" placeholder="成绩标记" clearable @change="search"><el-option v-for="(label, key) in markLabels" :key="key" :label="label" :value="key" /></el-select>
        <el-select v-if="!isStudent" v-model="filters.status" placeholder="全部状态" clearable @change="search"><el-option label="草稿" value="DRAFT" /><el-option label="待审核" value="SUBMITTED" /><el-option label="已通过" value="APPROVED" /><el-option label="已退回" value="REJECTED" /></el-select>
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button>
      </div>
      <el-table v-loading="loading" :data="list" stripe :empty-text="loading ? '正在加载…' : '暂无符合条件的成绩记录'">
        <el-table-column v-if="!isStudent" label="学生" width="135" fixed="left"><template #default="{ row }"><strong>{{ row.studentName }}</strong><div class="cell-sub mono">{{ row.studentNo }}</div></template></el-table-column>
        <el-table-column label="课程" min-width="190"><template #default="{ row }"><strong>{{ row.courseName }}</strong><div class="cell-sub">{{ row.courseCode }} · <span class="mono">{{ row.teachingClassCode }}</span></div></template></el-table-column>
        <el-table-column prop="semesterName" label="学期" min-width="165" show-overflow-tooltip />
        <el-table-column v-if="!isStudent" prop="teacherName" label="任课教师" width="100" />
        <el-table-column label="平时 / 期中 / 期末" width="155" align="center"><template #default="{ row }"><span class="amount">{{ formatScore(row.usualScore) }} / {{ formatScore(row.midtermScore) }} / {{ formatScore(row.finalScore) }}</span></template></el-table-column>
        <el-table-column label="总评" width="82" align="center"><template #default="{ row }"><strong class="score-strong" :class="{ fail: row.passed === false }">{{ formatScore(row.totalScore) }}</strong></template></el-table-column>
        <el-table-column label="绩点" width="68" align="center"><template #default="{ row }">{{ row.gradePoint ?? '—' }}</template></el-table-column>
        <el-table-column label="标记" width="78" align="center"><template #default="{ row }"><el-tag size="small" :type="markType(row.mark)" effect="plain">{{ markLabels[row.mark] || row.mark }}</el-tag></template></el-table-column>
        <el-table-column label="状态" width="90" align="center"><template #default="{ row }"><el-tag size="small" :type="tagType(row.status)">{{ statusLabels[row.status] || row.status }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="138" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="showDetail(row)">详情</el-button>
            <el-button v-if="!isStudent && role === 'TEACHER' && row.status === 'APPROVED' && auth.has('score:change:apply')" link type="warning" @click="applyChange(row)">申请变更</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" v-model:page-size="size" :total="total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next, jumper" background @current-change="load" @size-change="page = 1; load()" /></div>
    </div>

    <el-dialog v-model="detailVisible" title="成绩明细" width="620px">
      <div class="detail-grid">
        <div class="detail-item"><label>学生</label><div>{{ detail.studentName }}（{{ detail.studentNo }}）</div></div>
        <div class="detail-item"><label>学期</label><div>{{ detail.semesterName }}</div></div>
        <div class="detail-item"><label>课程</label><div>{{ detail.courseCode }} · {{ detail.courseName }}</div></div>
        <div class="detail-item"><label>教学班 / 教师</label><div>{{ detail.teachingClassCode }} · {{ detail.teacherName }}</div></div>
        <div class="detail-item"><label>平时 / 期中 / 期末</label><div>{{ formatScore(detail.usualScore) }} / {{ formatScore(detail.midtermScore) }} / {{ formatScore(detail.finalScore) }}</div></div>
        <div class="detail-item"><label>总评 / 绩点</label><div><strong>{{ formatScore(detail.totalScore) }}</strong> · {{ detail.gradePoint ?? '—' }}</div></div>
        <div class="detail-item"><label>成绩标记 / 状态</label><div>{{ markLabels[detail.mark] || detail.mark }} · {{ statusLabels[detail.status] || detail.status }}</div></div>
        <div class="detail-item"><label>最近更新时间</label><div class="mono">{{ detail.updatedAt || '—' }}</div></div>
        <div v-if="detail.rejectReason" class="detail-item span-2"><label>退回原因</label><div class="text-danger">{{ detail.rejectReason }}</div></div>
      </div>
      <template #footer><el-button @click="detailVisible = false">关闭</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.summary-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 15px; margin-bottom: 16px; }
.summary-card { background: #fff; border: 1px solid rgba(226,233,239,.9); border-radius: 14px; padding: 17px 19px; box-shadow: 0 6px 20px rgba(29,62,88,.055); }
.summary-card span, .summary-card small { display: block; color: var(--jx-muted); font-size: 12px; }
.summary-card strong { display: block; margin: 6px 0 4px; color: #173f59; font-size: 27px; font-variant-numeric: tabular-nums; }
.score-strong { font-size: 15px; color: #1b618a; }
.score-strong.fail { color: #cc514c; }
:deep(.detail-item.span-2) { grid-column: 1 / -1; }
@media (max-width: 880px) { .summary-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 520px) { .summary-grid { grid-template-columns: 1fr; } }
</style>