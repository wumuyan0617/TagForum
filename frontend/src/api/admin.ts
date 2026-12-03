import { api } from './request'
import type {
  AdminCommentRow,
  AdminUser,
  MutePayload,
  MuteResult,
  PageQuery,
  PageResult,
  SectionInfo,
  SectionPayload,
} from './types'

/** 模块⑤ 管理入口 —— 成员 B 负责页面，接口由成员 A 实现 */
export const createSection = (payload: SectionPayload) =>
  api.post<SectionInfo>('/admin/sections', payload)

export const updateSection = (id: number, payload: SectionPayload) =>
  api.put<SectionInfo>(`/admin/sections/${id}`, payload)

export const deleteSection = (id: number) => api.delete<void>(`/admin/sections/${id}`)

export const deletePostAsAdmin = (id: number) => api.delete<void>(`/admin/posts/${id}`)

export const deleteCommentAsAdmin = (id: number) => api.delete<void>(`/admin/comments/${id}`)

export const listAdminUsers = (params: PageQuery & { keyword?: string } = {}) =>
  api.get<PageResult<AdminUser>>('/admin/users', params)

export const muteUser = (id: number, payload: MutePayload) =>
  api.post<MuteResult>(`/admin/users/${id}/mute`, payload)

/**
 * ⚠️ 契约缺口：docs/api-design.md 只定义了“删除违规评论”，没有“违规评论列表”。
 * 管理后台的评论审核需要该列表，请 A 补充 `GET /api/admin/comments?keyword=&page=&size=`，
 * 字段见 AdminCommentRow；接口就绪前此页为临时实现。
 */
export const listAdminComments = (params: PageQuery & { keyword?: string } = {}) =>
  api.get<PageResult<AdminCommentRow>>('/admin/comments', params)
