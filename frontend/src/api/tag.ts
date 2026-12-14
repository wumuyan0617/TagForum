/** 标签读取（模块③，页面归 D；B 的 TagSelector 需要热门标签） */
import { api } from './request'
import type { PageResult, PostListItem, PostQuery, TagBrief } from './types'

export const getHotTags = () => api.get<TagBrief[]>('/tags/hot')

/** 按关键词搜已有标签（契约缺口3 已补，空关键词等价热门） */
export const searchTags = (keyword = '') => api.get<TagBrief[]>('/tags', { keyword })

export const getTagPosts = (tagId: number, params: PostQuery = {}) =>
  api.get<PageResult<PostListItem>>(`/tags/${tagId}/posts`, params)
