<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { get, post, upload, downloadFile } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { formatScore, markLabels, statusLabels } from '@/types'

const auth = useAuthStore(), route = useRoute(), router = useRouter()
const isAdmin = computed(() => auth.user?.userType === 'ADMIN')
const isTeacher = computed(() => auth.user?.userType === 'TEACHER')
const canApply = computed(() => isTeacher.value && auth.has('score:change:apply'))
const canReview = computed(() => isAdmin.value && auth.has('score:change:review'))
const loading = ref(false), list = ref<any[]>([]), total = ref(0), page = ref(1), size = ref(10)
const options = reactive<any>({ semesters: [] })
const teachingClasses = ref<any[]>([])
const filters = reactive<any>({ status: '', semesterId: undefined, teachingClassId: undefined, keyword: '' })

const detailVisible = ref(false), detail = ref<any>({})
const reviewVisible = ref(false), reviewMode = ref<'approve' | 'reject'>('approve'), reviewRow = ref<any>({}), reviewComment = ref(''), reviewing = ref(false)

const pickerVisible = ref(false), pickerLoading = ref(false), pickerRows = ref<any[]>([]), pickerTotal = ref(0), pickerPage = ref(1), pickerKeyword = ref('')
const applyVisible = ref(false), applying = ref(false), selectedScore = ref<any>({})
const fileList = ref<any[]>([])
const applyForm = reactive<any>({ newUsualScore: null, newMidtermScore: null, newFinalScore: null, newMark: 'NORMAL', reason: '' })

const tagType = (s: string) => s === 'APPROVED' ? 'success' : s === 'REJECTED' ? 'danger' : 'warning'
const query = () => ({
  page: page.value, size: size.value, status: filters.status || undefined, semesterId: filters.semesterId || undefined,
  teachingClassId: filters.teachingClassId || undefined, keyword: filters.keyword.trim() || undefined
})

async function load() {
  loading.value = true
  try { const res: any = await get('/change-requests', query()); list.value = res.records || []; total.value = res.total || 0 } finally { loading.value = false }
}
async function loadMeta() {
  const [opt, tcs]: any[] = await Promise.all([get('/base/options'), get('/teaching-classes', { page: 1, size: 100 })])
  Object.assign(options, opt || {}); teachingClasses.value = tcs?.records || []
}
function search() { page.value = 1; load() }
function resetFilters() { Object.assign(filters, { status: '', semesterId: undefined, teachingClassId: undefined, keyword: '' }); search() }
function onSize(value: number) { size.value = value; page.value = 1; load() }
function showDetail(row: any) { detail.value = row; detailVisible.value = true }
async function downloadAttachment(row: any) {
  try { await downloadFile(`/change-requests/${row.id}/attachment`, undefined, row.attachmentName || '变更申请附件') } catch { /* 错误提示由请求拦截器统一处理 */ }
}

function openReview(row: any, mode: 'approve' | 'reject') { reviewRow.value = row; reviewMode.value = mode; reviewComment.value = ''; reviewVisible.value = true }
async function confirmReview() {
  const text = reviewComment.value.trim()
  if (reviewMode.value === 'reject' && !text) return ElMessage.warning('驳回申请时必须填写原因')
  reviewing.value = true
  try {
    if (reviewMode.value === 'approve') await post(`/change-requests/${reviewRow.value.id}/approve`, { comment: text || null })
    else await post(`/change-requests/${reviewRow.value.id}/reject`, { reason: text })
    ElMessage.success(reviewMode.value === 'approve' ? '变更申请已通过，成绩已按新值生效' : '变更申请已驳回')
    reviewVisible.value = false; await load()
  } finally { reviewing.value = false }
}

