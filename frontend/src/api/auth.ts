import { api } from './request'
import type { LoginPayload, LoginResult, RegisterPayload, UpdateMePayload, UserInfo } from './types'

/** 模块① 账号与权限 —— 成员 B 负责与页面联调 */
export const login = (payload: LoginPayload) => api.post<LoginResult>('/auth/login', payload)

export const register = (payload: RegisterPayload) => api.post<UserInfo>('/auth/register', payload)

export const logout = () => api.post<void>('/auth/logout')

export const getMe = () => api.get<UserInfo>('/users/me')

export const updateMe = (payload: UpdateMePayload) => api.put<UserInfo>('/users/me', payload)
