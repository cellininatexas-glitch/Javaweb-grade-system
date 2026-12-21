<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, put, post } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { formatScore, markLabels, statusLabels } from '@/types'

const auth = useAuthStore(), route = useRoute(), router = useRouter()
const classes = ref<any[]>([]), tcId = ref<number | undefined>(undefined)
const loading = ref(false), saving = ref(false), submitting = ref(false)
const data = ref<any>({ teachingClass: {}, rows: [] })
const canSave = computed(() => auth.has('score:save')), canSubmit = computed(() => auth.has('score:submit'))
const tc = computed(() => data.value.teachingClass || {})
const rows = computed<any[]>(() => data.value.rows || [])
const editable = computed(() => !!data.value.editable)
const rejectedCount = computed(() => rows.value.filter(r => r.status === 'REJECTED').length)
const progress = computed(() => data.value.rosterCount ? Math.round(Number(data.value.enteredCount || 0) * 100 / Number(data.value.rosterCount)) : 0)
const rowEditable = (row: any) => editable.value && (!row.status || ['DRAFT', 'REJECTED'].includes(row.status))

async function loadClasses() {
  const res: any = await get('/teaching-classes', { page: 1, size: 100 })
  classes.value = res.records || []
  const q = Number(route.query.tc || 0)
  tcId.value = classes.value.some(c => c.id === q) ? q : classes.value[0]?.id
  if (tcId.value) await loadEntry()
}
async function loadEntry() {
  if (!tcId.value) { data.value = { teachingClass: {}, rows: [] }; return }
  loading.value = true
  try {
    const res: any = await get(`/scores/entry/${tcId.value}`)
    res.rows = (res.rows || []).map((r: any) => ({ ...r, mark: r.mark || 'NORMAL', _origStatus: r.status }))
    data.value = res
  } finally { loading.value = false }
}
function onClassChange() { router.replace({ query: tcId.value ? { tc: String(tcId.value) } : {} }); loadEntry() }
function markChanged(row: any) {
  if (['ABSENT', 'CHEAT'].includes(row.mark)) { row.usualScore = 0; row.midtermScore = 0; row.finalScore = 0 }
  if (row.mark === 'DEFERRED') { row.usualScore = null; row.midtermScore = null; row.finalScore = null }
}
function estimate(row: any) {
  if (row.mark === 'ABSENT' || row.mark === 'CHEAT') return 0
  if (row.mark === 'DEFERRED') return null
  const u = row.usualScore, m = row.midtermScore, f = row.finalScore
  if (u === null || u === undefined || u === '' || f === null || f === undefined || f === '') return null
  if (Number(tc.value.midtermRatio) > 0 && (m === null || m === undefined || m === '')) return null
  const total = Number(u) * Number(tc.value.usualRatio) + (Number(m) || 0) * Number(tc.value.midtermRatio) + Number(f) * Number(tc.value.finalRatio)
  return Math.round(total) / 100
}
function isFail(row: any) { const v = estimate(row); return v !== null && v < 60 }
function payloadRows() {
  return rows.value.filter(rowEditable).map(r => ({
    studentId: r.studentId, usualScore: r.usualScore ?? null, midtermScore: r.midtermScore ?? null,
    finalScore: r.finalScore ?? null, mark: r.mark || 'NORMAL', version: r.version ?? null
  }))
}
async function saveDraft(silent = false) {
  if (!tcId.value || !editable.value) return
  const scores = payloadRows()
  if (!scores.length) return ElMessage.info('当前没有可保存的成绩行')
  saving.value = true
  try {
    const res: any = await put(`/scores/entry/${tcId.value}`, { scores })
    if (!silent) ElMessage.success(`已暂存 ${res.saved} 条成绩`)
    await loadEntry()
  } finally { saving.value = false }
}
async function submit() {
  if (!tcId.value) return
  if (Number(data.value.missingCount) > 0) return ElMessage.warning(`尚有 ${data.value.missingCount} 名学生未录入，完整录入后才能提交`)
  await ElMessageBox.confirm(`提交后「${tc.value.code}」的全部成绩将锁定并进入教务审核，确认提交？`, '提交成绩审核', { type: 'warning', confirmButtonText: '确认提交' })
  if (payloadRows().length) await saveDraft(true)
  submitting.value = true
  try {
    const res: any = await post(`/scores/entry/${tcId.value}/submit`)
    ElMessage.success(`已提交 ${res.submitted ?? data.value.rosterCount} 条成绩，等待教务审核`)
    await loadEntry()
  } finally { submitting.value = false }
}
onMounted(loadClasses)
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>成绩录入</h2><p>按教学班录入平时、期中、期末成绩，系统依据课程比例实时计算总评；提交后进入审核流程并锁定。</p></div>
      <div class="page-actions"><el-button @click="router.push({ path: '/teaching/classes', query: {} })">查看教学班</el-button></div>
    </div>
    <div class="panel">
      <div class="toolbar">
        <el-select v-model="tcId" placeholder="选择本人教学班" filterable style="width: 340px" @change="onClassChange">
          <el-option v-for="c in classes" :key="c.id" :label="`${c.code} · ${c.courseName}（${c.semesterName}）`" :value="c.id" />
        </el-select>
        <el-button :loading="loading" @click="loadEntry">刷新</el-button>
        <template v-if="tc.id">
          <el-button v-if="canSave" type="primary" plain :loading="saving" :disabled="!editable" @click="saveDraft(false)">保存草稿</el-button>
          <el-button v-if="canSubmit" type="success" :loading="submitting" :disabled="!editable || Number(data.missingCount) > 0" @click="submit">提交审核</el-button>
        </template>
      </div>
      <div v-if="!classes.length && !loading" class="hint-box">当前账号暂无授课教学班。</div>
      <template v-else-if="tc.id">
        <div class="entry-overview">
          <div><span>课程教学班</span><strong>{{ tc.courseName }}</strong><small>{{ tc.code }} · {{ tc.teacherName }} · {{ tc.semesterName }}</small></div>
          <div><span>成绩比例</span><strong>{{ Number(tc.usualRatio) }} / {{ Number(tc.midtermRatio) }} / {{ Number(tc.finalRatio) }}</strong><small>平时% · 期中% · 期末%</small></div>
          <div><span>录入进度</span><strong>{{ data.enteredCount || 0 }} / {{ data.rosterCount || 0 }}</strong><small>未录入 {{ data.missingCount || 0 }} 人</small></div>
          <div><span>审核状态</span><strong>{{ data.editable ? '可编辑' : (data.entryWindowOpen ? '已锁定' : '窗口关闭') }}</strong><small>{{ data.entryWindowOpen ? '当前在成绩录入窗口内' : '当前不在成绩录入窗口内' }}</small></div>
        </div>
        <div v-if="rejectedCount" class="hint-box danger">本教学班有 {{ rejectedCount }} 条成绩被退回，请根据退回原因修改后重新提交。退回原因：{{ rows.find(r => r.rejectReason)?.rejectReason || '请查看并整改后重提' }}</div>
        <div v-else-if="!data.entryWindowOpen" class="hint-box warn">当前不在成绩录入窗口内，成绩仅可查看，不能保存或提交。</div>
        <div v-else-if="!editable && rows.some(r => ['SUBMITTED','APPROVED'].includes(r.status))" class="hint-box success">成绩已提交审核或已审核通过，当前页面为只读状态。</div>
        <el-table v-loading="loading" :data="rows" stripe border class="entry-table" :empty-text="loading ? '正在加载名单…' : '教学班暂无学生'">
          <el-table-column type="index" label="#" width="50" align="center" />
          <el-table-column label="学生" min-width="135" fixed="left"><template #default="{ row }"><strong>{{ row.name }}</strong><div class="cell-sub mono">{{ row.studentNo }}</div></template></el-table-column>
          <el-table-column prop="className" label="行政班" min-width="140" show-overflow-tooltip />
          <el-table-column label="平时成绩" width="128" align="center"><template #default="{ row }"><el-input-number v-if="rowEditable(row) && row.mark === 'NORMAL'" v-model="row.usualScore" :min="0" :max="100" :precision="1" :controls="false" size="small" class="score-input" /><span v-else class="amount">{{ formatScore(row.usualScore) }}</span></template></el-table-column>
          <el-table-column label="期中成绩" width="128" align="center"><template #default="{ row }"><el-input-number v-if="rowEditable(row) && row.mark === 'NORMAL'" v-model="row.midtermScore" :min="0" :max="100" :precision="1" :controls="false" size="small" class="score-input" /><span v-else class="amount">{{ formatScore(row.midtermScore) }}</span></template></el-table-column>
          <el-table-column label="期末成绩" width="128" align="center"><template #default="{ row }"><el-input-number v-if="rowEditable(row) && row.mark === 'NORMAL'" v-model="row.finalScore" :min="0" :max="100" :precision="1" :controls="false" size="small" class="score-input" /><span v-else class="amount">{{ formatScore(row.finalScore) }}</span></template></el-table-column>
          <el-table-column label="成绩标记" width="125" align="center"><template #default="{ row }"><el-select v-if="rowEditable(row)" v-model="row.mark" size="small" @change="markChanged(row)"><el-option v-for="(label, key) in markLabels" :key="key" :label="label" :value="key" /></el-select><el-tag v-else size="small" effect="plain">{{ markLabels[row.mark] || row.mark }}</el-tag></template></el-table-column>
          <el-table-column label="预计总评" width="95" align="center"><template #default="{ row }"><strong class="total-score" :class="{ fail: isFail(row) }">{{ formatScore(estimate(row)) }}</strong></template></el-table-column>
          <el-table-column label="状态" width="100" align="center"><template #default="{ row }"><el-tag v-if="row.status" size="small" :type="row.status === 'APPROVED' ? 'success' : row.status === 'REJECTED' ? 'danger' : row.status === 'SUBMITTED' ? 'warning' : 'info'">{{ statusLabels[row.status] || row.status }}</el-tag><el-tag v-else size="small" type="info" effect="plain">未录入</el-tag></template></el-table-column>
        </el-table>
        <div class="entry-foot"><span class="muted">共 {{ rows.length }} 名学生 · 缺考/作弊按 0 分计，缓考总评留空且不参与统计</span><el-progress :percentage="progress" :stroke-width="8" :show-text="false" style="width:180px" /></div>
      </template>
    </div>
  </div>
</template>

<style scoped>
.entry-overview { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; margin-bottom: 14px; }
.entry-overview > div { border: 1px solid #e4ebf0; background: #f8fafc; border-radius: 12px; padding: 13px 14px; min-width: 0; }
.entry-overview span, .entry-overview small { display: block; color: var(--jx-muted); font-size: 11px; }
.entry-overview strong { display: block; margin: 5px 0; color: #1c4560; font-size: 17px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.entry-table { margin-top: 14px; }
.score-input { width: 92px; }
.score-input :deep(.el-input__inner) { text-align: center; font-variant-numeric: tabular-nums; }
.total-score { color: #1d628b; font-size: 15px; }
.total-score.fail { color: #cf554e; }
.entry-foot { display: flex; justify-content: space-between; align-items: center; gap: 18px; margin-top: 14px; font-size: 12px; }
@media (max-width: 900px) { .entry-overview { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
@media (max-width: 560px) { .entry-overview { grid-template-columns: 1fr; } .entry-foot { flex-direction: column; align-items: flex-start; } }
</style>