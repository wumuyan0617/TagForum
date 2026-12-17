/**
 * 前端 Mock：用 axios 自定义 adapter 拦截 /api 请求，按 docs/api-design.md 的契约返回。
 * 目的：后端（A/C）未就绪时，B/D 都能独立开发、演示完整流程。
 * 关闭方式：.env.local 里写 VITE_USE_MOCK=false（走 vite proxy 到 localhost:8080）。
 */
import type { AxiosAdapter, AxiosInstance, AxiosResponse, InternalAxiosRequestConfig } from 'axios'
import type {
  AdminCommentRow,
  AdminUser,
  ApiResponse,
  CommentItemData,
  CommentPage,
  CreatePostPayload,
  LikeResult,
  LoginPayload,
  LoginResult,
  PageResult,
  PostDetail,
  PostListItem,
  PostSort,
  RegisterPayload,
  ReplyItem,
  SectionInfo,
  TagBrief,
  UpdateMePayload,
  UserBrief,
  UserInfo,
} from '@/api/types'
import { passwordError, usernameError } from '@/utils/accountRules'
import { loadDb, nowIso, saveDb } from './db'
import type { DbComment, DbPost, DbSection, DbTag, DbUser } from './db'

const db = loadDb()

class MockError extends Error {
  readonly code: number

  constructor(code: number, message: string) {
    super(message)
    this.name = 'MockError'
    this.code = code
  }
}

interface RequestContext {
  method: string
  path: string
  query: URLSearchParams
  body: Record<string, unknown>
  user: DbUser | null
}

type Handler = (ctx: RequestContext, params: string[]) => unknown

interface MockRoute {
  method: string
  pattern: RegExp
  handler: Handler
}

/* ---------- 通用工具 ---------- */

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => {
    window.setTimeout(resolve, ms)
  })
}

function paginate<T>(items: T[], query: URLSearchParams): PageResult<T> {
  const page = Math.max(1, Number(query.get('page') ?? 1) || 1)
  const size = Math.min(100, Math.max(1, Number(query.get('size') ?? 20) || 20))
  const start = (page - 1) * size
  return { list: items.slice(start, start + size), total: items.length, page, size }
}

function findUser(id: number): DbUser | undefined {
  return db.users.find((user) => user.id === id)
}

function isMutedNow(user: DbUser): boolean {
  if (!user.muted) return false
  if (!user.muteUntil) return true
  return new Date(user.muteUntil).getTime() > Date.now()
}

function requireUser(ctx: RequestContext): DbUser {
  if (!ctx.user) throw new MockError(40101, '请先登录')
  return ctx.user
}

function requireActive(ctx: RequestContext): DbUser {
  const user = requireUser(ctx)
  if (isMutedNow(user)) throw new MockError(40302, '账号禁言中，暂不能发言')
  return user
}

function requireAdmin(ctx: RequestContext): DbUser {
  const user = requireUser(ctx)
  if (user.role !== 'ADMIN') throw new MockError(40301, '无权限执行该操作')
  return user
}

function toUserInfo(user: DbUser): UserInfo {
  return {
    id: user.id,
    username: user.username,
    nickname: user.nickname,
    role: user.role,
    muted: isMutedNow(user),
    muteUntil: user.muteUntil,
  }
}

function toUserBrief(userId: number): UserBrief {
  const user = findUser(userId)
  return { id: userId, nickname: user?.nickname ?? '已注销用户' }
}

function postCountOfSection(sectionId: number): number {
  return db.posts.filter((post) => post.sectionId === sectionId).length
}

function toSectionInfo(section: DbSection): SectionInfo {
  return {
    id: section.id,
    name: section.name,
    description: section.description,
    postCount: postCountOfSection(section.id),
    sortOrder: section.sortOrder,
  }
}

function toTagBrief(tag: DbTag): TagBrief {
  return {
    id: tag.id,
    name: tag.name,
    postCount: db.posts.filter((post) => post.tagIds.includes(tag.id)).length,
  }
}

function commentCountOf(postId: number): number {
  return db.comments.filter((comment) => comment.postId === postId).length
}

