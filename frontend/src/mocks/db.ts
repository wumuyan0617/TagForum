/**
 * 前端 Mock 的“数据库”：内存对象 + localStorage 持久化。
 * 仅用于后端未就绪时并行开发/演示，字段与 docs/database-design.md 对齐。
 * 真接口接入后（VITE_USE_MOCK=false）本目录不参与请求。
 */

export type DbRole = 'USER' | 'ADMIN'

export interface DbUser {
  id: number
  username: string
  /** Mock 明文口令，仅为演示；真实后端必须存 BCrypt 哈希 */
  password: string
  nickname: string
  role: DbRole
  muted: boolean
  muteUntil: string | null
  createdAt: string
}

export interface DbSection {
  id: number
  name: string
  description: string
  sortOrder: number
  createdAt: string
}

export interface DbTag {
  id: number
  name: string
  createdAt: string
}

export interface DbPost {
  id: number
  sectionId: number
  userId: number
  title: string
  content: string
  viewCount: number
  createdAt: string
  updatedAt: string
  tagIds: number[]
}

export interface DbComment {
  id: number
  postId: number
  userId: number
  parentId: number | null
  replyToCommentId: number | null
  content: string
  createdAt: string
}

export interface DbLike {
  commentId: number
  userId: number
  createdAt: string
}

export interface MockDb {
  version: number
  seq: { user: number; section: number; tag: number; post: number; comment: number }
  users: DbUser[]
  sections: DbSection[]
  tags: DbTag[]
  posts: DbPost[]
  comments: DbComment[]
  likes: DbLike[]
}

const STORAGE_KEY = 'tagforum.mock.db.v2'
const DB_VERSION = 2

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

