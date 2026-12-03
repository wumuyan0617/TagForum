/** 分区读取（模块②，页面归 D；B 的 TagSelector / 管理后台会用到） */
import { api } from './request'
import type { PageResult, PostListItem, PostQuery, SectionInfo } from './types'

export const getSections = () => api.get<SectionInfo[]>('/sections')

export const getSectionPosts = (sectionId: number, params: PostQuery = {}) =>
  api.get<PageResult<PostListItem>>(`/sections/${sectionId}/posts`, params)
