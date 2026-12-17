/**
 * 接口数据类型 —— 严格对齐 docs/api-design.md 的字段字典与示例。
 * 约定：改字段先改文档，再改这里；前端不要各写各的类型。
 */

export type Role = 'USER' | 'ADMIN'

/** 统一响应结构：{ code, message, data } */
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
}

export interface PageQuery {
  page?: number
  size?: number
}

export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  size: number
}

/* ---------- 用户 ---------- */

export interface UserBrief {
  id: number
  nickname: string
}

export interface UserInfo {
  id: number
  username: string
  nickname: string
  role: Role
  muted: boolean
  muteUntil: string | null
}

export interface LoginPayload {
  username: string
  password: string
}

export interface RegisterPayload {
  username: string
  nickname: string
  password: string
}

export interface LoginResult {
  token: string
  user: UserInfo
}

export interface UpdateMePayload {
  nickname?: string
  oldPassword?: string
  newPassword?: string
}

/* ---------- 分区 / 标签 ---------- */

export interface SectionInfo {
  id: number
  name: string
  description: string
  postCount: number
  sortOrder: number
}

export interface SectionPayload {
  name: string
  description?: string
  sortOrder?: number
}

export interface TagBrief {
  id: number
  name: string
  postCount?: number
}

/** 标签选择器的本地草稿：有 id 的是已有标签，无 id 的是待新建标签 */
export interface TagDraft {
  id?: number
  name: string
}

/* ---------- 帖子 ---------- */

export interface PostListItem {
  id: number
  title: string
  author: UserBrief
  sectionId: number
  /** 契约缺口：api-design 示例只给了 sectionId，跨分区的检索页/标签页需要分区名 */
  sectionName?: string
  tags: TagBrief[]
  commentCount: number
  viewCount: number
  createdAt: string
}

export interface PostDetail extends PostListItem {
  content: string
  updatedAt: string
}

export interface CreatePostPayload {
  sectionId: number
  title: string
  content: string
  tagIds?: number[]
  newTags?: string[]
}

export type PostSort = 'new' | 'hot'

export interface PostQuery extends PageQuery {
  sort?: PostSort
}

export interface SearchQuery extends PageQuery {
  keyword?: string
  tagId?: number
  sectionId?: number
  sort?: PostSort
}

/* ---------- 评论 / 点赞 ---------- */

export interface ReplyItem {
  id: number
  content: string
  author: UserBrief
  replyToNickname?: string
  createdAt: string
}

/** total 包含所有回复，rootTotal 只统计一级楼层。 */
export interface CommentPage extends PageResult<CommentItemData> {
  rootTotal: number
}

export interface CommentItemData {
  id: number
  postId: number
  content: string
  author: UserBrief
  likeCount: number
  liked: boolean
  createdAt: string
  replies: ReplyItem[]
}

export interface CreateCommentPayload {
  content: string
}

export interface ReplyPayload {
  content: string
  /** 楼中楼二次回复的目标；契约未写明，需 A 在 api-design 中补该参数 */
  replyToCommentId?: number
}

export interface LikeResult {
  liked: boolean
  likeCount: number
}

/* ---------- 管理端 ---------- */

export interface AdminUser extends UserInfo {
  createdAt?: string
}

/** ⚠️ 契约缺口：api-design 未定义“违规评论列表”接口，见 api/admin.ts */
export interface AdminCommentRow {
  id: number
  postId: number
  postTitle: string
  content: string
  author: UserBrief
  createdAt: string
}

export interface MutePayload {
  muted: boolean
  /** 省略 = 永久禁言 */
  hours?: number
}

export interface MuteResult {
  id: number
  nickname: string
  muted: boolean
  muteUntil: string | null
}