/** 生成 “YYYY-MM-DDTHH:mm:ss” 形式的本地时间字符串（与接口示例一致） */
export function localIso(daysAgo = 0, hour = 10, minute = 0): string {
  const date = new Date()
  date.setDate(date.getDate() - daysAgo)
  date.setHours(hour, minute, 0, 0)
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

export function nowIso(): string {
  return localIso(0, new Date().getHours(), new Date().getMinutes())
}

function seed(): MockDb {
  const users: DbUser[] = [
    { id: 1, username: 'admin', password: 'admin123', nickname: '管理员', role: 'ADMIN', muted: false, muteUntil: null, createdAt: localIso(90) },
    { id: 2, username: 'alice', password: 'alice123', nickname: '小 A', role: 'USER', muted: false, muteUntil: null, createdAt: localIso(80) },
    { id: 3, username: 'bob', password: 'bob12345', nickname: '小 B', role: 'USER', muted: false, muteUntil: null, createdAt: localIso(60) },
    { id: 4, username: 'carol', password: 'carol123', nickname: '小 C', role: 'USER', muted: true, muteUntil: null, createdAt: localIso(40) },
    { id: 5, username: 'dave', password: 'dave1234', nickname: '小 D', role: 'USER', muted: false, muteUntil: null, createdAt: localIso(20) },
  ]

  const sections: DbSection[] = [
    { id: 1, name: '技术', description: '编程、软硬件与技术话题', sortOrder: 1, createdAt: localIso(90) },
    { id: 2, name: '游戏', description: '游戏讨论与攻略', sortOrder: 2, createdAt: localIso(90) },
    { id: 3, name: '生活', description: '日常与兴趣分享', sortOrder: 3, createdAt: localIso(90) },
  ]

  const tags: DbTag[] = [
    { id: 1, name: '前端', createdAt: localIso(90) },
    { id: 2, name: '后端', createdAt: localIso(90) },
    { id: 3, name: '新手求助', createdAt: localIso(90) },
    { id: 4, name: '经验分享', createdAt: localIso(90) },
    { id: 5, name: '资源推荐', createdAt: localIso(90) },
    { id: 6, name: '游戏攻略', createdAt: localIso(90) },
    { id: 7, name: '日常', createdAt: localIso(90) },
  ]

  const posts: DbPost[] = [
    {
      id: 1,
      sectionId: 1,
      userId: 2,
      title: 'Vite 6 升级踩坑记录',
      content: [
        '昨天把课程项目从 Vite 5 升到 Vite 6，记录几个坑：',
        '1. 插件的 peerDependencies 要跟着升，不然 dev server 起不来；',
        '2. 代理配置没变，但 base 路径的处理更严格了；',
        '3. 构建产物里 CSS 顺序变了，之前靠顺序覆盖的样式要检查一遍。',
        '整体升级成本不高，建议一次性升到位。',
      ].join('\n'),
      viewCount: 342,
      createdAt: localIso(8, 9, 15),
      updatedAt: localIso(8, 9, 15),
      tagIds: [1, 4],
    },
    {
      id: 2,
      sectionId: 1,
      userId: 3,
      title: 'Spring Boot 3 分页查询慢？先检查这几个索引',
      content: [
        '最近联调发现帖子列表接口要 1.2s，排查后主要是两处：',
        '• 分区列表按 created_at 排序，缺 (section_id, created_at) 联合索引；',
        '• 热门排序临时算 comment_count，每页都全表聚合。',
        '加索引 + 冗余评论数之后降到 80ms 左右，万级数据完全够用。',
      ].join('\n'),
      viewCount: 218,
      createdAt: localIso(6, 14, 2),
      updatedAt: localIso(6, 14, 2),
      tagIds: [2, 4],
    },
    {
      id: 3,
      sectionId: 2,
      userId: 2,
      title: '新手开局：三个职业怎么选？',
      content: [
        '刚入坑两天，看攻略说战士容错高、法师后期强、游侠吃操作。',
        '想问问大家第一个档都选的什么，后期会不会很难转职？',
      ].join('\n'),
      viewCount: 156,
      createdAt: localIso(4, 20, 30),
      updatedAt: localIso(4, 20, 30),
      tagIds: [3, 6],
    },
    {
      id: 4,
      sectionId: 3,
      userId: 3,
      title: '周末骑行路线：滨江绿道 60 公里',
      content: [
        '周六早上七点出发，从东段入口一路骑到老码头，全程 60 公里左右。',
        '路况好、补给点多，中途有两段在修路，注意减速。',
        '推荐给想拉练又不想太累的朋友，骑完刚好去吃个午饭。',
      ].join('\n'),
      viewCount: 98,
      createdAt: localIso(3, 8, 40),
      updatedAt: localIso(3, 8, 40),
      tagIds: [7, 5],
    },
    {
      id: 5,
      sectionId: 1,
      userId: 5,
      title: 'MyBatis-Plus 逻辑删除和唯一索引冲突怎么解？',
      content: [
        '表里加了 deleted 逻辑删除字段，但 username 的唯一索引在删除后仍然占位。',
        '现在删除用户之后再注册同名账号会报唯一键冲突。',
        '大家一般怎么处理？改联合唯一索引还是物理删除？',
      ].join('\n'),
      viewCount: 187,
      createdAt: localIso(2, 16, 10),
      updatedAt: localIso(2, 16, 10),
      tagIds: [2, 3],
    },
    {
      id: 6,
      sectionId: 1,
      userId: 2,
      title: '推荐几个前端练手小项目',
      content: [
        '课程之外想练手，整理几个难度递增的小项目：',
        '1. 待办清单（表单 + 本地存储）；',
        '2. 电影检索页（列表 + 搜索 + 分页）；',
        '3. 简易博客后台（路由 + 权限 + 表单校验）。',
        '做完第三个基本就能直接上手本项目的管理端了。',
      ].join('\n'),
      viewCount: 275,
      createdAt: localIso(1, 11, 25),
      updatedAt: localIso(1, 11, 25),
      tagIds: [1, 5],
    },
  ]

  const comments: DbComment[] = [
    { id: 101, postId: 1, userId: 3, parentId: null, replyToCommentId: null, content: '第 3 点太真实了，我升级后有个组件样式被覆盖了，找了一小时。', createdAt: localIso(8, 10, 5) },
    { id: 102, postId: 1, userId: 2, parentId: 101, replyToCommentId: 101, content: '可以看下 Vite 的 css.order 配置，能显式指定顺序。', createdAt: localIso(8, 10, 20) },
    { id: 103, postId: 1, userId: 5, parentId: 101, replyToCommentId: 102, content: '正好需要，收藏了。', createdAt: localIso(8, 11, 2) },
    { id: 104, postId: 2, userId: 5, parentId: null, replyToCommentId: null, content: '请问评论数是冗余字段还是每次 COUNT？', createdAt: localIso(6, 15, 10) },
    { id: 105, postId: 2, userId: 1, parentId: 104, replyToCommentId: 104, content: 'MVP 先每次 COUNT，量级上来再冗余，别过早优化。', createdAt: localIso(6, 16, 0) },
    { id: 106, postId: 3, userId: 4, parentId: null, replyToCommentId: null, content: '我选的战士，前中期基本不用看血条，适合手残。', createdAt: localIso(4, 21, 0) },
    { id: 107, postId: 3, userId: 2, parentId: null, replyToCommentId: null, content: '法师到 20 级之后清图效率明显高，就是要会走位。', createdAt: localIso(4, 21, 30) },
    { id: 108, postId: 5, userId: 2, parentId: null, replyToCommentId: null, content: '我们项目是把 deleted 拼进唯一索引，删除时改成时间戳。', createdAt: localIso(2, 17, 0) },
    { id: 109, postId: 6, userId: 3, parentId: null, replyToCommentId: null, content: '第三个项目正好和课程要求对上了，直接拿来练手。', createdAt: localIso(1, 12, 0) },
  ]

  const likes: DbLike[] = [
    { commentId: 101, userId: 2, createdAt: localIso(8, 10, 10) },
    { commentId: 101, userId: 5, createdAt: localIso(8, 10, 12) },
    { commentId: 101, userId: 1, createdAt: localIso(8, 10, 14) },
    { commentId: 106, userId: 2, createdAt: localIso(4, 21, 5) },
    { commentId: 106, userId: 5, createdAt: localIso(4, 21, 6) },
  ]

  return {
    version: DB_VERSION,
    seq: { user: 5, section: 3, tag: 7, post: 6, comment: 109 },
    users,
    sections,
    tags,
    posts,
    comments,
    likes,
  }
}

function storage(): Storage | null {
  try {
    return window.localStorage
  } catch {
    return null
  }
}

export function saveDb(db: MockDb): void {
  try {
    storage()?.setItem(STORAGE_KEY, JSON.stringify(db))
  } catch {
    /* 隐私模式/配额不足时忽略持久化，Mock 仍可在内存中使用 */
  }
}

export function loadDb(): MockDb {
  const raw = storage()?.getItem(STORAGE_KEY)
  if (raw) {
    try {
      const parsed = JSON.parse(raw) as MockDb
      if (parsed && parsed.version === DB_VERSION) return parsed
    } catch {
      /* 解析失败则重建种子数据 */
    }
  }
  const fresh = seed()
  saveDb(fresh)
  return fresh
}

export function resetDb(): MockDb {
  const fresh = seed()
  saveDb(fresh)
  return fresh
}