async function loadPicker() {
  pickerLoading.value = true
  try {
    const res: any = await get('/scores', { page: pickerPage.value, size: 10, status: 'APPROVED', keyword: pickerKeyword.value.trim() || undefined })
    pickerRows.value = res.records || []; pickerTotal.value = res.total || 0
  } finally { pickerLoading.value = false }
}
function openPicker() { pickerPage.value = 1; pickerKeyword.value = ''; pickerVisible.value = true; loadPicker() }
function pickerSearch() { pickerPage.value = 1; loadPicker() }
function resetApplyFields() {
  applyForm.newUsualScore = null; applyForm.newMidtermScore = null; applyForm.newFinalScore = null
  applyForm.newMark = 'NORMAL'; applyForm.reason = ''; fileList.value = []
}
function initApply(score: any) {
  selectedScore.value = score; resetApplyFields()
  applyForm.newUsualScore = score.usualScore == null ? null : Number(score.usualScore)
  applyForm.newMidtermScore = score.midtermScore == null ? null : Number(score.midtermScore)
  applyForm.newFinalScore = score.finalScore == null ? null : Number(score.finalScore)
  applyForm.newMark = score.mark || 'NORMAL'
  if (['ABSENT', 'CHEAT'].includes(applyForm.newMark)) { applyForm.newUsualScore = 0; applyForm.newMidtermScore = 0; applyForm.newFinalScore = 0 }
  applyVisible.value = true
}
function chooseScore(row: any) { pickerVisible.value = false; initApply(row) }
async function openApplyByScoreId(id: number) {
  try {
    const score: any = await get(`/scores/${id}`)
    initApply(score)
  } finally { router.replace({ path: '/change-requests' }) }
}
function markChanged() {
  if (['ABSENT', 'CHEAT'].includes(applyForm.newMark)) { applyForm.newUsualScore = 0; applyForm.newMidtermScore = 0; applyForm.newFinalScore = 0 }
  if (applyForm.newMark === 'DEFERRED') { applyForm.newUsualScore = null; applyForm.newMidtermScore = null; applyForm.newFinalScore = null }
}
function onFileChange(file: any) {
  const raw = file.raw as File | undefined
  if (!raw) return
  if (raw.size > 5 * 1024 * 1024) { ElMessage.warning('附件不能超过 5MB'); fileList.value = []; return }
  if (!/\.(pdf|png|jpe?g)$/i.test(raw.name)) { ElMessage.warning('附件仅支持 PDF、PNG、JPG 格式'); fileList.value = [] }
}
async function submitApply() {
  if (applyForm.newMark === 'NORMAL' && (applyForm.newUsualScore == null || applyForm.newFinalScore == null)) return ElMessage.warning('正常成绩须填写平时成绩和期末成绩（期中比例为零时可留空）')
  if (!applyForm.reason.trim()) return ElMessage.warning('请填写成绩变更理由')
  applying.value = true
  try {
    const fd = new FormData()
    for (const key of ['newUsualScore', 'newMidtermScore', 'newFinalScore']) {
      if (applyForm[key] !== null && applyForm[key] !== undefined && applyForm[key] !== '') fd.append(key, String(applyForm[key]))
    }
    fd.append('newMark', applyForm.newMark); fd.append('reason', applyForm.reason.trim())
    const raw = fileList.value[0]?.raw
    if (raw) fd.append('attachment', raw)
    await upload(`/scores/${selectedScore.value.id}/change-requests`, fd)
    ElMessage.success('成绩变更申请已提交，等待教务管理员审批')
    applyVisible.value = false; await load()
  } finally { applying.value = false }
}

