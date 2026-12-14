/** 统一检索（模块③，页面归 D；B 的管理后台内容列表复用） */
import { api } from './request'
import type { PageResult, PostListItem, SearchQuery } from './types'

export const searchPosts = (query: SearchQuery = {}) =>
  api.get<PageResult<PostListItem>>('/search', query)
