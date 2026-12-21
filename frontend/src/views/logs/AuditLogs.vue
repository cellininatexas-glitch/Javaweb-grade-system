<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { get } from '@/api/http'
import { auditActionLabels } from '@/types'

const loading = ref(false), list = ref<any[]>([]), total = ref(0), page = ref(1), size = ref(20)
const dateRange = ref<[string, string] | null>(null)
const filters = reactive({ keyword: '', action: '' })
const query = () => ({
  page: page.value, size: size.value, keyword: filters.keyword.trim() || undefined,
  action: filters.action || undefined, startDate: dateRange.value?.[0], endDate: dateRange.value?.[1]
})
const actionType = (action: string) => action.includes('REJECT') ? 'danger' : action.includes('APPROVE') ? 'success' : action === 'SUBMIT' ? 'warning' : 'info'
async function load() {
  loading.value = true
  try { const res: any = await get('/logs/audit', query()); list.value = res.records || []; total.value = res.total || 0 } finally { loading.value = false }
}
function search() { page.value = 1; load() }
function reset() { filters.keyword = ''; filters.action = ''; dateRange.value = null; search() }
function onSize(value: number) { size.value = value; page.value = 1; load() }
onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>成绩审计日志</h2><p>追踪成绩保存、提交、审核、退回以及变更申请与审批的前后值、原因、操作人和操作时间，审计记录不可删除。</p></div>
      <div class="page-actions"><el-button :loading="loading" @click="load">刷新审计记录</el-button></div>
    </div>
    <div class="panel">
      <div class="toolbar">
        <el-input v-model="filters.keyword" class="wide" clearable placeholder="学号 / 姓名 / 教学班 / 操作人 / 原因" @keyup.enter="search" />
        <el-select v-model="filters.action" placeholder="全部动作" clearable @change="search"><el-option v-for="(label, key) in auditActionLabels" :key="key" :label="label" :value="key" /></el-select>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" @change="search" />
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="reset">重置</el-button>
      </div>
      <el-table v-loading="loading" :data="list" stripe :empty-text="loading ? '正在加载…' : '没有符合条件的成绩审计记录'">
        <el-table-column type="expand" width="46">
          <template #default="{ row }">
            <div class="audit-expand">
              <div><span>记录 ID</span><strong>{{ row.id }}</strong></div>
              <div><span>成绩 ID</span><strong>{{ row.scoreId ?? '—' }}</strong></div>
              <div><span>教学班 ID</span><strong>{{ row.teachingClassId ?? '—' }}</strong></div>
              <div><span>操作时间</span><strong class="mono">{{ row.createdAt || '—' }}</strong></div>
              <div class="full"><span>变更前成绩快照</span><strong class="snapshot before">{{ row.beforeValue || '—' }}</strong></div>
              <div class="full"><span>变更后成绩快照</span><strong class="snapshot after">{{ row.afterValue || '—' }}</strong></div>
              <div class="full"><span>原因 / 审核意见</span><strong>{{ row.reason || '—' }}</strong></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="175"><template #default="{ row }"><span class="mono">{{ row.createdAt || '—' }}</span></template></el-table-column>
        <el-table-column label="学生" min-width="140"><template #default="{ row }"><strong>{{ row.studentName || '—' }}</strong><div class="cell-sub mono">{{ row.studentNo || '—' }}</div></template></el-table-column>
        <el-table-column label="教学班" min-width="160"><template #default="{ row }"><span class="mono">{{ row.teachingClassCode || '—' }}</span></template></el-table-column>
        <el-table-column label="动作" width="110" align="center"><template #default="{ row }"><el-tag size="small" :type="actionType(row.action)">{{ auditActionLabels[row.action] || row.action }}</el-tag></template></el-table-column>
        <el-table-column label="变更后摘要" min-width="260" show-overflow-tooltip><template #default="{ row }">{{ row.afterValue || '—' }}</template></el-table-column>
        <el-table-column prop="reason" label="原因 / 意见" min-width="170" show-overflow-tooltip><template #default="{ row }">{{ row.reason || '—' }}</template></el-table-column>
        <el-table-column prop="operatorName" label="操作人" width="105" />
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next" background @current-change="load" @size-change="onSize" /></div>
    </div>
  </div>
</template>

<style scoped>
.audit-expand { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 10px 14px; padding: 6px 42px 12px; }
.audit-expand > div { background: #f6f9fb; border: 1px solid #e5ecf1; border-radius: 9px; padding: 9px 11px; min-width: 0; }
.audit-expand .full { grid-column: 1 / -1; }
.audit-expand span { display: block; color: var(--jx-muted); font-size: 11px; margin-bottom: 4px; }
.audit-expand strong { display: block; font-size: 13px; font-weight: 500; word-break: break-all; }
.snapshot { font-family: Consolas, monospace; line-height: 1.7; }
.snapshot.before { border-left: 3px solid #c95b53; padding-left: 9px; }
.snapshot.after { border-left: 3px solid #3c9470; padding-left: 9px; }
@media (max-width: 800px) { .audit-expand { grid-template-columns: repeat(2, 1fr); padding-left: 10px; padding-right: 10px; } }
@media (max-width: 520px) { .audit-expand { grid-template-columns: 1fr; } .audit-expand .full { grid-column: auto; } }
</style>