onMounted(async () => {
  await loadMeta(); await load()
  const preset = Number(route.query.applyScore || 0)
  if (preset && canApply.value) await openApplyByScoreId(preset)
})
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>成绩变更申请</h2><p>{{ isAdmin ? '审批任课教师提交的已通过成绩更正申请。通过后成绩立即更新，并保留原值、新值、理由与审批轨迹。' : '对已审核通过的成绩发起更正申请，填写新成绩、变更理由并上传佐证附件，由教务管理员审批。' }}</p></div>
      <div class="page-actions">
        <el-button :loading="loading" @click="load">刷新</el-button>
        <el-button v-if="canApply" type="primary" @click="openPicker">发起变更申请</el-button>
      </div>
    </div>

    <div class="panel">
      <div class="toolbar">
        <el-input v-model="filters.keyword" class="wide" clearable placeholder="学号 / 姓名 / 课程 / 教学班" @keyup.enter="search" />
        <el-select v-model="filters.status" placeholder="全部状态" clearable @change="search"><el-option v-for="s in ['PENDING','APPROVED','REJECTED']" :key="s" :label="statusLabels[s]" :value="s" /></el-select>
        <el-select v-model="filters.semesterId" placeholder="全部学期" clearable @change="search"><el-option v-for="s in options.semesters" :key="s.id" :label="s.name" :value="s.id" /></el-select>
        <el-select v-model="filters.teachingClassId" placeholder="全部教学班" clearable filterable @change="search"><el-option v-for="c in teachingClasses" :key="c.id" :label="`${c.code} · ${c.courseName}`" :value="c.id" /></el-select>
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button>
      </div>
      <el-table v-loading="loading" :data="list" stripe :empty-text="loading ? '正在加载…' : '暂无成绩变更申请'">
        <el-table-column label="申请学生" min-width="145"><template #default="{ row }"><strong>{{ row.studentName }}</strong><div class="cell-sub mono">{{ row.studentNo }}</div></template></el-table-column>
        <el-table-column label="课程 / 教学班" min-width="190"><template #default="{ row }">{{ row.courseName }}<div class="cell-sub mono">{{ row.teachingClassCode }}</div></template></el-table-column>
        <el-table-column label="成绩变化" width="180"><template #default="{ row }"><div class="score-change"><span>{{ formatScore(row.oldTotalScore) }}</span><i>→</i><strong>{{ formatScore(row.newTotalScore) }}</strong></div><div class="cell-sub">原标记：{{ markLabels[row.oldMark] || row.oldMark }} · 新标记：{{ markLabels[row.newMark] || row.newMark }}</div></template></el-table-column>
        <el-table-column prop="reason" label="变更理由" min-width="190" show-overflow-tooltip />
        <el-table-column label="申请人 / 时间" width="155"><template #default="{ row }">{{ row.applicantName }}<div class="cell-sub mono">{{ row.createdAt }}</div></template></el-table-column>
        <el-table-column label="审批状态" width="100" align="center"><template #default="{ row }"><el-tag size="small" :type="tagType(row.status)">{{ statusLabels[row.status] || row.status }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="235" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="showDetail(row)">详情</el-button>
            <el-button v-if="row.attachmentName" link type="primary" @click="downloadAttachment(row)">附件</el-button>
            <template v-if="canReview && row.status === 'PENDING'"><el-button link type="success" @click="openReview(row, 'approve')">通过</el-button><el-button link type="danger" @click="openReview(row, 'reject')">驳回</el-button></template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" background @current-change="load" @size-change="onSize" /></div>
    </div>

    <el-drawer v-model="detailVisible" title="成绩变更申请详情" size="680px">
      <div class="change-banner"><div><span>申请状态</span><el-tag :type="tagType(detail.status)">{{ statusLabels[detail.status] || detail.status }}</el-tag></div><div><span>申请学生</span><strong>{{ detail.studentName }} · {{ detail.studentNo }}</strong></div><div><span>课程教学班</span><strong>{{ detail.courseName }} · {{ detail.teachingClassCode }}</strong></div></div>
      <div class="compare-grid">
        <div class="compare-card old"><h4>原成绩快照</h4><dl><dt>平时</dt><dd>{{ formatScore(detail.oldUsualScore) }}</dd><dt>期中</dt><dd>{{ formatScore(detail.oldMidtermScore) }}</dd><dt>期末</dt><dd>{{ formatScore(detail.oldFinalScore) }}</dd><dt>总评</dt><dd class="large">{{ formatScore(detail.oldTotalScore) }}</dd><dt>标记</dt><dd>{{ markLabels[detail.oldMark] || detail.oldMark }}</dd></dl></div>
        <div class="compare-arrow">→</div>
        <div class="compare-card new"><h4>申请新成绩</h4><dl><dt>平时</dt><dd>{{ formatScore(detail.newUsualScore) }}</dd><dt>期中</dt><dd>{{ formatScore(detail.newMidtermScore) }}</dd><dt>期末</dt><dd>{{ formatScore(detail.newFinalScore) }}</dd><dt>总评</dt><dd class="large">{{ formatScore(detail.newTotalScore) }}</dd><dt>标记</dt><dd>{{ markLabels[detail.newMark] || detail.newMark }}</dd></dl></div>
      </div>
      <div class="detail-grid">
        <div class="detail-item span-2"><label>变更理由</label><div>{{ detail.reason || '—' }}</div></div>
        <div class="detail-item"><label>申请人</label><div>{{ detail.applicantName || '—' }}</div></div>
        <div class="detail-item"><label>申请时间</label><div class="mono">{{ detail.createdAt || '—' }}</div></div>
        <div class="detail-item"><label>佐证附件</label><div><el-button v-if="detail.attachmentName" link type="primary" @click="downloadAttachment(detail)">{{ detail.attachmentName }}</el-button><span v-else>未上传附件</span></div></div>
        <div class="detail-item"><label>审批人</label><div>{{ detail.reviewerName || '待审批' }}</div></div>
        <div class="detail-item span-2"><label>审批意见</label><div>{{ detail.reviewComment || '—' }}</div></div>
        <div class="detail-item"><label>审批时间</label><div class="mono">{{ detail.reviewedAt || '—' }}</div></div>
      </div>
    </el-drawer>

    <el-dialog v-model="reviewVisible" :title="reviewMode === 'approve' ? '通过成绩变更申请' : '驳回成绩变更申请'" width="520px" :close-on-click-modal="false">
      <div class="change-banner mini"><div><span>学生</span><strong>{{ reviewRow.studentName }} · {{ reviewRow.studentNo }}</strong></div><div><span>课程</span><strong>{{ reviewRow.courseName }}</strong></div><div><span>成绩变化</span><strong>{{ formatScore(reviewRow.oldTotalScore) }} → {{ formatScore(reviewRow.newTotalScore) }}</strong></div></div>
      <div :class="['hint-box', reviewMode === 'approve' ? 'success' : 'warn']" style="margin:12px 0">{{ reviewMode === 'approve' ? '通过后将再次核对原成绩快照；若成绩在申请后发生变化，系统将拒绝本次审批。审批通过会同步更新成绩并写入审计日志。' : '驳回后本次申请终止，不会修改当前成绩；教师可在核对后重新发起申请。' }}</div>
      <el-form label-position="top"><el-form-item :label="reviewMode === 'approve' ? '审批意见（选填）' : '驳回原因（必填）'" :required="reviewMode === 'reject'"><el-input v-model="reviewComment" type="textarea" :rows="4" maxlength="500" show-word-limit :placeholder="reviewMode === 'approve' ? '如：材料齐全，同意更正' : '请说明原成绩与更正材料存在的问题'" /></el-form-item></el-form>
      <template #footer><el-button @click="reviewVisible = false">取消</el-button><el-button :type="reviewMode === 'approve' ? 'success' : 'danger'" :loading="reviewing" @click="confirmReview">{{ reviewMode === 'approve' ? '确认通过' : '确认驳回' }}</el-button></template>
    </el-dialog>

    <el-dialog v-model="pickerVisible" title="选择已通过成绩" width="850px">
      <div class="toolbar"><el-input v-model="pickerKeyword" class="wide" clearable placeholder="学号 / 姓名 / 课程 / 教学班" @keyup.enter="pickerSearch" /><el-button type="primary" plain @click="pickerSearch">查询</el-button></div>
      <el-table v-loading="pickerLoading" :data="pickerRows" size="small" max-height="430" empty-text="没有可申请变更的已通过成绩">
        <el-table-column label="学生" min-width="135"><template #default="{ row }">{{ row.studentName }}<div class="cell-sub mono">{{ row.studentNo }}</div></template></el-table-column>
        <el-table-column label="课程 / 教学班" min-width="180"><template #default="{ row }">{{ row.courseName }}<div class="cell-sub mono">{{ row.teachingClassCode }}</div></template></el-table-column>
        <el-table-column label="当前总评" width="90" align="center"><template #default="{ row }">{{ formatScore(row.totalScore) }}</template></el-table-column>
        <el-table-column label="标记" width="75" align="center"><template #default="{ row }">{{ markLabels[row.mark] || row.mark }}</template></el-table-column>
        <el-table-column label="操作" width="85" align="center"><template #default="{ row }"><el-button type="primary" link @click="chooseScore(row)">选择</el-button></template></el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="pickerPage" :page-size="10" :total="pickerTotal" layout="total, prev, pager, next" background @current-change="loadPicker" /></div>
    </el-dialog>

    <el-dialog v-model="applyVisible" title="发起成绩变更申请" width="700px" :close-on-click-modal="false">
      <div v-if="selectedScore.id" class="score-target"><div><span>学生</span><strong>{{ selectedScore.studentName }} · {{ selectedScore.studentNo }}</strong></div><div><span>课程 / 教学班</span><strong>{{ selectedScore.courseName }} · {{ selectedScore.teachingClassCode }}</strong></div><div><span>当前总评</span><strong>{{ formatScore(selectedScore.totalScore) }}（{{ markLabels[selectedScore.mark] || selectedScore.mark }}）</strong></div></div>
      <el-form label-position="top" style="margin-top:16px">
        <div class="form-grid">
          <el-form-item label="新成绩标记" required><el-select v-model="applyForm.newMark" style="width:100%" @change="markChanged"><el-option v-for="(label, key) in markLabels" :key="key" :label="label" :value="key" /></el-select></el-form-item>
          <el-form-item label="新平时成绩"><el-input-number v-model="applyForm.newUsualScore" :min="0" :max="100" :precision="1" :disabled="applyForm.newMark !== 'NORMAL'" style="width:100%" /></el-form-item>
          <el-form-item label="新期中成绩（期中比例为 0 时可留空）"><el-input-number v-model="applyForm.newMidtermScore" :min="0" :max="100" :precision="1" :disabled="applyForm.newMark !== 'NORMAL'" style="width:100%" /></el-form-item>
          <el-form-item label="新期末成绩"><el-input-number v-model="applyForm.newFinalScore" :min="0" :max="100" :precision="1" :disabled="applyForm.newMark !== 'NORMAL'" style="width:100%" /></el-form-item>
          <el-form-item class="span-2" label="变更理由" required><el-input v-model="applyForm.reason" type="textarea" :rows="4" maxlength="500" show-word-limit placeholder="请说明原成绩错误原因、核对依据及申请更正的具体内容" /></el-form-item>
          <el-form-item class="span-2" label="佐证附件（选填，PDF / PNG / JPG，不超过 5MB）"><el-upload v-model:file-list="fileList" :auto-upload="false" :limit="1" :on-change="onFileChange" :on-exceed="() => ElMessage.warning('最多上传 1 个附件')"><el-button plain>选择附件</el-button><template #tip><span class="muted">文件按内容魔数校验格式，服务端使用随机文件名保存。</span></template></el-upload></el-form-item>
        </div>
        <div class="hint-box">新总评由服务端按照该教学班当前成绩比例统一计算；缺考、作弊总评按 0 分，缓考总评留空。申请提交后进入待审批状态，审批通过前原成绩保持不变。</div>
      </el-form>
      <template #footer><el-button @click="applyVisible = false">取消</el-button><el-button type="primary" :loading="applying" @click="submitApply">提交变更申请</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.score-change { display: flex; align-items: center; gap: 7px; font-variant-numeric: tabular-nums; }.score-change span { color: #798b98; }.score-change i { color: #a2afb8; font-style: normal; }.score-change strong { color: #1e6d93; font-size: 15px; }
