/**
 * 帖子的最小读取能力（模块②，页面归 D）：
 * B 的评论集成页与管理后台需要读帖子，这里只放通用读接口，D 按需扩展。
 */
import { api } from './request'
import type { CreatePostPayload, PostDetail } from './types'

export const getPost = (id: number) => api.get<PostDetail>(`/posts/${id}`)

export const createPost = (payload: CreatePostPayload) => api.post<PostDetail>('/posts', payload)

export const updatePost = (id: number, payload: Partial<CreatePostPayload>) =>
  api.put<PostDetail>(`/posts/${id}`, payload)

export const deleteOwnPost = (id: number) => api.delete<void>(`/posts/${id}`)
