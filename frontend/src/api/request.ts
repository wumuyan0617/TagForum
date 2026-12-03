import axios from 'axios'
import type { AxiosInstance, AxiosRequestConfig } from 'axios'
import type { ApiResponse } from './types'
import { toast } from '@/utils/toast'

/** 业务异常：携带 docs/api-design.md 中的 code */
export class ApiError extends Error {
  readonly code: number

  constructor(code: number, message: string) {
    super(message)
    this.name = 'ApiError'
    this.code = code
  }
}

const TOKEN_KEY = 'tagforum.token'
/** 登录态失效时广播，由 main.ts 负责跳转登录页（避免 request 反向依赖 router） */
export const UNAUTHORIZED_EVENT = 'tagforum:unauthorized'

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) ?? ''
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY)
}

export const http: AxiosInstance = axios.create({
  baseURL: '/api',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.set('Authorization', `Bearer ${token}`)
  }
  return config
})

http.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResponse<unknown> | undefined
    if (!body || typeof body !== 'object' || typeof body.code !== 'number') {
      throw new ApiError(50000, '接口响应格式异常')
    }
    if (body.code !== 0) {
      if (body.code === 40101) {
        window.dispatchEvent(new CustomEvent(UNAUTHORIZED_EVENT))
      }
      // 40001 交给表单就地展示；40301 / 40302 / 50000 统一提示
      if (body.code === 40301) toast(body.message || '无权限执行该操作', 'error')
      if (body.code === 40302) toast(body.message || '账号禁言中，暂不能发言', 'error')
      if (body.code === 50000) toast(body.message || '服务异常，请稍后再试', 'error')
      throw new ApiError(body.code, body.message || '请求失败')
    }
    return response
  },
  (error: unknown) => {
    if (error instanceof ApiError) {
      return Promise.reject(error)
    }
    const axiosError = error as { code?: string }
    if (axiosError.code === 'ECONNABORTED') {
      return Promise.reject(new ApiError(50000, '请求超时，请稍后重试'))
    }
    return Promise.reject(new ApiError(50000, '网络异常，请检查后端服务是否已启动'))
  },
)

async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await http.request<ApiResponse<T>>(config)
  return response.data.data
}

export const api = {
  get: <T>(url: string, params?: object) => request<T>({ method: 'GET', url, params }),
  post: <T>(url: string, data?: unknown) => request<T>({ method: 'POST', url, data }),
  put: <T>(url: string, data?: unknown) => request<T>({ method: 'PUT', url, data }),
  delete: <T>(url: string) => request<T>({ method: 'DELETE', url }),
}
