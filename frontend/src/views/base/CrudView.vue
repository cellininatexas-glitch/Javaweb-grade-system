<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { FormInstance, FormRules } from 'element-plus'
import { get, post, put, del } from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { courseTypeLabels, examTypeLabels, type OptionsData } from '@/types'

type FieldType = 'input' | 'textarea' | 'select' | 'number' | 'date' | 'datetime' | 'switch'
interface FieldDef { prop: string; label: string; type: FieldType; optionsKey?: keyof OptionsData; required?: boolean; min?: number; max?: number; precision?: number; placeholder?: string; span?: boolean; maxlength?: number; minWidth?: number }
interface ColumnDef { prop: string; label: string; width?: number; minWidth?: number; format?: 'status' | 'courseType' | 'examType' | 'current' | 'gender'; subProp?: string; align?: 'left' | 'center' }
interface FilterDef { prop: string; label: string; optionsKey: keyof OptionsData }
interface ResourceDef { title: string; desc: string; api: string; perm: string; keyword: string; filter?: FilterDef; columns: ColumnDef[]; fields: FieldDef[]; defaults: () => Record<string, any> }

const auth = useAuthStore(); const route = useRoute()
const options = reactive<OptionsData>({ colleges: [], majors: [], classes: [], teachers: [], courses: [], semesters: [], students: [] })
const defaultFilter = () => ({ keyword: '', filterId: undefined as number | undefined })
const list = ref<any[]>([]); const total = ref(0); const page = ref(1); const size = ref(10); const loading = ref(false); const seq = ref(0)
const filters = reactive(defaultFilter())
const dialogVisible = ref(false); const saving = ref(false); const formRef = ref<FormInstance>(); const editingId = ref<number | null>(null)
const form = reactive<Record<string, any>>({})
const year = new Date().getFullYear()

