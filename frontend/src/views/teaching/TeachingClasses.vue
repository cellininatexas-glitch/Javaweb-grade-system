<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { get, post, put, del } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { statusLabels } from '@/types'

const auth = useAuthStore()
const canManage = computed(() => auth.has('teaching:class:manage'))
const loading = ref(false), saving = ref(false), rosterSaving = ref(false)
const list = ref<any[]>([]), total = ref(0), page = ref(1), size = ref(10)
const options = reactive<any>({ courses: [], teachers: [], semesters: [], classes: [], students: [] })
const filters = reactive<any>({ semesterId: undefined, status: '', keyword: '' })
const drawer = ref(false), detailLoading = ref(false), detail = ref<any>({}), roster = ref<any[]>([])
const dialog = ref(false), editingId = ref<number | null>(null)
const formRef = ref()
const form = reactive<any>({ code: '', courseId: undefined, teacherId: undefined, semesterId: undefined, capacity: 60, usualRatio: 30, midtermRatio: 20, finalRatio: 50, classIds: [] })
const addStudentId = ref<number | undefined>()
const rules = {
  code: [{ required: true, message: '请输入教学班代码', trigger: 'blur' }],
  courseId: [{ required: true, message: '请选择课程', trigger: 'change' }],
  teacherId: [{ required: true, message: '请选择授课教师', trigger: 'change' }],
  semesterId: [{ required: true, message: '请选择学期', trigger: 'change' }],
  capacity: [{ required: true, message: '请输入容量', trigger: 'change' }]
}
const ratioTotal = computed(() => Number(form.usualRatio || 0) + Number(form.midtermRatio || 0) + Number(form.finalRatio || 0))
const availableStudents = computed(() => options.students.filter((s: any) => !roster.value.some((r: any) => r.studentId === s.id)))
const tagType = (s: string) => s === 'PUBLISHED' ? 'success' : s === 'CLOSED' ? 'info' : 'warning'

async function load() {
  loading.value = true
  try {
    const data: any = await get('/teaching-classes', { page: page.value, size: size.value, semesterId: filters.semesterId || undefined, status: filters.status || undefined, keyword: filters.keyword || undefined })
    list.value = data.records || []; total.value = data.total || 0
  } finally { loading.value = false }
}
function search() { page.value = 1; load() }
function resetFilters() { Object.assign(filters, { semesterId: undefined, status: '', keyword: '' }); search() }
async function loadOptions() { Object.assign(options, await get('/base/options')) }

