<script setup lang="ts">
import type { CommentItemData, ReplyItem } from '@/api/types'
import type { ReplyTarget } from './comment-types'
import { fromNow } from '@/utils/format'

const props = defineProps<{
  comment: CommentItemData
  currentUserId?: number
  highlightId?: number | null
}>()

const emit = defineEmits<{
  reply: [payload: ReplyTarget]
  like: [comment: CommentItemData]
  delete: [comment: CommentItemData | ReplyItem]
}>()

function canDelete(item: CommentItemData | ReplyItem): boolean {
  return props.currentUserId !== undefined && item.author.id === props.currentUserId
}

function replyToFloor(): void {
  emit('reply', { target: props.comment, floorId: props.comment.id })
}

function replyToReply(reply: ReplyItem): void {
  emit('reply', { target: reply, floorId: props.comment.id })
}
</script>

<template>
  <article class="comment" :class="{ 'comment--highlight': highlightId === comment.id }">
    <header class="comment__head">
      <span class="comment__avatar">{{ comment.author.nickname.slice(0, 1) }}</span>
      <div class="comment__who">
        <p class="comment__author">{{ comment.author.nickname }}</p>
        <p class="comment__time">{{ fromNow(comment.createdAt) }}</p>
      </div>
      <span class="spacer" />
      <span v-if="comment.likeCount" class="comment__likes">{{ comment.likeCount }} 赞</span>
    </header>

    <p class="comment__content">{{ comment.content }}</p>

    <div class="comment__actions">
      <button
        type="button"
        class="link-btn"
        :class="{ 'link-btn--active': comment.liked }"
        @click="emit('like', comment)"
      >
        {{ comment.liked ? '已赞' : '点赞' }}
      </button>
      <button type="button" class="link-btn" @click="replyToFloor">回复</button>
      <button
        v-if="canDelete(comment)"
        type="button"
        class="link-btn link-btn--danger"
        @click="emit('delete', comment)"
      >
        删除
      </button>
    </div>

    <ul v-if="comment.replies.length" class="comment__replies">
      <li v-for="reply in comment.replies" :key="reply.id" class="reply">
        <p class="reply__head">
          <strong class="reply__author">{{ reply.author.nickname }}</strong>
          <template v-if="reply.replyToNickname">
            <span class="reply__arrow">回复</span>
            <span class="reply__target">@{{ reply.replyToNickname }}</span>
          </template>
          <span class="reply__time">{{ fromNow(reply.createdAt) }}</span>
        </p>
        <p class="reply__content">{{ reply.content }}</p>
        <div class="reply__actions">
          <button type="button" class="link-btn" @click="replyToReply(reply)">回复</button>
          <button
            v-if="canDelete(reply)"
            type="button"
            class="link-btn link-btn--danger"
            @click="emit('delete', reply)"
          >
            删除
          </button>
        </div>
      </li>
    </ul>
  </article>
</template>

<style scoped>
.comment {
  padding: var(--sp-4) 0;
  border-top: 1px solid var(--c-border);
}

.comment:first-child {
  border-top: 0;
}

.comment--highlight {
  margin: 0 calc(-1 * var(--sp-3));
  padding-right: var(--sp-3);
  padding-left: var(--sp-3);
  border-radius: var(--r-md);
  background: var(--c-primary-soft);
}

.comment__head {
  display: flex;
  align-items: center;
  gap: var(--sp-2);
  margin-bottom: var(--sp-2);
}

.comment__avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--c-primary-soft);
  color: var(--c-primary);
  font-size: var(--fs-sm);
  font-weight: 600;
}

.comment__who {
  line-height: 1.3;
}

.comment__author {
  color: var(--c-text-1);
  font-size: var(--fs-sm);
  font-weight: 600;
}

.comment__time {
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.comment__likes {
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.comment__content {
  font-size: var(--fs-sm);
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.comment__actions {
  display: flex;
  gap: var(--sp-4);
  margin-top: var(--sp-2);
}

.comment__replies {
  margin-top: var(--sp-3);
  padding: var(--sp-3) var(--sp-4);
  border-radius: var(--r-md);
  background: var(--c-surface-soft);
}

.reply + .reply {
  margin-top: var(--sp-3);
  padding-top: var(--sp-3);
  border-top: 1px dashed var(--c-border);
}

.reply__head {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--sp-2);
  font-size: var(--fs-xs);
}

.reply__author {
  color: var(--c-text-1);
}

.reply__arrow {
  color: var(--c-text-3);
}

.reply__target {
  color: var(--c-primary);
}

.reply__time {
  margin-left: auto;
  color: var(--c-text-3);
}

.reply__content {
  margin-top: var(--sp-1);
  font-size: var(--fs-sm);
  overflow-wrap: anywhere;
  white-space: pre-wrap;
}

.reply__actions {
  display: flex;
  gap: var(--sp-4);
  margin-top: var(--sp-1);
}
</style>
