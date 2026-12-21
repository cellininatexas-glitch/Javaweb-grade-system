<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { get, post } from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const canAction = computed(() => auth.has('score:review:action'))
const loading = ref(false), saving = ref(false), list = ref<any[]>([]), total = ref(0), page = ref(1), size = ref(10)
const dialog = ref(false), mode = ref<'approve' | 'reject'>('approve'), current = ref<any>({}), comment = ref('')
const title = computed(() => mode.value === 'approve' ? '审核通过成绩' : '退回成绩整改')

async function load() {
  loading.value = true
  try { const res: any = await get('/scores/review/pending', { page: page.value, size: size.value }); list.value = res.records || []; total.value = res.total || 0 } finally { loading.value = false }
}
function open(row: any, m: 'approve' | 'reject') { current.value = row; mode.value = m; comment.value = ''; dialog.value = true }
async function confirmAction() {
  if (mode.value === 'reject' && !comment.value.trim()) return ElMessage.warning('退回时必须填写整改原因')
  saving.value = true
  try {
    if (mode.value === 'approve') await post(`/scores/review/${current.value.id}/approve`, { comment: comment.value.trim() || null })
    else await post(`/scores/review/${current.value.id}/reject`, { reason: comment.value.trim() })
    ElMessage.success(mode.value === 'approve' ? '成绩已审核通过，学生可查询' : '成绩已退回任课教师整改'); dialog.value = false; await load()
  } finally { saving.value = false }
}
onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>成绩审核</h2><p>审核任课教师提交的整班成绩。通过后成绩生效并进入统计，退回后教师可修改并重新提交。</p></div>
      <div class="page-actions"><el-button :loading="loading" @click="load">刷新待办</el-button></div>
    </div>
    <div class="panel">
      <div class="hint-box" style="margin-bottom: 14px">待审核列表按教学班聚合展示。审核前请核对课程、教师、成绩条数与提交时间；审核操作将写入成绩审计日志。</div>
      <el-table v-loading="loading" :data="list" stripe :empty-text="loading ? '正在加载…' : '当前没有待审核的成绩批次'">
        <el-table-column label="教学班" min-width="210"><template #default="{ row }"><strong>{{ row.code }}</strong><div class="cell-sub">{{ row.courseName }} · {{ row.semesterName }}</div></template></el-table-column>
        <el-table-column prop="teacherName" label="任课教师" width="110" />
        <el-table-column label="提交情况" width="155"><template #default="{ row }"><strong>{{ row.submittedCount }}</strong> / {{ row.scoreCount }} 条<div class="cell-sub">已提交 / 全部成绩</div></template></el-table-column>
        <el-table-column label="最近提交时间" width="175"><template #default="{ row }"><span class="mono">{{ row.submittedAt || '—' }}</span></template></el-table-column>
        <el-table-column label="状态" width="100"><template #default><el-tag type="warning" size="small">待审核</el-tag></template></el-table-column>
        <el-table-column label="审核操作" width="190" fixed="right" align="center">
          <template #default="{ row }">
            <template v-if="canAction"><el-button type="success" plain size="small" @click="open(row, 'approve')">通过</el-button><el-button type="danger" plain size="small" style="margin-left:8px" @click="open(row, 'reject')">退回</el-button></template>
            <span v-else class="muted">无审核操作权限</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" v-model:page-size="size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" background @current-change="load" @size-change="page = 1; load()" /></div>
    </div>

    <el-dialog v-model="dialog" :title="title" width="520px" :close-on-click-modal="false">
      <div class="review-target"><span>教学班</span><strong>{{ current.code }} · {{ current.courseName }}</strong><small>{{ current.teacherName }} · {{ current.semesterName }} · {{ current.scoreCount }} 条成绩</small></div>
      <div v-if="mode === 'approve'" class="hint-box success">通过后该教学班全部已提交成绩将生效，学生可查询、统计将纳入计算；如需修改须走成绩变更审批流程。</div>
      <div v-else class="hint-box warn">退回后该教学班成绩将解锁，任课教师可修改全部成绩后重新提交。</div>
      <el-form label-position="top" style="margin-top: 16px">
        <el-form-item :label="mode === 'approve' ? '审核意见（选填）' : '退回整改原因（必填）'" :required="mode === 'reject'">
          <el-input v-model="comment" type="textarea" :rows="4" maxlength="500" show-word-limit :placeholder="mode === 'approve' ? '如：成绩比例与试卷分析核对无误' : '请说明需要核对或修改的具体内容'" />
        </el-form-item>
      </el-form>
      <template #footer><el-button @click="dialog = false">取消</el-button><el-button :type="mode === 'approve' ? 'success' : 'danger'" :loading="saving" @click="confirmAction">{{ mode === 'approve' ? '确认通过' : '确认退回' }}</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.review-target { background: #f6f9fb; border: 1px solid #e4ebf0; border-radius: 11px; padding: 13px 15px; }
.review-target span, .review-target small { display: block; color: var(--jx-muted); font-size: 12px; }
.review-target strong { display: block; margin: 5px 0; font-size: 16px; color: #1c4560; }
</style>