function toPostListItem(post: DbPost): PostListItem {
  const section = db.sections.find((item) => item.id === post.sectionId)
  return {
    id: post.id,
    title: post.title,
    author: toUserBrief(post.userId),
    sectionId: post.sectionId,
    sectionName: section?.name,
    tags: post.tagIds
      .map((tagId) => db.tags.find((tag) => tag.id === tagId))
      .filter((tag): tag is DbTag => Boolean(tag))
      .map(toTagBrief),
    commentCount: commentCountOf(post.id),
    viewCount: post.viewCount,
    createdAt: post.createdAt,
  }
}

function toPostDetail(post: DbPost): PostDetail {
  return {
    ...toPostListItem(post),
    content: post.content,
    updatedAt: post.updatedAt,
  }
}

function toReplyItem(reply: DbComment): ReplyItem {
  const target = reply.replyToCommentId
    ? db.comments.find((comment) => comment.id === reply.replyToCommentId)
    : undefined
  return {
    id: reply.id,
    content: reply.content,
    author: toUserBrief(reply.userId),
    replyToNickname: target ? findUser(target.userId)?.nickname : undefined,
    createdAt: reply.createdAt,
  }
}

function toCommentItem(floor: DbComment, viewer: DbUser | null): CommentItemData {
  const replies = db.comments
    .filter((comment) => comment.parentId === floor.id)
    .sort((a, b) => a.createdAt.localeCompare(b.createdAt) || a.id - b.id)
    .map(toReplyItem)

  return {
    id: floor.id,
    postId: floor.postId,
    content: floor.content,
    author: toUserBrief(floor.userId),
    likeCount: db.likes.filter((like) => like.commentId === floor.id).length,
    liked: viewer
      ? db.likes.some((like) => like.commentId === floor.id && like.userId === viewer.id)
      : false,
    createdAt: floor.createdAt,
    replies,
  }
}

function sortPosts(posts: DbPost[], sort: PostSort): DbPost[] {
  const list = posts.slice()
  if (sort === 'hot') {
    return list.sort((a, b) => {
      const scoreA = commentCountOf(a.id) * 3 + a.viewCount
      const scoreB = commentCountOf(b.id) * 3 + b.viewCount
      if (scoreA !== scoreB) return scoreB - scoreA
      return b.createdAt.localeCompare(a.createdAt)
    })
  }
  return list.sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id)
}

function readContent(body: Record<string, unknown>, maxLength: number, label: string): string {
  const content = String(body.content ?? '').trim()
  if (!content) throw new MockError(40001, `${label}不能为空`)
  if (content.length > maxLength) throw new MockError(40001, `${label}最多 ${maxLength} 字`)
  return content
}

function removeCommentCompletely(commentId: number): void {
  const comment = db.comments.find((item) => item.id === commentId)
  if (!comment) return
  const ids =
    comment.parentId === null
      ? new Set(
          db.comments
            .filter((item) => item.id === comment.id || item.parentId === comment.id)
            .map((item) => item.id),
        )
      : new Set([comment.id])
  db.likes = db.likes.filter((like) => !ids.has(like.commentId))
  db.comments = db.comments.filter((item) => !ids.has(item.id))
}

function removePostCompletely(postId: number): void {
  const commentIds = new Set(
    db.comments.filter((comment) => comment.postId === postId).map((comment) => comment.id),
  )
  db.likes = db.likes.filter((like) => !commentIds.has(like.commentId))
  db.comments = db.comments.filter((comment) => comment.postId !== postId)
  db.posts = db.posts.filter((post) => post.id !== postId)
}

/* ---------- 路由表 ---------- */