.change-banner { display: grid; grid-template-columns: 1fr 1.2fr 1.3fr; gap: 10px; margin-bottom: 14px; }.change-banner.mini { grid-template-columns: repeat(3, 1fr); }.change-banner > div { background: #f5f8fa; border: 1px solid #e3ebf0; border-radius: 10px; padding: 10px 12px; min-width: 0; }.change-banner span { display: block; color: var(--jx-muted); font-size: 11px; margin-bottom: 5px; }.change-banner strong { font-size: 13px; color: #24475f; word-break: break-word; }
.compare-grid { display: grid; grid-template-columns: 1fr 34px 1fr; align-items: center; gap: 8px; margin-bottom: 16px; }.compare-card { border-radius: 13px; padding: 14px 16px; border: 1px solid #e0e8ed; }.compare-card.old { background: #fbf7f6; }.compare-card.new { background: #f3faf6; }.compare-card h4 { margin: 0 0 10px; font-size: 14px; }.compare-card dl { display: grid; grid-template-columns: 58px 1fr; gap: 8px 10px; margin: 0; }.compare-card dt { color: var(--jx-muted); }.compare-card dd { margin: 0; font-weight: 600; font-variant-numeric: tabular-nums; }.compare-card dd.large { font-size: 20px; color: #205f84; }.compare-arrow { text-align: center; font-size: 22px; color: #8ba0ae; }
.detail-item.span-2 { grid-column: 1 / -1; }.score-target { display: grid; grid-template-columns: 1.1fr 1.4fr 1fr; gap: 9px; background: #f5f8fa; border: 1px solid #e2eaf0; border-radius: 11px; padding: 12px; }.score-target span { display: block; font-size: 11px; color: var(--jx-muted); margin-bottom: 4px; }.score-target strong { font-size: 13px; color: #21465e; }
@media (max-width: 650px) { .change-banner, .change-banner.mini, .score-target { grid-template-columns: 1fr; } .compare-grid { grid-template-columns: 1fr; }.compare-arrow { transform: rotate(90deg); }.detail-item.span-2 { grid-column: auto; } }
</style>