/** 标签读取（模块③，页面归 D；B 的 TagSelector 需要热门标签） */
import { api } from './request'
import type { PageResult, PostListItem, PostQuery, TagBrief } from './types'

export const getHotTags = () => api.get<TagBrief[]>('/tags/hot')

export const getTagPosts = (tagId: number, params: PostQuery = {}) =>
  api.get<PageResult<PostListItem>>(`/tags/${tagId}/posts`, params)