async function openDetail(row: any) {
  drawer.value = true; detailLoading.value = true; addStudentId.value = undefined
  try {
    const [d, r]: any[] = await Promise.all([get(`/teaching-classes/${row.id}`), get(`/teaching-classes/${row.id}/roster`)])
    detail.value = d; roster.value = r.records || []
  } finally { detailLoading.value = false }
}
async function refreshDetail() { if (detail.value.id) await openDetail({ id: detail.value.id }); await load() }
function resetForm() { Object.assign(form, { code: '', courseId: undefined, teacherId: undefined, semesterId: options.semesters.find((s: any) => s.isCurrent === 1)?.id, capacity: 60, usualRatio: 30, midtermRatio: 20, finalRatio: 50, classIds: [] }) }
function openCreate() { editingId.value = null; resetForm(); dialog.value = true }
async function openEdit(row: any) {
  const d: any = await get(`/teaching-classes/${row.id}`)
  editingId.value = row.id
  Object.assign(form, { code: d.code, courseId: d.courseId, teacherId: d.teacherId, semesterId: d.semesterId, capacity: d.capacity, usualRatio: Number(d.usualRatio), midtermRatio: Number(d.midtermRatio), finalRatio: Number(d.finalRatio), classIds: d.classIds || [] })
  dialog.value = true
}
async function save() {
  if (!await formRef.value?.validate().catch(() => false)) return
  if (ratioTotal.value !== 100) return ElMessage.warning('平时、期中、期末比例之和必须为 100%')
  if (form.classIds.length > 4) return ElMessage.warning('最多关联 4 个行政班')
  saving.value = true
  try {
    if (editingId.value) await put(`/teaching-classes/${editingId.value}`, form)
    else await post('/teaching-classes', form)
    ElMessage.success(editingId.value ? '教学班已更新' : '教学班草稿已创建'); dialog.value = false; await load()
  } finally { saving.value = false }
}
async function publish(row: any) {
  await ElMessageBox.confirm(`发布后将从关联行政班生成名单，确认发布「${row.code}」？`, '发布教学班', { type: 'warning' })
  await post(`/teaching-classes/${row.id}/publish`); ElMessage.success('教学班已发布，名单已生成'); await load()
}
async function closeClass(row: any) {
  await ElMessageBox.confirm(`关闭后将停止该教学班的名单维护与成绩录入，确认关闭「${row.code}」？`, '关闭教学班', { type: 'warning' })
  await post(`/teaching-classes/${row.id}/close`); ElMessage.success('教学班已关闭'); await load()
}
async function remove(row: any) {
  await ElMessageBox.confirm(`确认删除草稿教学班「${row.code}」？`, '删除确认', { type: 'warning' })
  await del(`/teaching-classes/${row.id}`); ElMessage.success('教学班已删除'); await load()
}
async function addStudent() {
  if (!addStudentId.value) return ElMessage.warning('请选择要加选的学生')
  rosterSaving.value = true
  try { await post(`/teaching-classes/${detail.value.id}/roster`, { studentId: addStudentId.value }); ElMessage.success('学生已加入教学班'); await refreshDetail() } finally { rosterSaving.value = false }
}
async function removeStudent(row: any) {
  await ElMessageBox.confirm(`确认将 ${row.name}（${row.studentNo}）从教学班中退选？`, '退选确认', { type: 'warning' })
  await del(`/teaching-classes/${detail.value.id}/roster/${row.studentId}`); ElMessage.success('学生已退选'); await refreshDetail()
}
onMounted(async () => { await Promise.all([loadOptions(), load()]) })
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>教学班管理</h2><p>维护课程教学班、授课教师、成绩比例与选课名单；发布时按行政班自动生成初始名单。</p></div>
      <div class="page-actions"><el-button v-if="canManage" type="primary" @click="openCreate">新建教学班</el-button></div>
    </div>
    <div class="panel">
      <div class="toolbar">
        <el-select v-model="filters.semesterId" placeholder="全部学期" clearable @change="search"><el-option v-for="o in options.semesters" :key="o.id" :label="o.name" :value="o.id" /></el-select>
        <el-select v-model="filters.status" placeholder="全部状态" clearable @change="search"><el-option label="草稿" value="DRAFT" /><el-option label="已发布" value="PUBLISHED" /><el-option label="已关闭" value="CLOSED" /></el-select>
        <el-input v-model="filters.keyword" class="wide" placeholder="教学班代码 / 课程 / 教师" clearable @keyup.enter="search" @clear="search" />
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button>
        <span class="muted result-count">共 {{ total }} 个教学班</span>
      </div>
      <el-table v-loading="loading" :data="list" stripe :empty-text="loading ? '正在加载…' : '暂无教学班'">
        <el-table-column label="教学班" min-width="160"><template #default="{ row }"><strong>{{ row.code }}</strong><div class="cell-sub">{{ row.courseCode }} · {{ row.courseName }}</div></template></el-table-column>
        <el-table-column prop="teacherName" label="授课教师" width="105" />
        <el-table-column prop="semesterName" label="学期" min-width="165" show-overflow-tooltip />
        <el-table-column label="成绩比例" width="170"><template #default="{ row }"><span class="amount">{{ Number(row.usualRatio) }}% + {{ Number(row.midtermRatio) }}% + {{ Number(row.finalRatio) }}%</span><div class="cell-sub">平时 + 期中 + 期末</div></template></el-table-column>
        <el-table-column label="名单 / 容量" width="115" align="center"><template #default="{ row }"><strong>{{ row.rosterCount }}</strong> / {{ row.capacity }}<div class="cell-sub">已录 {{ row.scoreCount }} 条</div></template></el-table-column>
        <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="tagType(row.status)" size="small">{{ statusLabels[row.status] || row.status }}</el-tag><div v-if="Number(row.submittedCount)>0" class="cell-sub">待审 {{ row.submittedCount }} 条</div></template></el-table-column>
        <el-table-column label="操作" width="270" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情 / 名单</el-button>
            <template v-if="canManage">
              <el-button v-if="row.status === 'DRAFT'" link type="primary" @click="openEdit(row)">编辑</el-button>
              <el-button v-if="row.status === 'DRAFT'" link type="success" @click="publish(row)">发布</el-button>
              <el-button v-if="row.status === 'PUBLISHED' && Number(row.submittedCount) === 0" link type="warning" @click="closeClass(row)">关闭</el-button>
              <el-button v-if="row.status === 'DRAFT' && Number(row.scoreCount) === 0" link type="danger" @click="remove(row)">删除</el-button>
            </template>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" v-model:page-size="size" :total="total" :page-sizes="[10, 20, 50]" layout="total, sizes, prev, pager, next" background @current-change="load" @size-change="page = 1; load()" /></div>
    </div>

    <el-drawer v-model="drawer" title="教学班详情与名单" size="min(760px, 94vw)" destroy-on-close>
      <div v-loading="detailLoading">
        <div class="detail-grid">
          <div class="detail-item"><label>教学班</label><div><strong>{{ detail.code }}</strong> · {{ detail.courseName }}</div></div>
          <div class="detail-item"><label>授课教师</label><div>{{ detail.teacherName }}</div></div>
          <div class="detail-item"><label>学期</label><div>{{ detail.semesterName }}</div></div>
          <div class="detail-item"><label>容量与人数</label><div>{{ detail.rosterCount }} / {{ detail.capacity }} 人</div></div>
          <div class="detail-item"><label>成绩比例</label><div>平时 {{ Number(detail.usualRatio || 0) }}% · 期中 {{ Number(detail.midtermRatio || 0) }}% · 期末 {{ Number(detail.finalRatio || 0) }}%</div></div>
          <div class="detail-item"><label>业务窗口</label><div class="tag-row"><el-tag size="small" :type="detail.entryWindowOpen ? 'success' : 'info'">录入窗口{{ detail.entryWindowOpen ? '开放' : '关闭' }}</el-tag><el-tag size="small" :type="detail.selectWindowOpen ? 'success' : 'info'">选退课窗口{{ detail.selectWindowOpen ? '开放' : '关闭' }}</el-tag></div></div>
          <div class="detail-item span-2"><label>关联行政班</label><div>{{ (detail.classNames || []).join('、') || '按行政班配置生成名单' }}</div></div>
        </div>
        <div class="roster-head"><div><h3>学生名单</h3><span class="muted">共 {{ roster.length }} 人</span></div></div>
        <div v-if="canManage && detail.status === 'PUBLISHED'" class="add-row">
          <el-select v-model="addStudentId" filterable clearable placeholder="按学号或姓名检索学生" :disabled="!detail.selectWindowOpen" style="flex: 1">
            <el-option v-for="s in availableStudents" :key="s.id" :label="`${s.studentNo} · ${s.name}`" :value="s.id" />
          </el-select>
          <el-button type="primary" :loading="rosterSaving" :disabled="!detail.selectWindowOpen" @click="addStudent">加选</el-button>
          <span v-if="!detail.selectWindowOpen" class="muted">当前不在选退课窗口</span>
        </div>
        <el-table :data="roster" size="small" max-height="430" empty-text="暂无学生名单">
          <el-table-column prop="studentNo" label="学号" width="130" />
          <el-table-column prop="name" label="姓名" width="95" />
          <el-table-column prop="className" label="行政班" min-width="150" show-overflow-tooltip />
          <el-table-column label="来源" width="85"><template #default="{ row }"><el-tag size="small" effect="plain">{{ row.source === 'ADD' ? '手工加选' : '行政班生成' }}</el-tag></template></el-table-column>
          <el-table-column label="状态" width="75"><template #default="{ row }"><span :class="row.studentStatus === 1 ? 'text-success' : 'muted'">{{ row.studentStatus === 1 ? '在读' : '停用' }}</span></template></el-table-column>
          <el-table-column v-if="canManage && detail.selectWindowOpen" label="操作" width="75" align="center"><template #default="{ row }"><el-button link type="danger" @click="removeStudent(row)">退选</el-button></template></el-table-column>
        </el-table>
      </div>
    </el-drawer>

    <el-dialog v-model="dialog" :title="editingId ? '编辑教学班' : '新建教学班'" width="700px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <div class="form-grid">
          <el-form-item label="教学班代码" prop="code"><el-input v-model="form.code" maxlength="40" placeholder="如 2026-2027-1-CS0001-01" /></el-form-item>
          <el-form-item label="课程" prop="courseId"><el-select v-model="form.courseId" filterable style="width:100%"><el-option v-for="c in options.courses" :key="c.id" :label="`${c.code} · ${c.name}`" :value="c.id" /></el-select></el-form-item>
          <el-form-item label="授课教师" prop="teacherId"><el-select v-model="form.teacherId" filterable style="width:100%"><el-option v-for="t in options.teachers" :key="t.id" :label="`${t.name}（${t.teacherNo}）`" :value="t.id" /></el-select></el-form-item>
          <el-form-item label="学期" prop="semesterId"><el-select v-model="form.semesterId" style="width:100%"><el-option v-for="s in options.semesters" :key="s.id" :label="s.name" :value="s.id" /></el-select></el-form-item>
          <el-form-item label="容量上限" prop="capacity"><el-input-number v-model="form.capacity" :min="1" :max="500" controls-position="right" style="width:100%" /></el-form-item>
          <el-form-item label="关联行政班（最多 4 个）"><el-select v-model="form.classIds" multiple filterable collapse-tags collapse-tags-tooltip style="width:100%"><el-option v-for="c in options.classes" :key="c.id" :label="`${c.code} · ${c.name}`" :value="c.id" /></el-select></el-form-item>
          <el-form-item label="平时成绩比例（%）"><el-input-number v-model="form.usualRatio" :min="0" :max="100" :precision="1" controls-position="right" style="width:100%" /></el-form-item>
          <el-form-item label="期中成绩比例（%）"><el-input-number v-model="form.midtermRatio" :min="0" :max="100" :precision="1" controls-position="right" style="width:100%" /></el-form-item>
          <el-form-item label="期末成绩比例（%）"><el-input-number v-model="form.finalRatio" :min="0" :max="100" :precision="1" controls-position="right" style="width:100%" /></el-form-item>
          <el-form-item label="比例校验"><div class="ratio-check" :class="{ ok: ratioTotal === 100 }">当前合计 {{ ratioTotal }}% {{ ratioTotal === 100 ? '· 符合要求' : '· 须等于 100%' }}</div></el-form-item>
        </div>
      </el-form>
      <template #footer><el-button @click="dialog = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存草稿</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.result-count { margin-left: auto; font-size: 12px; }
.roster-head { display: flex; justify-content: space-between; align-items: flex-end; margin: 22px 0 10px; }
.roster-head h3 { margin: 0 0 4px; font-size: 15px; color: #24465d; }
.add-row { display: flex; gap: 9px; align-items: center; padding: 10px 12px; border-radius: 10px; background: #f5f8fa; margin-bottom: 12px; }
.ratio-check { width: 100%; height: 32px; display: flex; align-items: center; padding: 0 12px; border-radius: 8px; background: #fff3f2; color: #b24d46; font-size: 12px; }
.ratio-check.ok { background: #edf8f2; color: #2d805c; }
:deep(.detail-item.span-2) { grid-column: 1 / -1; }
</style>