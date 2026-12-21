export interface PageResult<T = any> {
  records: T[]
  total: number
  page: number
  size: number
  pages?: number
}
export interface OptionItem {
  id: number
  name: string
  code?: string
  [key: string]: any
}
export interface OptionsData {
  colleges: OptionItem[]
  majors: OptionItem[]
  classes: OptionItem[]
  teachers: OptionItem[]
  courses: OptionItem[]
  semesters: OptionItem[]
  students: OptionItem[]
}
export type MarkType = 'NORMAL' | 'ABSENT' | 'DEFERRED' | 'CHEAT'
export const markLabels: Record<string, string> = {
  NORMAL: '正常', ABSENT: '缺考', DEFERRED: '缓考', CHEAT: '作弊'
}
export const statusLabels: Record<string, string> = {
  DRAFT: '草稿', SUBMITTED: '待审核', APPROVED: '已通过', REJECTED: '已退回',
  PENDING: '待审批', PUBLISHED: '已发布', CLOSED: '已关闭'
}
export const roleLabels: Record<string, string> = { ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生' }
export const courseTypeLabels: Record<string, string> = { REQUIRED: '必修', ELECTIVE: '选修' }
export const examTypeLabels: Record<string, string> = { CLOSED_BOOK: '闭卷', OPEN_BOOK: '开卷', EXAM_REFORM: '考核改革' }
export const auditActionLabels: Record<string, string> = {
  SAVE: '保存草稿', SUBMIT: '提交审核', APPROVE: '审核通过', REJECT: '审核退回',
  CHANGE_APPLY: '变更申请', CHANGE_APPROVE: '变更通过', CHANGE_REJECT: '变更驳回'
}
export function formatScore(value: any, dash = '—') {
  return value === null || value === undefined || value === '' ? dash : Number(value).toFixed(2)
}
export function formatRatio(value: any) {
  return `${Number(value ?? 0)}%`
}