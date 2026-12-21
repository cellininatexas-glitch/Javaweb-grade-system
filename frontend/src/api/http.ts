import axios from 'axios'
import { ElMessage } from 'element-plus'

const client = axios.create({ baseURL: '/api/v1', timeout: 30000 })
client.interceptors.request.use((config) => {
  const token = localStorage.getItem('grade_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})
client.interceptors.response.use(
  (response) => {
    if (response.config.responseType === 'blob') return response
    const body = response.data
    if (body && typeof body === 'object' && 'code' in body) {
      if (body.code === 0) return body.data
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data
    let message = body?.message || error.message || '网络请求失败'
    if (body instanceof Blob) message = status === 401 ? '登录已过期' : `请求失败（${status}）`
    if (status === 401 && !String(error.config?.url || '').includes('/auth/login')) {
      localStorage.removeItem('grade_token')
      localStorage.removeItem('grade_user')
      if (location.pathname !== '/login') location.href = '/login'
    }
    if (!error.config?.silent) ElMessage.error(message)
    return Promise.reject(Object.assign(new Error(message), { status }))
  }
)

export default client
export const get = <T = any>(url: string, params?: Record<string, any>) => client.get<any, T>(url, { params })
export const post = <T = any>(url: string, data?: any) => client.post<any, T>(url, data)
export const put = <T = any>(url: string, data?: any) => client.put<any, T>(url, data)
export const del = <T = any>(url: string) => client.delete<any, T>(url)
export const upload = <T = any>(url: string, data: FormData) => client.post<any, T>(url, data)

function filenameFromDisposition(header: string | undefined) {
  if (!header) return ''
  const star = /filename\*=UTF-8''([^;]+)/i.exec(header)
  if (star) { try { return decodeURIComponent(star[1]) } catch { /* ignore */ } }
  const plain = /filename="?([^";]+)"?/i.exec(header)
  return plain ? plain[1] : ''
}
export async function downloadFile(url: string, params: Record<string, any> | undefined, fallbackName: string) {
  const response: any = await client.get(url, { params, responseType: 'blob' })
  const blob: Blob = response.data
  const headerName = filenameFromDisposition(response.headers?.['content-disposition'])
  const a = document.createElement('a')
  const href = URL.createObjectURL(blob)
  a.href = href; a.download = headerName || fallbackName; document.body.appendChild(a); a.click(); a.remove(); URL.revokeObjectURL(href)
}