const routes: MockRoute[] = [
  /* ===== 模块① 账号与权限 ===== */
  {
    method: 'POST',
    pattern: /^\/auth\/register$/,
    handler: (ctx) => {
      const body = ctx.body as Partial<RegisterPayload>
      const username = String(body.username ?? '')
      const password = String(body.password ?? '')
      const nickname = String(body.nickname ?? '').trim()
      const error = usernameError(username) || passwordError(password)
      if (error) throw new MockError(40001, error)
      if (!nickname) throw new MockError(40001, '昵称不能为空')
      if (nickname.length > 32) {
        throw new MockError(40001, '昵称最多 32 个字符')
      }
      if (db.users.some((user) => user.username.toLowerCase() === username.toLowerCase())) {
        throw new MockError(40001, '用户名已被注册')
      }

      const user: DbUser = {
        id: (db.seq.user += 1),
        username,
        password,
        nickname,
        role: 'USER',
        muted: false,
        muteUntil: null,
        createdAt: nowIso(),
      }
      db.users.push(user)
      return toUserInfo(user)
    },
  },
  {
    method: 'POST',
    pattern: /^\/auth\/login$/,
    handler: (ctx) => {
      const body = ctx.body as Partial<LoginPayload>
      const username = String(body.username ?? '').trim()
      const password = String(body.password ?? '')
      const user = db.users.find(
        (item) => item.username.toLowerCase() === username.toLowerCase(),
      )
      if (!user || user.password !== password) {
        throw new MockError(40001, '用户名或密码错误')
      }
      return { token: `mock-token-${user.id}`, user: toUserInfo(user) } satisfies LoginResult
    },
  },
  {
    method: 'POST',
    pattern: /^\/auth\/logout$/,
    handler: (ctx) => {
      requireUser(ctx)
      return null
    },
  },
  {
    method: 'GET',
    pattern: /^\/users\/me$/,
    handler: (ctx) => toUserInfo(requireUser(ctx)),
  },
  {
    method: 'PUT',
    pattern: /^\/users\/me$/,
    handler: (ctx) => {
      const user = requireUser(ctx)
      const body = ctx.body as UpdateMePayload

      const nickname = body.nickname?.trim()
      if (nickname === undefined && body.newPassword == null) {
        throw new MockError(40001, '没有需要修改的内容')
      }
      if (nickname !== undefined) {
        if (!nickname) throw new MockError(40001, '昵称不能为空')
        if (nickname.length > 32) throw new MockError(40001, '昵称最多 32 个字符')
      }
      if (body.newPassword != null) {
        const error = passwordError(body.newPassword)
        if (error) throw new MockError(40001, error)
        if (body.oldPassword !== user.password) throw new MockError(40001, '原密码不正确')
        user.password = body.newPassword
      }
      if (nickname !== undefined) user.nickname = nickname
      return toUserInfo(user)
    },
  },

  /* ===== 模块② 分区与帖子（读取部分，页面归 D） ===== */
  {
    method: 'GET',
    pattern: /^\/sections$/,
    handler: () =>
      db.sections
        .slice()
        .sort((a, b) => a.sortOrder - b.sortOrder)
        .map(toSectionInfo),
  },
  {
    method: 'GET',
    pattern: /^\/sections\/(\d+)\/posts$/,
    handler: (ctx, params) => {
      const sectionId = Number(params[0])
      if (!db.sections.some((section) => section.id === sectionId)) {
        throw new MockError(40401, '分区不存在')
      }
      const sort: PostSort = ctx.query.get('sort') === 'hot' ? 'hot' : 'new'
      const posts = sortPosts(
        db.posts.filter((post) => post.sectionId === sectionId),
        sort,
      )
      return paginate(posts.map(toPostListItem), ctx.query)
    },
  },
  {
    method: 'GET',
    pattern: /^\/posts\/(\d+)$/,
    handler: (_ctx, params) => {
      const post = db.posts.find((item) => item.id === Number(params[0]))
      if (!post) throw new MockError(40401, '帖子不存在或已删除')
      post.viewCount += 1
      return toPostDetail(post)
    },
  },
  {
    method: 'POST',
    pattern: /^\/posts$/,
    handler: (ctx) => {
      const user = requireActive(ctx)
      const body = ctx.body as Partial<CreatePostPayload>
      const sectionId = Number(body.sectionId ?? 0)
      const title = String(body.title ?? '').trim()
      const content = String(body.content ?? '').trim()

      if (!db.sections.some((section) => section.id === sectionId)) {
        throw new MockError(40001, '请选择分区')
      }
      if (!title) throw new MockError(40001, '标题不能为空')
      if (title.length > 100) throw new MockError(40001, '标题最多 100 字')
      if (!content) throw new MockError(40001, '正文不能为空')

      const tagIds = Array.isArray(body.tagIds) ? body.tagIds.map(Number).filter(Boolean) : []
      const newTags = Array.isArray(body.newTags)
        ? body.newTags.map((name) => String(name).trim()).filter(Boolean)
        : []
      if (tagIds.length + newTags.length < 1 || tagIds.length + newTags.length > 3) {
        throw new MockError(40001, '请选择 1-3 个标签')
      }

      const resolvedTagIds = tagIds.filter((tagId) => db.tags.some((tag) => tag.id === tagId))
      newTags.forEach((name) => {
        if (name.length > 20) throw new MockError(40001, '标签名最多 20 个字符')
        let tag = db.tags.find((item) => item.name === name)
        if (!tag) {
          tag = { id: (db.seq.tag += 1), name, createdAt: nowIso() }
          db.tags.push(tag)
        }
        if (!resolvedTagIds.includes(tag.id)) resolvedTagIds.push(tag.id)
      })

      const post: DbPost = {
        id: (db.seq.post += 1),
        sectionId,
        userId: user.id,
        title,
        content,
        viewCount: 0,
        createdAt: nowIso(),
        updatedAt: nowIso(),
        tagIds: resolvedTagIds,
      }
      db.posts.push(post)
      return toPostDetail(post)
    },
  },
  {
    method: 'PUT',
    pattern: /^\/posts\/(\d+)$/,
    handler: (ctx, params) => {
      const user = requireUser(ctx)
      const post = db.posts.find((item) => item.id === Number(params[0]))
      if (!post) throw new MockError(40401, '帖子不存在或已删除')
      if (post.userId !== user.id && user.role !== 'ADMIN') {
        throw new MockError(40301, '只能编辑自己的帖子')
      }

      const body = ctx.body as Partial<CreatePostPayload>
      if (typeof body.title === 'string') {
        const title = body.title.trim()
        if (!title) throw new MockError(40001, '标题不能为空')
        if (title.length > 100) throw new MockError(40001, '标题最多 100 字')
        post.title = title
      }
      if (typeof body.content === 'string') {
        if (!body.content.trim()) throw new MockError(40001, '正文不能为空')
        post.content = body.content.trim()
      }
      if (Array.isArray(body.tagIds)) {
        post.tagIds = body.tagIds.map(Number).filter((tagId) =>
          db.tags.some((tag) => tag.id === tagId),
        )
      }
      post.updatedAt = nowIso()
      return toPostDetail(post)
    },
  },
  {
    method: 'DELETE',
    pattern: /^\/posts\/(\d+)$/,
    handler: (ctx, params) => {
      const user = requireUser(ctx)
      const post = db.posts.find((item) => item.id === Number(params[0]))
      if (!post) throw new MockError(40401, '帖子不存在或已删除')
      if (post.userId !== user.id) throw new MockError(40301, '只能删除自己的帖子')
      removePostCompletely(post.id)
      return null
    },
  },

  /* ===== 模块③ 标签与检索（读取部分，页面归 D） ===== */
  {
    method: 'GET',
    pattern: /^\/tags\/hot$/,
    handler: () =>
      db.tags
        .map(toTagBrief)
        .filter((tag) => (tag.postCount ?? 0) > 0)
        .sort((a, b) => (b.postCount ?? 0) - (a.postCount ?? 0))
        .slice(0, 10),
  },
  {
    // 契约缺口3：GET /api/tags?keyword= 标签候选搜索
    method: 'GET',
    pattern: /^\/tags$/,
    handler: (ctx) => {
      const keyword = String(ctx.query.get('keyword') ?? '').trim().toLowerCase()
      const tags = db.tags.map(toTagBrief).filter((tag) => (tag.postCount ?? 0) > 0)
      const matched = keyword
        ? tags.filter((tag) => tag.name.toLowerCase().includes(keyword))
        : tags
      return matched.sort((a, b) => (b.postCount ?? 0) - (a.postCount ?? 0)).slice(0, 10)
    },
  },
  {
    method: 'GET',
    pattern: /^\/tags\/(\d+)\/posts$/,
    handler: (ctx, params) => {
      const tagId = Number(params[0])
      if (!db.tags.some((tag) => tag.id === tagId)) throw new MockError(40401, '标签不存在')
      const sort: PostSort = ctx.query.get('sort') === 'hot' ? 'hot' : 'new'
      const posts = sortPosts(
        db.posts.filter((post) => post.tagIds.includes(tagId)),
        sort,
      )
      return paginate(posts.map(toPostListItem), ctx.query)
    },
  },
  {
    method: 'GET',
    pattern: /^\/search$/,
    handler: (ctx) => {
      const keyword = String(ctx.query.get('keyword') ?? '').trim().toLowerCase()
      const tagId = Number(ctx.query.get('tagId') ?? 0)
      const sectionId = Number(ctx.query.get('sectionId') ?? 0)
      const sort: PostSort = ctx.query.get('sort') === 'hot' ? 'hot' : 'new'

      let posts = db.posts.slice()
      if (keyword) {
        posts = posts.filter(
          (post) =>
            post.title.toLowerCase().includes(keyword) ||
            post.content.toLowerCase().includes(keyword),
        )
      }
      if (tagId) posts = posts.filter((post) => post.tagIds.includes(tagId))
      if (sectionId) posts = posts.filter((post) => post.sectionId === sectionId)

      return paginate(sortPosts(posts, sort).map(toPostListItem), ctx.query)
    },
  },

  /* ===== 模块④ 评论、楼中楼与点赞 ===== */
  {
    method: 'GET',
    pattern: /^\/posts\/(\d+)\/comments$/,
    handler: (ctx, params) => {
      const postId = Number(params[0])
      if (!db.posts.some((post) => post.id === postId)) throw new MockError(40401, '帖子不存在')
      const floors = db.comments
        .filter((comment) => comment.postId === postId && comment.parentId === null)
        .sort((a, b) => a.createdAt.localeCompare(b.createdAt) || a.id - b.id)
      const paged = paginate(floors, ctx.query)
      const list = paged.list.map((floor) => toCommentItem(floor, ctx.user))
      return { ...paged, list, total: commentCountOf(postId), rootTotal: paged.total } satisfies CommentPage
    },
  },
  {
    method: 'POST',
    pattern: /^\/posts\/(\d+)\/comments$/,
    handler: (ctx, params) => {
      const user = requireActive(ctx)
      const postId = Number(params[0])
      if (!db.posts.some((post) => post.id === postId)) throw new MockError(40401, '帖子不存在')
      const content = readContent(ctx.body, 1000, '评论内容')
      const comment: DbComment = {
        id: (db.seq.comment += 1),
        postId,
        userId: user.id,
        parentId: null,
        replyToCommentId: null,
        content,
        createdAt: nowIso(),
      }
      db.comments.push(comment)
      return toCommentItem(comment, user)
    },
  },
  {
    method: 'POST',
    pattern: /^\/comments\/(\d+)\/replies$/,
    handler: (ctx, params) => {
      const user = requireActive(ctx)
      const target = db.comments.find((comment) => comment.id === Number(params[0]))
      if (!target) throw new MockError(40401, '被回复的评论不存在')
      const content = readContent(ctx.body, 1000, '回复内容')

      const floorId = target.parentId ?? target.id
      const replyToId = Number(ctx.body.replyToCommentId ?? target.id)
      if (!db.comments.some((item) => item.id === replyToId && (item.parentId ?? item.id) === floorId)) {
        throw new MockError(40001, '回复目标不属于该楼层')
      }

      const reply: DbComment = {
        id: (db.seq.comment += 1),
        postId: target.postId,
        userId: user.id,
        parentId: floorId,
        replyToCommentId: replyToId,
        content,
        createdAt: nowIso(),
      }
      db.comments.push(reply)
      return toReplyItem(reply)
    },
  },
  {
    method: 'DELETE',
    pattern: /^\/comments\/(\d+)$/,
    handler: (ctx, params) => {
      const user = requireUser(ctx)
      const comment = db.comments.find((item) => item.id === Number(params[0]))
      if (!comment) throw new MockError(40401, '评论不存在或已删除')
      if (comment.userId !== user.id && user.role !== 'ADMIN') {
        throw new MockError(40301, '只能删除自己的评论')
      }
      removeCommentCompletely(comment.id)
      return null
    },
  },
  {
    method: 'POST',
    pattern: /^\/comments\/(\d+)\/like$/,
    handler: (ctx, params) => {
      const user = requireUser(ctx)
      const commentId = Number(params[0])
      const floor = db.comments.find((comment) => comment.id === commentId)
      if (!floor) throw new MockError(40401, '评论不存在')
      if (floor.parentId !== null) throw new MockError(40001, '楼中楼不支持点赞，请点赞所属楼层')
      const index = db.likes.findIndex(
        (like) => like.commentId === commentId && like.userId === user.id,
      )
      if (index >= 0) {
        db.likes.splice(index, 1)
      } else {
        db.likes.push({ commentId, userId: user.id, createdAt: nowIso() })
      }
      return {
        liked: index < 0,
        likeCount: db.likes.filter((like) => like.commentId === commentId).length,
      } satisfies LikeResult
    },
  },

  /* ===== 模块⑤ 管理入口 ===== */
  {
    method: 'POST',
    pattern: /^\/admin\/sections$/,
    handler: (ctx) => {
      requireAdmin(ctx)
      const name = String(ctx.body.name ?? '').trim()
      if (!name) throw new MockError(40001, '分区名称不能为空')
      if (name.length > 32) throw new MockError(40001, '分区名称最多 32 个字符')
      if (db.sections.some((section) => section.name === name)) {
        throw new MockError(40001, '同名分区已存在')
      }
      const section: DbSection = {
        id: (db.seq.section += 1),
        name,
        description: String(ctx.body.description ?? '').trim().slice(0, 200),
        sortOrder: Number(
          ctx.body.sortOrder ??
            db.sections.reduce((max, item) => Math.max(max, item.sortOrder), 0) + 1,
        ),
        createdAt: nowIso(),
      }
      db.sections.push(section)
      return toSectionInfo(section)
    },
  },
  {
    method: 'PUT',
    pattern: /^\/admin\/sections\/(\d+)$/,
    handler: (ctx, params) => {
      requireAdmin(ctx)
      const section = db.sections.find((item) => item.id === Number(params[0]))
      if (!section) throw new MockError(40401, '分区不存在')

      if (typeof ctx.body.name === 'string') {
        const name = ctx.body.name.trim()
        if (!name) throw new MockError(40001, '分区名称不能为空')
        if (name.length > 32) throw new MockError(40001, '分区名称最多 32 个字符')
        if (db.sections.some((item) => item.name === name && item.id !== section.id)) {
          throw new MockError(40001, '同名分区已存在')
        }
        section.name = name
      }
      if (typeof ctx.body.description === 'string') {
        section.description = ctx.body.description.trim().slice(0, 200)
      }
      if (ctx.body.sortOrder !== undefined) section.sortOrder = Number(ctx.body.sortOrder)
      return toSectionInfo(section)
    },
  },
  {
    method: 'DELETE',
    pattern: /^\/admin\/sections\/(\d+)$/,
    handler: (ctx, params) => {
      requireAdmin(ctx)
      const section = db.sections.find((item) => item.id === Number(params[0]))
      if (!section) throw new MockError(40401, '分区不存在')
      // 契约未定义删分区时帖子如何处理，这里按“连同帖子一起删”实现，需 A 确认
      db.posts
        .filter((post) => post.sectionId === section.id)
        .forEach((post) => removePostCompletely(post.id))
      db.sections = db.sections.filter((item) => item.id !== section.id)
      return null
    },
  },
  {
    method: 'DELETE',
    pattern: /^\/admin\/posts\/(\d+)$/,
    handler: (ctx, params) => {
      requireAdmin(ctx)
      const post = db.posts.find((item) => item.id === Number(params[0]))
      if (!post) throw new MockError(40401, '帖子不存在')
      removePostCompletely(post.id)
      return null
    },
  },
  {
    method: 'DELETE',
    pattern: /^\/admin\/comments\/(\d+)$/,
    handler: (ctx, params) => {
      requireAdmin(ctx)
      const comment = db.comments.find((item) => item.id === Number(params[0]))
      if (!comment) throw new MockError(40401, '评论不存在')
      removeCommentCompletely(comment.id)
      return null
    },
  },
  {
    method: 'GET',
    pattern: /^\/admin\/users$/,
    handler: (ctx) => {
      requireAdmin(ctx)
      const keyword = String(ctx.query.get('keyword') ?? '').trim().toLowerCase()
      let users = db.users.slice()
      if (keyword) {
        users = users.filter(
          (user) =>
            user.username.toLowerCase().includes(keyword) ||
            user.nickname.toLowerCase().includes(keyword),
        )
      }
      users.sort((a, b) => a.id - b.id)
      const paged = paginate(users, ctx.query)
      const list: AdminUser[] = paged.list.map((user) => ({
        ...toUserInfo(user),
        createdAt: user.createdAt,
      }))
      return { list, total: paged.total, page: paged.page, size: paged.size }
    },
  },
  {
    method: 'POST',
    pattern: /^\/admin\/users\/(\d+)\/mute$/,
    handler: (ctx, params) => {
      const admin = requireAdmin(ctx)
      const target = db.users.find((user) => user.id === Number(params[0]))
      if (!target) throw new MockError(40401, '用户不存在')
      if (target.id === admin.id) throw new MockError(40001, '不能对自己禁言')
      if (target.role === 'ADMIN') {
        throw new MockError(40301, '不能禁言其他管理员')
      }
      const body = ctx.body as { muted?: unknown; hours?: unknown }
      if (body.muted) {
        target.muted = true
        const hours = Number(body.hours ?? 0)
        target.muteUntil = hours > 0 ? new Date(Date.now() + hours * 3_600_000).toISOString() : null
      } else {
        target.muted = false
        target.muteUntil = null
      }
      return {
        id: target.id,
        nickname: target.nickname,
        muted: target.muted,
        muteUntil: target.muteUntil,
      }
    },
  },
  {
    method: 'GET',
    pattern: /^\/admin\/comments$/,
    handler: (ctx) => {
      requireAdmin(ctx)
      const keyword = String(ctx.query.get('keyword') ?? '').trim().toLowerCase()
      let rows = db.comments.map((comment) => ({
        comment,
        post: db.posts.find((post) => post.id === comment.postId),
      }))
      if (keyword) {
        rows = rows.filter(
          (row) =>
            row.comment.content.toLowerCase().includes(keyword) ||
            (row.post?.title.toLowerCase().includes(keyword) ?? false),
        )
      }
      rows.sort((a, b) => b.comment.createdAt.localeCompare(a.comment.createdAt))
      const paged = paginate(rows, ctx.query)
      const list: AdminCommentRow[] = paged.list.map((row) => ({
        id: row.comment.id,
        postId: row.comment.postId,
        postTitle: row.post?.title ?? '（帖子已删除）',
        content: row.comment.content,
        author: toUserBrief(row.comment.userId),
        createdAt: row.comment.createdAt,
      }))
      return { list, total: paged.total, page: paged.page, size: paged.size }
    },
  },
]

