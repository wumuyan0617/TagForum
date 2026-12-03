<script setup lang="ts">
import CommentItem from './CommentItem.vue'
import EmptyState from './EmptyState.vue'
import LoadingBlock from './LoadingBlock.vue'
import type { CommentItemData, ReplyItem } from '@/api/types'
import type { ReplyTarget } from './comment-types'

defineProps<{
  comments: CommentItemData[]
  loading: boolean
  currentUserId?: number
  highlightId?: number | null
}>()

const emit = defineEmits<{
  reply: [payload: ReplyTarget]
  like: [comment: CommentItemData]
  delete: [comment: CommentItemData | ReplyItem]
}>()

function onReply(payload: ReplyTarget): void {
  emit('reply', payload)
}

function onLike(comment: CommentItemData): void {
  emit('like', comment)
}

function onDelete(comment: CommentItemData | ReplyItem): void {
  emit('delete', comment)
}
</script>

<template>
  <div class="comment-list">
    <LoadingBlock v-if="loading && comments.length === 0" :rows="4" label="评论加载中" />
    <EmptyState
      v-else-if="!loading && comments.length === 0"
      title="还没有评论"
      description="来抢第一个沙发吧"
    />
    <ul v-else class="comment-list__items">
      <li v-for="comment in comments" :key="comment.id">
        <CommentItem
          :comment="comment"
          :current-user-id="currentUserId"
          :highlight-id="highlightId"
          @reply="onReply"
          @like="onLike"
          @delete="onDelete"
        />
      </li>
    </ul>
  </div>
</template>

<style scoped>
.comment-list {
  padding: 0 var(--sp-5);
}
</style>
