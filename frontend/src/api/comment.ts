import { api } from './request'
import type {
  CommentItemData,
  CreateCommentPayload,
  LikeResult,
  PageQuery,
  PageResult,
  ReplyItem,
  ReplyPayload,
} from './types'

/** 模块④ 评论、楼中楼与点赞 —— 成员 B 负责 */
export const getComments = (postId: number, params: PageQuery = {}) =>
  api.get<PageResult<CommentItemData>>(`/posts/${postId}/comments`, params)

export const createComment = (postId: number, payload: CreateCommentPayload) =>
  api.post<CommentItemData>(`/posts/${postId}/comments`, payload)

export const replyToComment = (commentId: number, payload: ReplyPayload) =>
  api.post<ReplyItem>(`/comments/${commentId}/replies`, payload)

export const deleteComment = (commentId: number) => api.delete<void>(`/comments/${commentId}`)

/** 点赞 / 取消点赞（toggle），返回最新状态 */
export const toggleCommentLike = (commentId: number) =>
  api.post<LikeResult>(`/comments/${commentId}/like`)