/* ---------- 请求分发 ---------- */

function buildContext(config: InternalAxiosRequestConfig): RequestContext {
  const rawUrl = `${config.baseURL ?? ''}${config.url ?? ''}`
  const url = new URL(rawUrl, window.location.origin)
  let path = url.pathname
  if (path.startsWith('/api')) path = path.slice(4)

  const query = url.searchParams
  if (config.params && typeof config.params === 'object') {
    Object.entries(config.params as Record<string, unknown>).forEach(([key, value]) => {
      if (value === undefined || value === null || value === '') return
      query.set(key, String(value))
    })
  }

  let body: Record<string, unknown> = {}
  if (typeof config.data === 'string' && config.data) {
    try {
      body = JSON.parse(config.data) as Record<string, unknown>
    } catch {
      body = {}
    }
  } else if (config.data && typeof config.data === 'object') {
    body = config.data as Record<string, unknown>
  }

  const headers = config.headers as unknown as Record<string, unknown> | undefined
  const authHeader = String(headers?.Authorization ?? headers?.authorization ?? '')
  const matched = /^Bearer mock-token-(\d+)$/.exec(authHeader)
  const user = matched ? findUser(Number(matched[1])) ?? null : null

  return {
    method: (config.method ?? 'get').toUpperCase(),
    path,
    query,
    body,
    user,
  }
}