const configs: Record<string, ResourceDef> = {
  colleges: {
    title: '学院管理', desc: '维护学校下属学院的基础信息，是专业、教师与课程归属的源头。', api: '/base/colleges', perm: 'base:college', keyword: '学院代码 / 名称',
    columns: [{ prop: 'code', label: '学院代码', width: 125 }, { prop: 'name', label: '学院名称', minWidth: 210 }, { prop: 'description', label: '学院简介', minWidth: 260 }, { prop: 'createdAt', label: '创建时间', width: 170 }],
    fields: [{ prop: 'code', label: '学院代码', type: 'input', required: true, maxlength: 20 }, { prop: 'name', label: '学院名称', type: 'input', required: true, maxlength: 100 }, { prop: 'description', label: '学院简介', type: 'textarea', span: true, maxlength: 255, placeholder: '可选，简要说明学院定位与特色' }],
    defaults: () => ({ code: '', name: '', description: '' })
  },
  majors: {
    title: '专业管理', desc: '维护各学院开设的专业、专业代码与标准学制。', api: '/base/majors', perm: 'base:major', keyword: '专业代码 / 名称', filter: { prop: 'collegeId', label: '所属学院', optionsKey: 'colleges' },
    columns: [{ prop: 'collegeName', label: '所属学院', minWidth: 190 }, { prop: 'code', label: '专业代码', width: 130 }, { prop: 'name', label: '专业名称', minWidth: 180 }, { prop: 'duration', label: '学制（年）', width: 105, align: 'center' }],
    fields: [{ prop: 'collegeId', label: '所属学院', type: 'select', optionsKey: 'colleges', required: true }, { prop: 'code', label: '专业代码', type: 'input', required: true, maxlength: 20 }, { prop: 'name', label: '专业名称', type: 'input', required: true, maxlength: 100 }, { prop: 'duration', label: '学制（年）', type: 'number', required: true, min: 2, max: 8 }],
    defaults: () => ({ collegeId: undefined, code: '', name: '', duration: 4 })
  },
  classes: {
    title: '班级管理', desc: '维护行政班信息；教学班发布时可关联一个或多个行政班生成名单。', api: '/base/classes', perm: 'base:class', keyword: '班级代码 / 名称', filter: { prop: 'majorId', label: '所属专业', optionsKey: 'majors' },
    columns: [{ prop: 'code', label: '班级代码', width: 120 }, { prop: 'name', label: '班级名称', minWidth: 160 }, { prop: 'majorName', label: '所属专业', minWidth: 150 }, { prop: 'collegeName', label: '所属学院', minWidth: 170 }, { prop: 'grade', label: '年级', width: 80, align: 'center' }, { prop: 'studentCount', label: '学生数', width: 85, align: 'center' }],
    fields: [{ prop: 'majorId', label: '所属专业', type: 'select', optionsKey: 'majors', required: true }, { prop: 'grade', label: '年级', type: 'number', required: true, min: 2000, max: 2100 }, { prop: 'code', label: '班级代码', type: 'input', required: true, maxlength: 30 }, { prop: 'name', label: '班级名称', type: 'input', required: true, maxlength: 100 }],
    defaults: () => ({ majorId: undefined, code: '', name: '', grade: year })
  },
  students: {
    title: '学生管理', desc: '维护学生学籍与联系方式。学生账号在用户管理中建立并与学号关联。', api: '/base/students', perm: 'base:student', keyword: '学号 / 姓名', filter: { prop: 'classId', label: '行政班', optionsKey: 'classes' },
    columns: [{ prop: 'studentNo', label: '学号', width: 130 }, { prop: 'name', label: '姓名', width: 110 }, { prop: 'gender', label: '性别', width: 70, align: 'center' }, { prop: 'className', label: '行政班', minWidth: 140 }, { prop: 'majorName', label: '专业', minWidth: 130 }, { prop: 'enrollmentYear', label: '入学年份', width: 95, align: 'center' }, { prop: 'phone', label: '联系电话', width: 130 }, { prop: 'status', label: '状态', width: 80, align: 'center', format: 'status' }],
    fields: [{ prop: 'studentNo', label: '学号', type: 'input', required: true, maxlength: 30 }, { prop: 'name', label: '姓名', type: 'input', required: true, maxlength: 50 }, { prop: 'gender', label: '性别', type: 'select', required: true }, { prop: 'classId', label: '行政班', type: 'select', optionsKey: 'classes', required: true }, { prop: 'enrollmentYear', label: '入学年份', type: 'number', required: true, min: 2000, max: 2100 }, { prop: 'status', label: '学籍状态', type: 'switch' }, { prop: 'phone', label: '联系电话', type: 'input', maxlength: 20, placeholder: '可选，6–20 位数字、+ 或 -' }, { prop: 'email', label: '电子邮箱', type: 'input', maxlength: 100, placeholder: '可选' }],
    defaults: () => ({ studentNo: '', name: '', gender: '男', classId: undefined, enrollmentYear: year, phone: '', email: '', status: 1 })
  },
  teachers: {
    title: '教师管理', desc: '维护任课教师档案。教师账号与教师工号关联后，可进入本人教学班录入成绩。', api: '/base/teachers', perm: 'base:teacher', keyword: '工号 / 姓名', filter: { prop: 'collegeId', label: '所属学院', optionsKey: 'colleges' },
    columns: [{ prop: 'teacherNo', label: '工号', width: 125 }, { prop: 'name', label: '姓名', width: 110 }, { prop: 'gender', label: '性别', width: 70, align: 'center' }, { prop: 'collegeName', label: '所属学院', minWidth: 190 }, { prop: 'title', label: '职称', width: 105 }, { prop: 'phone', label: '联系电话', width: 130 }, { prop: 'status', label: '状态', width: 80, align: 'center', format: 'status' }],
    fields: [{ prop: 'teacherNo', label: '工号', type: 'input', required: true, maxlength: 30 }, { prop: 'name', label: '姓名', type: 'input', required: true, maxlength: 50 }, { prop: 'gender', label: '性别', type: 'select', required: true }, { prop: 'collegeId', label: '所属学院', type: 'select', optionsKey: 'colleges', required: true }, { prop: 'title', label: '职称', type: 'input', required: true, maxlength: 50 }, { prop: 'status', label: '在职状态', type: 'switch' }, { prop: 'phone', label: '联系电话', type: 'input', maxlength: 20, placeholder: '可选' }, { prop: 'email', label: '电子邮箱', type: 'input', maxlength: 100, placeholder: '可选' }],
    defaults: () => ({ teacherNo: '', name: '', gender: '男', collegeId: undefined, title: '讲师', phone: '', email: '', status: 1 })
  },
  courses: {
    title: '课程管理', desc: '维护课程代码、学分、学时与考核方式，供教学班与成绩统计引用。', api: '/base/courses', perm: 'base:course', keyword: '课程代码 / 名称', filter: { prop: 'collegeId', label: '开课学院', optionsKey: 'colleges' },
    columns: [{ prop: 'code', label: '课程代码', width: 110 }, { prop: 'name', label: '课程名称', minWidth: 190 }, { prop: 'collegeName', label: '开课学院', minWidth: 180 }, { prop: 'credit', label: '学分', width: 75, align: 'center' }, { prop: 'hours', label: '学时', width: 75, align: 'center' }, { prop: 'courseType', label: '课程性质', width: 95, align: 'center', format: 'courseType' }, { prop: 'examType', label: '考核方式', width: 105, align: 'center', format: 'examType' }],
    fields: [{ prop: 'code', label: '课程代码', type: 'input', required: true, maxlength: 20 }, { prop: 'name', label: '课程名称', type: 'input', required: true, maxlength: 100 }, { prop: 'collegeId', label: '开课学院', type: 'select', optionsKey: 'colleges', required: true }, { prop: 'credit', label: '学分', type: 'number', required: true, min: 0.5, max: 20, precision: 1 }, { prop: 'hours', label: '学时', type: 'number', required: true, min: 1, max: 500 }, { prop: 'courseType', label: '课程性质', type: 'select', required: true }, { prop: 'examType', label: '考核方式', type: 'select', required: true }],
    defaults: () => ({ code: '', name: '', collegeId: undefined, credit: 3, hours: 48, courseType: 'REQUIRED', examType: 'CLOSED_BOOK' })
  },
  semesters: {
    title: '学期管理', desc: '维护学年学期、教学起止日期以及选课、成绩录入窗口；同一时刻仅允许一个当前学期。', api: '/base/semesters', perm: 'base:semester', keyword: '学年 / 学期名称',
    columns: [{ prop: 'academicYear', label: '学年', width: 115 }, { prop: 'term', label: '学期', width: 70, align: 'center' }, { prop: 'name', label: '学期名称', minWidth: 185 }, { prop: 'startDate', label: '开始日期', width: 110 }, { prop: 'endDate', label: '结束日期', width: 110 }, { prop: 'entryStart', label: '录入开始', width: 170 }, { prop: 'entryEnd', label: '录入截止', width: 170 }, { prop: 'isCurrent', label: '当前学期', width: 90, align: 'center', format: 'current' }],
    fields: [{ prop: 'academicYear', label: '学年', type: 'input', required: true, placeholder: '例如 2026-2027' }, { prop: 'term', label: '学期', type: 'select', required: true }, { prop: 'name', label: '学期名称', type: 'input', required: true, maxlength: 100, span: true }, { prop: 'startDate', label: '教学开始日期', type: 'date', required: true }, { prop: 'endDate', label: '教学结束日期', type: 'date', required: true }, { prop: 'selectStart', label: '选课开始时间', type: 'datetime', required: true }, { prop: 'selectEnd', label: '选课结束时间', type: 'datetime', required: true }, { prop: 'entryStart', label: '成绩录入开始', type: 'datetime', required: true }, { prop: 'entryEnd', label: '成绩录入截止', type: 'datetime', required: true }, { prop: 'isCurrent', label: '设为当前学期', type: 'switch', span: true }],
    defaults: () => ({ academicYear: '2026-2027', term: 1, name: '', startDate: '', endDate: '', selectStart: '', selectEnd: '', entryStart: '', entryEnd: '', isCurrent: 0 })
  }
}
const current = computed<ResourceDef>(() => configs[String(route.params.resource)] || configs.colleges)
const canManage = computed(() => auth.has(`${current.value.perm}:manage`))
const rules = computed<FormRules>(() => {
  const out: FormRules = {}
  for (const f of current.value.fields) {
    const arr: any[] = []
    if (f.required) arr.push({ required: true, message: `请填写${f.label}`, trigger: f.type === 'select' || f.type === 'date' || f.type === 'datetime' ? 'change' : 'blur' })
    if (f.prop === 'academicYear') arr.push({ pattern: /^\d{4}-\d{4}$/, message: '学年格式应为 2026-2027', trigger: 'blur' })
    if (f.prop === 'email') arr.push({ type: 'email', message: '邮箱格式不正确', trigger: 'blur' })
    if (f.prop === 'code' || f.prop === 'studentNo' || f.prop === 'teacherNo') arr.push({ pattern: /^[A-Za-z0-9_-]+$/, message: '仅支持字母、数字、下划线和连字符', trigger: 'blur' })
    out[f.prop] = arr
  }
  return out
})
function selectOptions(f: FieldDef | FilterDef | ColumnDef) {
  if ('optionsKey' in f && f.optionsKey) return options[f.optionsKey] || []
  if (f.prop === 'gender') return [{ id: 1, name: '男' }, { id: 2, name: '女' }]
  if (f.prop === 'term') return [{ id: 1, name: '第一学期' }, { id: 2, name: '第二学期' }]
  if (f.prop === 'courseType') return [{ id: 1, name: '必修', code: 'REQUIRED' }, { id: 2, name: '选修', code: 'ELECTIVE' }]
  if (f.prop === 'examType') return [{ id: 1, name: '闭卷', code: 'CLOSED_BOOK' }, { id: 2, name: '开卷', code: 'OPEN_BOOK' }, { id: 3, name: '考核改革', code: 'EXAM_REFORM' }]
  return []
}
const optionValue = (f: any, o: any) => ['gender', 'term', 'courseType', 'examType'].includes(f.prop) ? (f.prop === 'gender' ? o.name : f.prop === 'term' ? o.id : o.code) : o.id
const optionLabel = (f: any, o: any) => f.prop === 'term' ? o.name : o.name
function display(row: any, c: ColumnDef) {
  const v = row[c.prop]
  if (v === null || v === undefined || v === '') return '—'
  return String(v)
}
async function loadOptions() { const data = await get<OptionsData>('/base/options'); Object.assign(options, data) }
async function load() {
  const token = ++seq.value; loading.value = true
  try {
    const cfg = current.value
    const params: Record<string, any> = { page: page.value, size: size.value }
    if (filters.keyword.trim()) params.keyword = filters.keyword.trim()
    if (cfg.filter && filters.filterId) params[cfg.filter.prop] = filters.filterId
    const data: any = await get(cfg.api, params)
    if (token !== seq.value) return
    list.value = data.records || []; total.value = data.total || 0
  } catch { if (token === seq.value) { list.value = []; total.value = 0 } } finally { if (token === seq.value) loading.value = false }
}
function search() { page.value = 1; load() }
function resetFilters() { filters.keyword = ''; filters.filterId = undefined; search() }
function openCreate() {
  editingId.value = null
  for (const k of Object.keys(form)) delete form[k]
  Object.assign(form, current.value.defaults())
  dialogVisible.value = true
  setTimeout(() => formRef.value?.clearValidate(), 0)
}
function openEdit(row: any) {
  editingId.value = row.id
  for (const k of Object.keys(form)) delete form[k]
  for (const f of current.value.fields) form[f.prop] = row[f.prop] ?? current.value.defaults()[f.prop]
  dialogVisible.value = true
  setTimeout(() => formRef.value?.clearValidate(), 0)
}
function cleanPayload() {
  const o: Record<string, any> = {}
  for (const f of current.value.fields) { const v = form[f.prop]; o[f.prop] = typeof v === 'string' ? v.trim() : v }
  return o
}
async function save() {
  const valid = await formRef.value?.validate().catch(() => false); if (!valid) return
  saving.value = true
  try {
    if (editingId.value) { await put(`${current.value.api}/${editingId.value}`, cleanPayload()); ElMessage.success('修改已保存') }
    else { await post(current.value.api, cleanPayload()); ElMessage.success('新增成功') }
    dialogVisible.value = false; await loadOptions(); await load()
  } catch { /* handled */ } finally { saving.value = false }
}
async function remove(row: any) {
  await ElMessageBox.confirm(`确定删除“${row.name || row.code || row.studentNo || row.teacherNo}”吗？已关联业务数据时系统会阻止删除。`, '删除确认', { type: 'warning', confirmButtonText: '确认删除', cancelButtonText: '取消' }).catch(() => null).then(async (ok) => {
    if (ok !== 'confirm') return
    try { await del(`${current.value.api}/${row.id}`); ElMessage.success('删除成功'); if (list.value.length === 1 && page.value > 1) page.value--; await loadOptions(); await load() } catch { /* handled */ }
  })
}
watch(() => route.params.resource, async () => { page.value = 1; size.value = 10; Object.assign(filters, defaultFilter()); list.value = []; total.value = 0; await load() })
onMounted(async () => { try { await loadOptions() } catch { /* handled */ } await load() })
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div><h2>{{ current.title }}</h2><p>{{ current.desc }}</p></div>
      <div class="page-actions"><el-button v-if="canManage" type="primary" @click="openCreate">新增{{ current.title.replace('管理', '') }}</el-button></div>
    </div>
    <div class="panel">
      <div class="toolbar">
        <el-input v-model="filters.keyword" class="wide" :placeholder="`搜索 ${current.keyword}`" clearable @keyup.enter="search" @clear="search" />
        <el-select v-if="current.filter" v-model="filters.filterId" :placeholder="current.filter.label" clearable filterable @change="search"><el-option v-for="o in selectOptions(current.filter)" :key="o.id" :label="o.name" :value="o.id" /></el-select>
        <el-button type="primary" plain @click="search">查询</el-button><el-button @click="resetFilters">重置</el-button>
        <span class="muted result-count">共 {{ total }} 条记录</span>
      </div>
      <el-table v-loading="loading" :data="list" stripe style="width: 100%" :empty-text="loading ? '正在加载…' : '暂无数据'">
        <el-table-column v-for="c in current.columns" :key="c.prop" :prop="c.prop" :label="c.label" :width="c.width" :min-width="c.minWidth" :align="c.align || 'left'" show-overflow-tooltip>
          <template #default="{ row }">
            <template v-if="c.format === 'status'"><el-tag size="small" :type="row[c.prop] === 1 ? 'success' : 'info'" effect="light">{{ row[c.prop] === 1 ? '启用' : '停用' }}</el-tag></template>
            <template v-else-if="c.format === 'current'"><el-tag size="small" :type="row[c.prop] === 1 ? 'success' : 'info'" effect="plain">{{ row[c.prop] === 1 ? '当前学期' : '非当前' }}</el-tag></template>
            <template v-else-if="c.format === 'courseType'"><el-tag size="small" effect="plain">{{ courseTypeLabels[row[c.prop]] || row[c.prop] }}</el-tag></template>
            <template v-else-if="c.format === 'examType'">{{ examTypeLabels[row[c.prop]] || row[c.prop] }}</template>
            <template v-else>{{ display(row, c) }}<div v-if="c.subProp && row[c.subProp]" class="cell-sub">{{ row[c.subProp] }}</div></template>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="148" fixed="right" align="center">
          <template #default="{ row }">
            <el-button v-if="canManage" link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button v-if="canManage" link type="danger" @click="remove(row)">删除</el-button>
            <span v-if="!canManage" class="muted">只读</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager"><el-pagination v-model:current-page="page" v-model:page-size="size" :total="total" :page-sizes="[10, 20, 50, 100]" layout="total, sizes, prev, pager, next, jumper" background @current-change="load" @size-change="page = 1; load()" /></div>
    </div>

    <el-dialog v-model="dialogVisible" :title="(editingId ? '编辑' : '新增') + current.title.replace('管理', '')" width="660px" destroy-on-close :close-on-click-modal="false">
      <el-form ref="formRef" :model="form" :rules="rules" label-position="top" @submit.prevent>
        <div class="form-grid">
          <el-form-item v-for="f in current.fields" :key="f.prop" :label="f.label" :prop="f.prop" :class="{ 'span-2': f.span || f.type === 'textarea' }">
            <el-input v-if="f.type === 'input'" v-model="form[f.prop]" :maxlength="f.maxlength" :placeholder="f.placeholder" clearable />
            <el-input v-else-if="f.type === 'textarea'" v-model="form[f.prop]" type="textarea" :rows="3" :maxlength="f.maxlength" show-word-limit :placeholder="f.placeholder" />
            <el-select v-else-if="f.type === 'select'" v-model="form[f.prop]" filterable style="width: 100%" :placeholder="`请选择${f.label}`"><el-option v-for="o in selectOptions(f)" :key="optionValue(f, o)" :label="optionLabel(f, o)" :value="optionValue(f, o)" /></el-select>
            <el-input-number v-else-if="f.type === 'number'" v-model="form[f.prop]" :min="f.min" :max="f.max" :precision="f.precision" controls-position="right" style="width: 100%" />
            <el-date-picker v-else-if="f.type === 'date'" v-model="form[f.prop]" type="date" value-format="YYYY-MM-DD" format="YYYY-MM-DD" style="width: 100%" :placeholder="`请选择${f.label}`" />
            <el-date-picker v-else-if="f.type === 'datetime'" v-model="form[f.prop]" type="datetime" value-format="YYYY-MM-DD HH:mm:ss" format="YYYY-MM-DD HH:mm:ss" style="width: 100%" :placeholder="`请选择${f.label}`" />
            <el-switch v-else-if="f.type === 'switch'" v-model="form[f.prop]" :active-value="1" :inactive-value="0" active-text="开启" inactive-text="关闭" />
          </el-form-item>
        </div>
      </el-form>
      <template #footer><el-button @click="dialogVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </div>
</template>

<style scoped>
.result-count { margin-left: auto; font-size: 12px; }
</style>