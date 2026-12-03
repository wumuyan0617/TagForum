import type { CommentItemData, ReplyItem } from '@/api/types'

/** 评论区内部的“回复目标”：floorId 用于 POST /comments/{floorId}/replies */
export interface ReplyTarget {
  target: CommentItemData | ReplyItem
  floorId: number
}