function dispatch(ctx: RequestContext): ApiResponse<unknown> {
  const route = routes.find((item) => item.method === ctx.method && item.pattern.test(ctx.path))
  if (!route) {
    console.warn(`[mock] 未实现的接口：${ctx.method} ${ctx.path}`)
    return { code: 40401, message: `Mock 未实现接口：${ctx.method} ${ctx.path}`, data: null }
  }
  const matched = ctx.path.match(route.pattern)
  const params = matched ? matched.slice(1) : []
  try {
    const data = route.handler(ctx, params)
    saveDb(db)
    return { code: 0, message: 'ok', data: data ?? null }
  } catch (error) {
    if (error instanceof MockError) {
      return { code: error.code, message: error.message, data: null }
    }
    console.error('[mock] 处理异常', error)
    return { code: 50000, message: 'Mock 处理异常', data: null }
  }
}

export function installMock(instance: AxiosInstance): void {
  const adapter: AxiosAdapter = async (config) => {
    await delay(120 + Math.floor(Math.random() * 180))
    const response = dispatch(buildContext(config))
    return {
      data: response,
      status: 200,
      statusText: 'OK',
      headers: {},
      config,
    } as AxiosResponse
  }
  instance.defaults.adapter = adapter
  console.info('[mock] 已启用前端 Mock 数据（VITE_USE_MOCK=false 可关闭）')
}
