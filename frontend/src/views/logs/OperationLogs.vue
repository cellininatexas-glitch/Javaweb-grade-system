<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { get } from '@/api/http'

const loading = ref(false), list = ref<any[]>([]), total = ref(0), page = ref(1), size = ref(20)
const dateRange = ref<[string, string] | null>(null)
const filters = reactive({ keyword: '', module: '', result: '' })
const modules = ['系统管理', '基础数据', '教学班', '成绩管理', '统计分析', '成绩变更', '日志管理', '个人中心']
const query = () => ({
  page: page.value, size: size.value, keyword: filters.keyword.trim() || undefined,
  module: filters.module || undefined, result: filters.result || undefined,
  startDate: dateRange.value?.[0], endDate: dateRange.value?.[1]
})
async function load() {
  loading.value = true
  try { const res: any = await get('/logs/operation', query()); list.value = res.records || []; total.value = res.total || 0 } finally { loading.value = false }
}
function search() { page.value = 1; load() }
function reset() { Object.assign(filters, { keyword: '', module: '', result: '' }); dateRange.value = null; search() }
function onSize(value: number) { size.value = value; page.value = 1; load() }
onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>操作日志</h2><p>记录系统写操作与导出行为的操作人、模块、动作、来源地址、执行结果和耗时；不记录密码与访问令牌。</p></div>
      <div class="page-actions"><el-button :loading="loading" @click="load">刷新日志</el-button></div>
    </div>
    <div class="panel">
      <div class="toolbar">
        <el-input v-model="filters.keyword" class="wide" clearable placeholder="账号 / 动作 / 路径 / IP" @keyup.enter="search" />
        <el-select v-model="filters.module" placeholder="全部模块" clearable @change="search"><el-option v-for="m in modules" :key="m" :label="m" :value="m" /></el-select>
        <el-select v-model="filters.result" placeholder="全部结果" clearable @change="search"><el-option label="成功" value="SUCCESS" /><el-option label="失败" value="FAIL" /></el-select>
        <el-date-picker v-model="dateRange" type="daterange" value-format="YYYY-MM-DD" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" @change="search" />
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="reset">重置</el-button>
      </div>
      <el-table v-loading="loading" :data="list" stripe :empty-text="loading ? '正在加载…' : '没有符合条件的操作日志'">
        <el-table-column type="expand" width="46">
          <template #default="{ row }">
            <div class="log-expand">
              <div><span>关联用户 ID</span><strong>{{ row.userId ?? '—' }}</strong></div>
              <div><span>请求方法</span><strong>{{ row.method || '—' }}</strong></div>
              <div class="wide"><span>请求路径</span><strong class="mono">{{ row.path || '—' }}</strong></div>
              <div><span>来源 IP</span><strong class="mono">{{ row.ip || '—' }}</strong></div>
              <div><span>耗时</span><strong>{{ row.durationMs ?? '—' }} ms</strong></div>
              <div class="wide"><span>结果说明</span><strong>{{ row.detail || '—' }}</strong></div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="时间" width="175"><template #default="{ row }"><span class="mono">{{ row.createdAt || '—' }}</span></template></el-table-column>
        <el-table-column prop="username" label="操作人" width="115"><template #default="{ row }">{{ row.username || '匿名/已失效会话' }}</template></el-table-column>
        <el-table-column prop="module" label="模块" width="105" />
        <el-table-column prop="action" label="动作" min-width="130" show-overflow-tooltip />
        <el-table-column label="方法" width="80" align="center"><template #default="{ row }"><el-tag size="small" effect="plain" :type="row.method === 'DELETE' ? 'danger' : row.method === 'POST' ? 'success' : row.method === 'PUT' ? 'warning' : 'info'">{{ row.method }}</el-tag></template></el-table-column>
        <el-table-column label="结果" width="85" align="center"><template #default="{ row }"><el-tag size="small" :type="row.result === 'SUCCESS' ? 'success' : 'danger'">{{ row.result === 'SUCCESS' ? '成功' : '失败' }}</el-tag></template></el-table-column>
        <el-table-column prop="ip" label="来源 IP" width="130"><template #default="{ row }"><span class="mono">{{ row.ip || '—' }}</span></template></el-table-column>
        <el-table-column label="耗时" width="90" align="right"><template #default="{ row }">{{ row.durationMs ?? '—' }} ms</template></el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" :page-size="size" :total="total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next" background @current-change="load" @size-change="onSize" /></div>
    </div>
  </div>
</template>

<style scoped>
.log-expand { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px 18px; padding: 6px 42px 10px; }
.log-expand > div { background: #f6f9fb; border: 1px solid #e5ecf1; border-radius: 9px; padding: 9px 11px; min-width: 0; }
.log-expand .wide { grid-column: 1 / -1; }
.log-expand span { display: block; color: var(--jx-muted); font-size: 11px; margin-bottom: 4px; }
.log-expand strong { display: block; font-size: 13px; font-weight: 500; word-break: break-all; }
@media (max-width: 700px) { .log-expand { grid-template-columns: 1fr; padding-left: 10px; padding-right: 10px; } .log-expand .wide { grid-column: auto; } }
</style>