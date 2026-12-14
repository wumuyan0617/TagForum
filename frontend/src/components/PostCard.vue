<script setup lang="ts">
import { useRouter } from 'vue-router'
import type { PostListItem } from '@/api/types'
import { fromNow } from '@/utils/format'

const props = withDefaults(
  defineProps<{
    post: PostListItem
    /** 跨分区场景（检索页 / 标签聚合页）显示分区名 */
    showSection?: boolean
    compact?: boolean
  }>(),
  {
    showSection: false,
    compact: false,
  },
)

const router = useRouter()

function openPost(): void {
  router.push({ name: 'post-detail', params: { id: props.post.id } })
}

function openTag(event: MouseEvent, tagId: number): void {
  event.stopPropagation()
  router.push({ name: 'tag', params: { id: tagId } })
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Enter') openPost()
}
</script>

<template>
  <article
    class="post-card"
    :class="{ 'post-card--compact': compact }"
    tabindex="0"
    role="link"
    @click="openPost"
    @keydown="onKeydown"
  >
    <header class="post-card__head">
      <h3 class="post-card__title">{{ post.title }}</h3>
      <span v-if="showSection && post.sectionName" class="post-card__section">
        {{ post.sectionName }}
      </span>
    </header>

    <ul v-if="post.tags.length" class="post-card__tags">
      <li v-for="tag in post.tags" :key="tag.id">
        <button type="button" class="tag" @click="openTag($event, tag.id)">{{ tag.name }}</button>
      </li>
    </ul>

    <footer class="post-card__meta">
      <span class="post-card__author">{{ post.author.nickname }}</span>
      <span class="post-card__dot">·</span>
      <span>{{ fromNow(post.createdAt) }}</span>
      <span class="spacer" />
      <span class="post-card__stat" :title="`${post.commentCount} 条评论`">评论 {{ post.commentCount }}</span>
      <span class="post-card__stat" :title="`${post.viewCount} 次浏览`">浏览 {{ post.viewCount }}</span>
      <slot name="extra" />
    </footer>
  </article>
</template>

<style scoped>
.post-card {
  display: flex;
  flex-direction: column;
  gap: var(--sp-3);
  padding: var(--sp-4) var(--sp-5);
  border: 1px solid var(--c-border);
  border-radius: var(--r-lg);
  background: var(--c-surface);
  box-shadow: var(--shadow-sm);
  cursor: pointer;
  transition: border-color var(--transition), box-shadow var(--transition), transform var(--transition);
}

.post-card:hover,
.post-card:focus-visible {
  border-color: var(--c-primary);
  box-shadow: var(--shadow-md);
  transform: translateY(-1px);
}

.post-card--compact {
  padding: var(--sp-3) var(--sp-4);
  gap: var(--sp-2);
}

.post-card__head {
  display: flex;
  align-items: flex-start;
  gap: var(--sp-3);
}

.post-card__title {
  font-size: var(--fs-base);
  font-weight: 600;
  line-height: 1.5;
  color: var(--c-text-1);
}

.post-card--compact .post-card__title {
  font-size: var(--fs-sm);
}

.post-card__section {
  flex: none;
  margin-top: 2px;
  padding: 1px 8px;
  border-radius: var(--r-full);
  background: var(--c-surface-soft);
  color: var(--c-text-2);
  font-size: var(--fs-xs);
}

.post-card__tags {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sp-2);
}

.post-card__meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sp-2);
  color: var(--c-text-3);
  font-size: var(--fs-xs);
}

.post-card__author {
  color: var(--c-text-2);
  font-weight: 500;
}

.post-card__dot {
  color: var(--c-border-strong);
}

.post-card__stat {
  padding-left: var(--sp-3);
  border-left: 1px solid var(--c-border);
}
</style>
